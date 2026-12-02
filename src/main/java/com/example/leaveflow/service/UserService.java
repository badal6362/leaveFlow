package com.example.leaveflow.service;

import com.example.leaveflow.entity.AuditEventAction;
import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.UserRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(UserRepository userRepository,
                       LeaveBalanceRepository leaveBalanceRepository,
                       PasswordEncoder passwordEncoder,
                       @Autowired(required = false) AuditService auditService) {
        this.userRepository = userRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public User getByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    @Transactional(readOnly = true)
    public User getById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + id));
    }

    @Transactional
    public User createUser(String fullName, String email, String rawPassword, Role role) {
        return createUser(null, fullName, email, rawPassword, "Engineering", "Team Member", null, null, role);
    }

    @Transactional
    public User createUser(String employeeCode, String fullName, String email, String rawPassword,
                          String department, String jobTitle, String phone, Long managerId, Role role) {
        String normalizedEmail = email != null ? email.trim() : null;
        String normalizedCode = (employeeCode != null && !employeeCode.isBlank()) ? employeeCode.trim() : null;

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("User already exists with email: " + normalizedEmail);
        }
        if (normalizedCode != null && userRepository.existsByEmployeeCode(normalizedCode)) {
            throw new IllegalArgumentException("Employee code already in use: " + normalizedCode);
        }

        User manager = null;
        if (managerId != null) {
            manager = userRepository.findById(managerId).orElse(null);
        }

        User user = new User(
                normalizedCode,
                fullName != null ? fullName.trim() : null,
                normalizedEmail,
                passwordEncoder.encode(rawPassword),
                department != null && !department.isBlank() ? department.trim() : null,
                jobTitle != null && !jobTitle.isBlank() ? jobTitle.trim() : null,
                phone != null && !phone.isBlank() ? phone.trim() : null,
                manager,
                role,
                true
        );

        User savedUser = userRepository.save(user);

        // If user is employee or manager, initialize default balances
        if (role == Role.ROLE_EMPLOYEE || role == Role.ROLE_MANAGER) {
            initializeDefaultBalances(savedUser);
        }

        if (auditService != null) {
            auditService.recordEvent(
                    "SYSTEM",
                    "ADMIN",
                    AuditEventAction.USER_CREATED,
                    "USER",
                    savedUser.getId(),
                    String.format("Created user account %s (%s) with role %s", savedUser.getFullName(), savedUser.getEmail(), role)
            );
        }

        return savedUser;
    }

    @Transactional
    public User updateUser(Long userId, String fullName, String email, String department,
                          String jobTitle, String phone, Long managerId, Role role, boolean active) {
        User user = getById(userId);

        if (!user.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already taken by another account: " + email);
        }

        user.setFullName(fullName);
        user.setEmail(email);
        user.setDepartment(department);
        user.setJobTitle(jobTitle);
        user.setPhone(phone);
        user.setRole(role);
        user.setActive(active);

        if (managerId != null && !managerId.equals(userId)) {
            user.setManager(userRepository.findById(managerId).orElse(null));
        } else if (managerId == null) {
            user.setManager(null);
        }

        User saved = userRepository.save(user);

        if (auditService != null) {
            auditService.recordEvent(
                    "SYSTEM",
                    "ADMIN",
                    AuditEventAction.USER_UPDATED,
                    "USER",
                    saved.getId(),
                    String.format("Updated user account %s (%s), status: %s", saved.getFullName(), saved.getEmail(), active ? "ACTIVE" : "INACTIVE")
            );
        }

        return saved;
    }

    @Transactional
    public User updateProfile(Long userId, String phone, String jobTitle) {
        User user = getById(userId);
        if (phone != null) {
            user.setPhone(phone.trim());
        }
        if (jobTitle != null && !jobTitle.isBlank()) {
            user.setJobTitle(jobTitle.trim());
        }
        return userRepository.save(user);
    }

    @Transactional
    public void toggleUserStatus(Long userId, String adminEmail) {
        User user = getById(userId);
        boolean newStatus = !user.isActive();
        user.setActive(newStatus);
        userRepository.save(user);

        if (auditService != null) {
            auditService.recordEvent(
                    adminEmail != null ? adminEmail : "ADMIN",
                    "ROLE_ADMIN",
                    AuditEventAction.USER_STATUS_CHANGED,
                    "USER",
                    user.getId(),
                    String.format("Account %s (%s) status changed to %s", user.getFullName(), user.getEmail(), newStatus ? "ACTIVE" : "INACTIVE")
            );
        }
    }

    @Transactional
    public void adjustUserBalance(Long userId, LeaveType leaveType, int newAllocatedDays, int newUsedDays, String reason, String actorEmail) {
        if (newAllocatedDays < 0 || newUsedDays < 0) {
            throw new IllegalArgumentException("Allocated days and used days cannot be negative.");
        }
        if (newUsedDays > newAllocatedDays) {
            throw new IllegalArgumentException("Used days (" + newUsedDays + ") cannot exceed allocated days (" + newAllocatedDays + ").");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("An audit reason is required when adjusting leave balances.");
        }

        LeaveBalance balance = leaveBalanceRepository.findWithLockByUserIdAndLeaveType(userId, leaveType)
                .orElseGet(() -> {
                    User user = getById(userId);
                    return new LeaveBalance(user, leaveType, newAllocatedDays, 0);
                });

        int oldAllocated = balance.getAllocatedDays();
        int oldUsed = balance.getUsedDays();

        balance.setAllocatedDays(newAllocatedDays);
        balance.setUsedDays(newUsedDays);
        LeaveBalance saved = leaveBalanceRepository.save(balance);

        if (auditService != null) {
            auditService.recordEvent(
                    actorEmail != null ? actorEmail : "ADMIN",
                    "ROLE_ADMIN",
                    AuditEventAction.BALANCE_ADJUSTED,
                    "LEAVE_BALANCE",
                    saved.getId(),
                    String.format("Admin adjusted %s balance for user #%d: Allocated %d->%d, Used %d->%d. Reason: %s",
                            leaveType.getDisplayName(), userId, oldAllocated, newAllocatedDays, oldUsed, newUsedDays, reason)
            );
        }
    }

    @Transactional
    public void initializeDefaultBalances(User user) {
        if (leaveBalanceRepository.findByUserId(user.getId()).isEmpty()) {
            leaveBalanceRepository.save(new LeaveBalance(user, LeaveType.ANNUAL, 20, 0));
            leaveBalanceRepository.save(new LeaveBalance(user, LeaveType.SICK, 10, 0));
            leaveBalanceRepository.save(new LeaveBalance(user, LeaveType.CASUAL, 5, 0));
            leaveBalanceRepository.save(new LeaveBalance(user, LeaveType.UNPAID, 30, 0));
        }
    }

    @Transactional(readOnly = true)
    public List<LeaveBalance> getUserBalances(Long userId) {
        return leaveBalanceRepository.findByUserId(userId);
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Page<User> findUsersPaged(Specification<User> spec, Pageable pageable) {
        return userRepository.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public List<User> getManagers() {
        List<User> managers = new ArrayList<>();
        managers.addAll(userRepository.findByRole(Role.ROLE_MANAGER));
        managers.addAll(userRepository.findByRole(Role.ROLE_ADMIN));
        return managers;
    }

    @Transactional(readOnly = true)
    public List<String> getDistinctDepartments() {
        return userRepository.findDistinctDepartments();
    }

    @Transactional(readOnly = true)
    public List<User> getUsersByDepartment(String department) {
        return userRepository.findByDepartment(department);
    }

    @Transactional(readOnly = true)
    public List<User> getTeamMembers(Long managerId) {
        return userRepository.findByManagerId(managerId);
    }
}
