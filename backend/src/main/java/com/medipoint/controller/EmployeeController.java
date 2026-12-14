package com.medipoint.controller;

import com.medipoint.dto.ApiResponse;
import com.medipoint.dto.EmployeeActivityDto;
import com.medipoint.dto.EmployeeDto;
import com.medipoint.dto.EmployeeRequestDto;
import com.medipoint.model.UserRole;
import com.medipoint.model.UserStatus;
import com.medipoint.security.UserPrincipal;
import com.medipoint.service.EmployeeActivityService;
import com.medipoint.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/employees", "/api/employees"})
public class EmployeeController {

    private final EmployeeService employeeService;
    private final EmployeeActivityService activityService;

    public EmployeeController(EmployeeService employeeService,
                              EmployeeActivityService activityService) {
        this.employeeService = employeeService;
        this.activityService = activityService;
    }

    @GetMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<EmployeeDto>>> getEmployees(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status) {

        List<EmployeeDto> list = employeeService.getEmployees(query, role, status);
        return ResponseEntity.ok(ApiResponse.ok("Employees retrieved successfully.", list));
    }

    @GetMapping("/performance")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<EmployeeDto>>> getPerformanceLeaderboard() {
        List<EmployeeDto> list = employeeService.getPerformanceLeaderboard();
        return ResponseEntity.ok(ApiResponse.ok("Employee sales performance retrieved.", list));
    }

    @GetMapping("/activities")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Page<EmployeeActivityDto>>> getActivities(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String module,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<EmployeeActivityDto> activities = activityService.getActivities(userId, module, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Employee activities retrieved successfully.", activities));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<EmployeeDto>> getEmployeeById(@PathVariable Long id) {
        EmployeeDto dto = employeeService.getEmployeeById(id);
        return ResponseEntity.ok(ApiResponse.ok("Employee details retrieved successfully.", dto));
    }

    @PostMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<EmployeeDto>> createEmployee(
            @Valid @RequestBody EmployeeRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        EmployeeDto created = employeeService.createEmployee(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Employee account created successfully.", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<EmployeeDto>> updateEmployee(
            @PathVariable Long id,
            @Valid @RequestBody EmployeeRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        EmployeeDto updated = employeeService.updateEmployee(id, request, principal);
        return ResponseEntity.ok(ApiResponse.ok("Employee updated successfully.", updated));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<EmployeeDto>> toggleStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        EmployeeDto updated = employeeService.toggleStatus(id, principal);
        return ResponseEntity.ok(ApiResponse.ok("Employee status updated to " + updated.getStatus() + ".", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Void>> deleteEmployee(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        employeeService.deleteEmployee(id, principal);
        return ResponseEntity.ok(ApiResponse.ok("Employee deleted successfully.", null));
    }
}
