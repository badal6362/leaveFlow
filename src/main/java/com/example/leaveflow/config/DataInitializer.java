package com.example.leaveflow.config;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.LeaveRequestRepository;
import com.example.leaveflow.repository.UserRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final com.example.leaveflow.repository.LeavePolicyRepository leavePolicyRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           LeaveBalanceRepository leaveBalanceRepository,
                           LeaveRequestRepository leaveRequestRepository,
                           com.example.leaveflow.repository.LeavePolicyRepository leavePolicyRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leavePolicyRepository = leavePolicyRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Database already contains user records. Skipping demo data seeding.");
            return;
        }

        log.info("Seeding initial demo users and leave balances...");

        // 1. Create Manager
        User manager = new User(
                "Alex Vance",
                "manager@leaveflow.com",
                passwordEncoder.encode("password123"),
                Role.ROLE_MANAGER,
                true
        );
        manager = userRepository.save(manager);

        // 2. Create Employee 1
        User employee1 = new User(
                "Sarah Connor",
                "employee@leaveflow.com",
                passwordEncoder.encode("password123"),
                Role.ROLE_EMPLOYEE,
                true
        );
        employee1 = userRepository.save(employee1);

        // Seed balances for Employee 1 (20 Annual, 10 Sick, 5 Casual, 30 Unpaid)
        leaveBalanceRepository.save(new LeaveBalance(employee1, LeaveType.ANNUAL, 20, 2));
        leaveBalanceRepository.save(new LeaveBalance(employee1, LeaveType.SICK, 10, 1));
        leaveBalanceRepository.save(new LeaveBalance(employee1, LeaveType.CASUAL, 5, 0));
        leaveBalanceRepository.save(new LeaveBalance(employee1, LeaveType.UNPAID, 30, 0));

        // 3. Create Employee 2
        User employee2 = new User(
                "John Doe",
                "john.doe@leaveflow.com",
                passwordEncoder.encode("password123"),
                Role.ROLE_EMPLOYEE,
                true
        );
        employee2 = userRepository.save(employee2);

        // Seed balances for Employee 2
        leaveBalanceRepository.save(new LeaveBalance(employee2, LeaveType.ANNUAL, 20, 0));
        leaveBalanceRepository.save(new LeaveBalance(employee2, LeaveType.SICK, 10, 0));
        leaveBalanceRepository.save(new LeaveBalance(employee2, LeaveType.CASUAL, 5, 0));
        leaveBalanceRepository.save(new LeaveBalance(employee2, LeaveType.UNPAID, 30, 0));

        // 4. Seed sample requests for immediate dashboard demonstration
        // Sample Approved Request for Sarah Connor
        LeaveRequest approvedRequest = new LeaveRequest(
                employee1,
                LeaveType.ANNUAL,
                LocalDate.now().minusDays(10),
                LocalDate.now().minusDays(9),
                2,
                "Family wedding event"
        );
        approvedRequest.setStatus(LeaveRequestStatus.APPROVED);
        approvedRequest.setReviewedBy(manager);
        approvedRequest.setReviewedAt(LocalDateTime.now().minusDays(11));
        approvedRequest.setManagerComment("Approved. Have a great time!");
        leaveRequestRepository.save(approvedRequest);

        // Sample Pending Request for Sarah Connor
        LeaveRequest pendingRequest1 = new LeaveRequest(
                employee1,
                LeaveType.CASUAL,
                LocalDate.now().plusDays(5),
                LocalDate.now().plusDays(6),
                2,
                "Attending personal administrative work"
        );
        leaveRequestRepository.save(pendingRequest1);

        // Sample Pending Request for John Doe
        LeaveRequest pendingRequest2 = new LeaveRequest(
                employee2,
                LeaveType.ANNUAL,
                LocalDate.now().plusDays(12),
                LocalDate.now().plusDays(16),
                5,
                "Annual vacation with family"
        );
        // 5. Seed Default Organization Leave Policies
        if (leavePolicyRepository.count() == 0) {
            leavePolicyRepository.save(new com.example.leaveflow.entity.LeavePolicy(
                    LeaveType.ANNUAL, 20, false, 14, "Standard paid annual recreational leave.", true));
            leavePolicyRepository.save(new com.example.leaveflow.entity.LeavePolicy(
                    LeaveType.SICK, 10, false, 7, "Medical leave for illness, recuperation, and appointments.", true));
            leavePolicyRepository.save(new com.example.leaveflow.entity.LeavePolicy(
                    LeaveType.CASUAL, 5, false, 3, "Short-notice personal administrative leave.", true));
            leavePolicyRepository.save(new com.example.leaveflow.entity.LeavePolicy(
                    LeaveType.UNPAID, 30, false, 30, "Authorized leave of absence without pay.", true));
        }

        log.info("Demo data seeding completed successfully.");
    }
}
