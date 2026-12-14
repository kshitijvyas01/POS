package com.medipoint.controller;

import com.medipoint.dto.ApiResponse;
import com.medipoint.dto.CustomerDto;
import com.medipoint.dto.CustomerRequestDto;
import com.medipoint.model.UserRole;
import com.medipoint.security.UserPrincipal;
import com.medipoint.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/customers", "/api/customers"})
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<Page<CustomerDto>>> getCustomers(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {

        Page<CustomerDto> customers = customerService.getCustomers(query, status, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Customers retrieved successfully.", customers));
    }

    @GetMapping("/quick-search")
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<List<CustomerDto>>> quickSearch(
            @RequestParam(required = false) String query) {

        List<CustomerDto> results = customerService.quickSearch(query);
        return ResponseEntity.ok(ApiResponse.ok("Customer search results retrieved.", results));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<CustomerDto>> getCustomerById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        boolean isOwner = principal != null && principal.getRole() == UserRole.OWNER;
        CustomerDto customer = customerService.getCustomerById(id, isOwner);
        return ResponseEntity.ok(ApiResponse.ok("Customer details retrieved successfully.", customer));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<CustomerDto>> createCustomer(
            @Valid @RequestBody CustomerRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        CustomerDto created = customerService.createCustomer(request, username);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Customer created successfully.", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<CustomerDto>> updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody CustomerRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        CustomerDto updated = customerService.updateCustomer(id, request, username);
        return ResponseEntity.ok(ApiResponse.ok("Customer updated successfully.", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Void>> deleteCustomer(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        customerService.deleteCustomer(id, username);
        return ResponseEntity.ok(ApiResponse.ok("Customer deleted successfully.", null));
    }
}
