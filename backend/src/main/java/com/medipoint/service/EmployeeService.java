package com.medipoint.service;

import com.medipoint.dto.EmployeeActivityDto;
import com.medipoint.dto.EmployeeDto;
import com.medipoint.dto.EmployeeRequestDto;
import com.medipoint.dto.SaleResponseDto;
import com.medipoint.exception.CustomException;
import com.medipoint.model.Sale;
import com.medipoint.model.User;
import com.medipoint.model.UserRole;
import com.medipoint.model.UserStatus;
import com.medipoint.repository.EmployeeActivityRepository;
import com.medipoint.repository.SaleRepository;
import com.medipoint.repository.UserRepository;
import com.medipoint.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class EmployeeService {

    private final UserRepository userRepository;
    private final SaleRepository saleRepository;
    private final EmployeeActivityRepository activityRepository;
    private final PasswordEncoder passwordEncoder;

    @Autowired(required = false)
    private EmployeeActivityService employeeActivityService;

    public EmployeeService(UserRepository userRepository,
                           SaleRepository saleRepository,
                           EmployeeActivityRepository activityRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.saleRepository = saleRepository;
        this.activityRepository = activityRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<EmployeeDto> getEmployees(String query, UserRole role, UserStatus status) {
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        List<User> users = userRepository.searchEmployees(cleanQuery, role, status);
        Map<Long, Object[]> perfMap = buildPerformanceMap();

        return users.stream()
                .map(u -> enrichWithPerformance(EmployeeDto.fromEntity(u), perfMap.get(u.getId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<EmployeeDto> getPerformanceLeaderboard() {
        List<EmployeeDto> list = getEmployees(null, null, null);
        list.sort(Comparator.comparing(EmployeeDto::getTotalRevenueGenerated).reversed());
        return list;
    }

    @Transactional(readOnly = true)
    public EmployeeDto getEmployeeById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Employee not found with ID: " + id));

        EmployeeDto dto = EmployeeDto.fromEntity(user);
        List<Sale> sales = saleRepository.findByWorkerIdOrderBySaleDateDesc(id);
        dto.setTotalSalesCount(sales.size());
        dto.setTotalRevenueGenerated(sales.stream()
                .map(s -> s.getTotalAmount() != null ? s.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        dto.setTotalItemsSold(sales.stream()
                .mapToLong(s -> s.getItemsCount() != null ? s.getItemsCount() : 0)
                .sum());
        dto.setLastSaleDate(sales.isEmpty() ? null : sales.get(0).getSaleDate());

        dto.setRecentSales(sales.stream()
                .limit(10)
                .map(s -> SaleResponseDto.fromEntity(s, true))
                .collect(Collectors.toList()));

        dto.setRecentActivities(activityRepository.findTop20ByUserIdOrderByCreatedAtDesc(id)
                .stream()
                .map(EmployeeActivityDto::fromEntity)
                .collect(Collectors.toList()));

        return dto;
    }

    @Transactional
    public EmployeeDto createEmployee(EmployeeRequestDto request, UserPrincipal currentOwner) {
        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw CustomException.conflict("An employee with email '" + email + "' already exists.");
        }

        if (request.getPassword() == null || request.getPassword().trim().length() < 6) {
            throw CustomException.badRequest("Password is required and must be at least 6 characters long.");
        }

        UserRole role = request.getRole() != null ? request.getRole() : UserRole.WORKER;
        UserStatus status = request.getStatus() != null ? request.getStatus() : UserStatus.ACTIVE;

        User employee = new User(
                request.getFullName().trim(),
                email,
                request.getPhone().trim(),
                passwordEncoder.encode(request.getPassword().trim()),
                role,
                status
        );
        employee.setAddress(request.getAddress() != null && !request.getAddress().isBlank() ? request.getAddress().trim() : null);
        employee.setDesignation(request.getDesignation() != null && !request.getDesignation().isBlank()
                ? request.getDesignation().trim()
                : (role == UserRole.OWNER ? "Store Owner" : "Pharmacy Staff"));
        employee.setJoiningDate(request.getJoiningDate());

        User saved = userRepository.save(employee);

        if (employeeActivityService != null) {
            employeeActivityService.log(currentOwner, "EMPLOYEE_CREATED", "EMPLOYEES",
                    "Added employee " + saved.getFullName() + " (" + saved.getRole() + ")",
                    "EMP-" + saved.getId());
        }

        return EmployeeDto.fromEntity(saved);
    }

    @Transactional
    public EmployeeDto updateEmployee(Long id, EmployeeRequestDto request, UserPrincipal currentOwner) {
        User employee = userRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Employee not found with ID: " + id));

        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw CustomException.conflict("Another employee already uses email '" + email + "'.");
        }

        UserRole targetRole = request.getRole() != null ? request.getRole() : employee.getRole();
        UserStatus targetStatus = request.getStatus() != null ? request.getStatus() : employee.getStatus();

        // Safety checks for Owner accounts
        if (currentOwner != null && currentOwner.getId().equals(id)) {
            if (targetRole != UserRole.OWNER) {
                throw CustomException.badRequest("You cannot downgrade your own Store Owner role.");
            }
            if (targetStatus != UserStatus.ACTIVE) {
                throw CustomException.badRequest("You cannot deactivate your own active session account.");
            }
        }
        if (employee.getRole() == UserRole.OWNER && (targetRole != UserRole.OWNER || targetStatus != UserStatus.ACTIVE)) {
            long activeOwners = userRepository.countByRoleAndStatus(UserRole.OWNER, UserStatus.ACTIVE);
            if (activeOwners <= 1) {
                throw CustomException.badRequest("Cannot remove or deactivate the last active Store Owner account.");
            }
        }

        employee.setFullName(request.getFullName().trim());
        employee.setEmail(email);
        employee.setPhone(request.getPhone().trim());
        employee.setRole(targetRole);
        employee.setStatus(targetStatus);
        employee.setAddress(request.getAddress() != null && !request.getAddress().isBlank() ? request.getAddress().trim() : null);
        employee.setDesignation(request.getDesignation() != null && !request.getDesignation().isBlank() ? request.getDesignation().trim() : employee.getDesignation());
        employee.setJoiningDate(request.getJoiningDate());

        // Optional password reset: always BCrypt hashed, never stored in plain text
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            if (request.getPassword().trim().length() < 6) {
                throw CustomException.badRequest("New password must be at least 6 characters long.");
            }
            employee.setPassword(passwordEncoder.encode(request.getPassword().trim()));
        }

        User updated = userRepository.save(employee);

        if (employeeActivityService != null) {
            employeeActivityService.log(currentOwner, "EMPLOYEE_UPDATED", "EMPLOYEES",
                    "Updated employee " + updated.getFullName() + " (" + updated.getRole() + ")",
                    "EMP-" + updated.getId());
        }

        return getEmployeeById(updated.getId());
    }

    @Transactional
    public EmployeeDto toggleStatus(Long id, UserPrincipal currentOwner) {
        User employee = userRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Employee not found with ID: " + id));

        if (currentOwner != null && currentOwner.getId().equals(id)) {
            throw CustomException.badRequest("You cannot deactivate your own account.");
        }

        UserStatus newStatus = employee.getStatus() == UserStatus.ACTIVE ? UserStatus.INACTIVE : UserStatus.ACTIVE;
        if (employee.getRole() == UserRole.OWNER && newStatus == UserStatus.INACTIVE) {
            long activeOwners = userRepository.countByRoleAndStatus(UserRole.OWNER, UserStatus.ACTIVE);
            if (activeOwners <= 1) {
                throw CustomException.badRequest("Cannot deactivate the last active Store Owner account.");
            }
        }

        employee.setStatus(newStatus);
        User saved = userRepository.save(employee);

        if (employeeActivityService != null) {
            employeeActivityService.log(currentOwner, "EMPLOYEE_STATUS_CHANGED", "EMPLOYEES",
                    "Changed status of " + saved.getFullName() + " to " + newStatus,
                    "EMP-" + saved.getId());
        }

        return EmployeeDto.fromEntity(saved);
    }

    @Transactional
    public void deleteEmployee(Long id, UserPrincipal currentOwner) {
        User employee = userRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Employee not found with ID: " + id));

        if (currentOwner != null && currentOwner.getId().equals(id)) {
            throw CustomException.badRequest("You cannot delete your own logged-in account.");
        }
        if (employee.getRole() == UserRole.OWNER
                && employee.getStatus() == UserStatus.ACTIVE
                && userRepository.countByRoleAndStatus(UserRole.OWNER, UserStatus.ACTIVE) <= 1) {
            throw CustomException.badRequest("Cannot delete the last active Store Owner account.");
        }

        String name = employee.getFullName();
        activityRepository.detachUser(id);
        userRepository.delete(employee);

        if (employeeActivityService != null) {
            employeeActivityService.log(currentOwner, "EMPLOYEE_DELETED", "EMPLOYEES",
                    "Deleted employee " + name, "EMP-" + id);
        }
    }

    private Map<Long, Object[]> buildPerformanceMap() {
        Map<Long, Object[]> map = new HashMap<>();
        List<Object[]> rows = saleRepository.aggregatePerformanceByEmployee();
        if (rows != null) {
            for (Object[] row : rows) {
                if (row[0] != null) {
                    map.put(((Number) row[0]).longValue(), row);
                }
            }
        }
        return map;
    }

    private EmployeeDto enrichWithPerformance(EmployeeDto dto, Object[] perf) {
        if (perf != null) {
            dto.setTotalSalesCount(((Number) perf[2]).longValue());
            dto.setTotalRevenueGenerated((BigDecimal) perf[3]);
            dto.setTotalItemsSold(((Number) perf[4]).longValue());
            dto.setLastSaleDate((LocalDateTime) perf[5]);
        }
        return dto;
    }
}
