package com.medipoint.service;

import com.medipoint.dto.EmployeeDto;
import com.medipoint.dto.EmployeeRequestDto;
import com.medipoint.exception.CustomException;
import com.medipoint.model.User;
import com.medipoint.model.UserRole;
import com.medipoint.model.UserStatus;
import com.medipoint.repository.EmployeeActivityRepository;
import com.medipoint.repository.SaleRepository;
import com.medipoint.repository.UserRepository;
import com.medipoint.security.UserPrincipal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private EmployeeActivityRepository activityRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private EmployeeService employeeService;

    @Test
    @DisplayName("Creating employee hashes password via BCrypt and never stores plain text")
    void testCreateEmployeeHashesPassword() {
        User ownerEntity = new User("Owner", "owner@medipoint.com", "999", "hash", UserRole.OWNER, UserStatus.ACTIVE);
        ownerEntity.setId(1L);
        UserPrincipal ownerPrincipal = UserPrincipal.create(ownerEntity);

        EmployeeRequestDto req = new EmployeeRequestDto();
        req.setFullName("Rohan Verma");
        req.setEmail("rohan@medipoint.com");
        req.setPhone("+91 98000 12345");
        req.setPassword("secret123");
        req.setRole(UserRole.WORKER);
        req.setDesignation("Counter Pharmacist");

        when(userRepository.existsByEmailIgnoreCase("rohan@medipoint.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("$2a$10$encodedHashValue");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            assertNotEquals("secret123", u.getPassword(), "Password must never be stored in plain text");
            assertEquals("$2a$10$encodedHashValue", u.getPassword());
            u.setId(15L);
            return u;
        });

        EmployeeDto created = employeeService.createEmployee(req, ownerPrincipal);
        assertEquals(15L, created.getId());
        assertEquals(UserRole.WORKER, created.getRole());
        verify(passwordEncoder, times(1)).encode("secret123");
    }

    @Test
    @DisplayName("Prevents owner from deleting or deactivating self and aggregates sales performance")
    void testSelfGuardAndSalesPerformance() {
        User ownerEntity = new User("Owner", "owner@medipoint.com", "999", "hash", UserRole.OWNER, UserStatus.ACTIVE);
        ownerEntity.setId(1L);
        UserPrincipal ownerPrincipal = UserPrincipal.create(ownerEntity);

        User workerEntity = new User("Priya", "priya@medipoint.com", "888", "hash", UserRole.WORKER, UserStatus.ACTIVE);
        workerEntity.setId(2L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(ownerEntity));
        assertThrows(CustomException.class, () -> employeeService.deleteEmployee(1L, ownerPrincipal));
        assertThrows(CustomException.class, () -> employeeService.toggleStatus(1L, ownerPrincipal));

        when(userRepository.searchEmployees(null, null, null)).thenReturn(List.of(ownerEntity, workerEntity));
        Object[] workerPerf = new Object[]{2L, "Priya", 5L, new BigDecimal("1250.00"), 14L, LocalDateTime.now()};
        when(saleRepository.aggregatePerformanceByEmployee()).thenReturn(List.<Object[]>of(workerPerf));

        List<EmployeeDto> leaderboard = employeeService.getPerformanceLeaderboard();
        assertEquals(2, leaderboard.size());
        assertEquals(2L, leaderboard.get(0).getId());
        assertEquals(5L, leaderboard.get(0).getTotalSalesCount());
        assertEquals(new BigDecimal("1250.00"), leaderboard.get(0).getTotalRevenueGenerated());
    }

    @Test
    @DisplayName("Cannot delete the last active owner, but inactive owner deletion does not block another active owner")
    void testDeleteOwnerUsesActiveOwnerCount() {
        User activeOwner = new User("Active Owner", "active@medipoint.com", "999", "hash", UserRole.OWNER, UserStatus.ACTIVE);
        activeOwner.setId(1L);
        User inactiveOwner = new User("Inactive Owner", "inactive@medipoint.com", "888", "hash", UserRole.OWNER, UserStatus.INACTIVE);
        inactiveOwner.setId(2L);
        UserPrincipal principal = UserPrincipal.create(activeOwner);

        when(userRepository.findById(1L)).thenReturn(Optional.of(activeOwner));
        when(userRepository.countByRoleAndStatus(UserRole.OWNER, UserStatus.ACTIVE)).thenReturn(1L);
        assertThrows(CustomException.class, () -> employeeService.deleteEmployee(1L, principal));

        when(userRepository.findById(2L)).thenReturn(Optional.of(inactiveOwner));
        employeeService.deleteEmployee(2L, principal);
        verify(userRepository).delete(inactiveOwner);
    }

}
