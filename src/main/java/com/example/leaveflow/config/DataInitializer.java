package com.example.leaveflow.config;

import com.example.leaveflow.entity.Holiday;
import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeavePolicy;
import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.repository.HolidayRepository;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.LeavePolicyRepository;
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
    private final LeavePolicyRepository leavePolicyRepository;
    private final HolidayRepository holidayRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           LeaveBalanceRepository leaveBalanceRepository,
                           LeaveRequestRepository leaveRequestRepository,
                           LeavePolicyRepository leavePolicyRepository,
                           HolidayRepository holidayRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leavePolicyRepository = leavePolicyRepository;
        this.holidayRepository = holidayRepository;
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

        // 1. Create HR Administrator
        User admin = new User(
                "LF-ADM001",
                "Eleanor Vance",
                "admin@leaveflow.com",
                passwordEncoder.encode("password123"),
                "Human Resources",
                "HR Director & System Admin",
                "+1-555-0190",
                null,
                Role.ROLE_ADMIN,
                true
        );
        admin = userRepository.save(admin);

        // 2. Create Manager
        User manager = new User(
                "LF-MGR001",
                "Alex Vance",
                "manager@leaveflow.com",
                passwordEncoder.encode("password123"),
                "Engineering",
                "Engineering Lead",
                "+1-555-0191",
                admin,
                Role.ROLE_MANAGER,
                true
        );
        manager = userRepository.save(manager);

        // 3. Create Employee 1 (Sarah Connor)
        User employee1 = new User(
                "LF-EMP001",
                "Sarah Connor",
                "employee@leaveflow.com",
                passwordEncoder.encode("password123"),
                "Engineering",
                "Senior Software Engineer",
                "+1-555-0192",
                manager,
                Role.ROLE_EMPLOYEE,
                true
        );
        employee1 = userRepository.save(employee1);

        // Seed balances for Employee 1 (20 Annual, 10 Sick, 5 Casual, 30 Unpaid)
        leaveBalanceRepository.save(new LeaveBalance(employee1, LeaveType.ANNUAL, 20, 2));
        leaveBalanceRepository.save(new LeaveBalance(employee1, LeaveType.SICK, 10, 1));
        leaveBalanceRepository.save(new LeaveBalance(employee1, LeaveType.CASUAL, 5, 0));
        leaveBalanceRepository.save(new LeaveBalance(employee1, LeaveType.UNPAID, 30, 0));

        // 4. Create Employee 2 (John Doe)
        User employee2 = new User(
                "LF-EMP002",
                "John Doe",
                "john.doe@leaveflow.com",
                passwordEncoder.encode("password123"),
                "Engineering",
                "Full Stack Developer",
                "+1-555-0193",
                manager,
                Role.ROLE_EMPLOYEE,
                true
        );
        employee2 = userRepository.save(employee2);

        // Seed balances for Employee 2
        leaveBalanceRepository.save(new LeaveBalance(employee2, LeaveType.ANNUAL, 20, 0));
        leaveBalanceRepository.save(new LeaveBalance(employee2, LeaveType.SICK, 10, 0));
        leaveBalanceRepository.save(new LeaveBalance(employee2, LeaveType.CASUAL, 5, 0));
        leaveBalanceRepository.save(new LeaveBalance(employee2, LeaveType.UNPAID, 30, 0));

        // 5. Create Employee 3 (Emily Davis) in Marketing
        User employee3 = new User(
                "LF-EMP003",
                "Emily Davis",
                "emily.davis@leaveflow.com",
                passwordEncoder.encode("password123"),
                "Marketing",
                "Product Marketing Manager",
                "+1-555-0194",
                admin,
                Role.ROLE_EMPLOYEE,
                true
        );
        employee3 = userRepository.save(employee3);

        leaveBalanceRepository.save(new LeaveBalance(employee3, LeaveType.ANNUAL, 20, 5));
        leaveBalanceRepository.save(new LeaveBalance(employee3, LeaveType.SICK, 10, 0));
        leaveBalanceRepository.save(new LeaveBalance(employee3, LeaveType.CASUAL, 5, 1));
        leaveBalanceRepository.save(new LeaveBalance(employee3, LeaveType.UNPAID, 30, 0));

        // 6. Seed sample requests for immediate dashboard demonstration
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
        leaveRequestRepository.save(pendingRequest2);

        // 7. Seed Default Organization Leave Policies
        if (leavePolicyRepository.count() == 0) {
            leavePolicyRepository.save(new LeavePolicy(
                    LeaveType.ANNUAL, 20, false, false, 14, "Standard paid annual recreational leave.", true));
            leavePolicyRepository.save(new LeavePolicy(
                    LeaveType.SICK, 10, false, false, 7, "Medical leave for illness, recuperation, and appointments.", true));
            leavePolicyRepository.save(new LeavePolicy(
                    LeaveType.CASUAL, 5, false, false, 3, "Short-notice personal administrative leave.", true));
            leavePolicyRepository.save(new LeavePolicy(
                    LeaveType.UNPAID, 30, false, false, 30, "Authorized leave of absence without pay.", true));
        }

        // 8. Seed Company Public Holidays
        if (holidayRepository.count() == 0) {
            int currentYear = LocalDate.now().getYear();
            holidayRepository.save(new Holiday("New Year's Day", LocalDate.of(currentYear, 1, 1), "Celebration of the New Year", false, true));
            holidayRepository.save(new Holiday("National Day", LocalDate.of(currentYear, 1, 26), "National Holiday", false, true));
            holidayRepository.save(new Holiday("Labor Day", LocalDate.of(currentYear, 5, 1), "International Workers' Day", false, true));
            holidayRepository.save(new Holiday("Independence Day", LocalDate.of(currentYear, 8, 15), "Commemoration of Independence", false, true));
            holidayRepository.save(new Holiday("Thanksgiving Day", LocalDate.of(currentYear, 11, 26), "Annual harvest thanksgiving celebration", false, true));
            holidayRepository.save(new Holiday("Christmas Day", LocalDate.of(currentYear, 12, 25), "Christmas Holiday", false, true));

            // Also next year's New Year
            holidayRepository.save(new Holiday("New Year's Day (Next Year)", LocalDate.of(currentYear + 1, 1, 1), "Upcoming New Year celebration", false, true));
        }

        log.info("Demo data seeding completed successfully.");
    }
}
