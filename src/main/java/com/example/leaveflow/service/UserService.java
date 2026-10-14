package com.example.leaveflow.service;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.UserRepository;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository,
                       LeaveBalanceRepository leaveBalanceRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.passwordEncoder = passwordEncoder;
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
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("User already exists with email: " + email);
        }
        User user = new User(
                fullName,
                email,
                passwordEncoder.encode(rawPassword),
                role,
                true
        );
        User savedUser = userRepository.save(user);

        // If user is employee, initialize default annual/sick/casual balances
        if (role == Role.ROLE_EMPLOYEE) {
            initializeDefaultBalances(savedUser);
        }

        return savedUser;
    }

    @Transactional
    public void initializeDefaultBalances(User user) {
        // Standard allocations: 20 Annual days, 10 Sick days, 5 Casual days, 0 Unpaid
        leaveBalanceRepository.save(new LeaveBalance(user, LeaveType.ANNUAL, 20, 0));
        leaveBalanceRepository.save(new LeaveBalance(user, LeaveType.SICK, 10, 0));
        leaveBalanceRepository.save(new LeaveBalance(user, LeaveType.CASUAL, 5, 0));
        leaveBalanceRepository.save(new LeaveBalance(user, LeaveType.UNPAID, 30, 0));
    }

    @Transactional(readOnly = true)
    public List<LeaveBalance> getUserBalances(Long userId) {
        return leaveBalanceRepository.findByUserId(userId);
    }
}
