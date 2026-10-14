package com.example.leaveflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.repository.LeaveBalanceRepository;
import com.example.leaveflow.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private LeaveBalanceRepository leaveBalanceRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User("Test User", "test@leaveflow.com", "encodedPassword", Role.ROLE_EMPLOYEE, true);
        sampleUser.setId(1L);
    }

    @Test
    @DisplayName("Should return user when found by email")
    void testGetByEmailSuccess() {
        when(userRepository.findByEmail("test@leaveflow.com")).thenReturn(Optional.of(sampleUser));

        User user = userService.getByEmail("test@leaveflow.com");
        assertNotNull(user);
        assertEquals("test@leaveflow.com", user.getEmail());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when email not found")
    void testGetByEmailNotFound() {
        when(userRepository.findByEmail("unknown@leaveflow.com")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getByEmail("unknown@leaveflow.com"));
    }

    @Test
    @DisplayName("Should create employee user with encoded password and initialize 4 default balances")
    void testCreateEmployeeInitializesBalances() {
        when(userRepository.existsByEmail("new@leaveflow.com")).thenReturn(false);
        when(passwordEncoder.encode("secret")).thenReturn("hashedSecret");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);

        User created = userService.createUser("New Employee", "new@leaveflow.com", "secret", Role.ROLE_EMPLOYEE);

        assertNotNull(created);
        verify(passwordEncoder, times(1)).encode("secret");
        verify(userRepository, times(1)).save(any(User.class));
        // Verify default balances initialization (Annual, Sick, Casual, Unpaid = 4 balances)
        verify(leaveBalanceRepository, times(4)).save(any(LeaveBalance.class));
    }
}
