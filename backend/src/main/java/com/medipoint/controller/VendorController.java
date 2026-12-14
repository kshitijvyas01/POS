package com.medipoint.controller;

import com.medipoint.dto.ApiResponse;
import com.medipoint.dto.VendorDto;
import com.medipoint.dto.VendorRequestDto;
import com.medipoint.security.UserPrincipal;
import com.medipoint.service.VendorService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/vendors", "/api/vendors"})
public class VendorController {

    private final VendorService vendorService;

    public VendorController(VendorService vendorService) {
        this.vendorService = vendorService;
    }

    @GetMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Page<VendorDto>>> getVendors(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {

        Page<VendorDto> vendors = vendorService.getVendors(query, status, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Vendors retrieved successfully.", vendors));
    }

    @GetMapping("/active")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<VendorDto>>> getActiveVendors() {
        List<VendorDto> vendors = vendorService.getActiveVendorsList();
        return ResponseEntity.ok(ApiResponse.ok("Active vendors retrieved.", vendors));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<VendorDto>> getVendorById(@PathVariable Long id) {
        VendorDto vendor = vendorService.getVendorById(id);
        return ResponseEntity.ok(ApiResponse.ok("Vendor details retrieved successfully.", vendor));
    }

    @PostMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<VendorDto>> createVendor(
            @Valid @RequestBody VendorRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        VendorDto created = vendorService.createVendor(request, username);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Vendor created successfully.", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<VendorDto>> updateVendor(
            @PathVariable Long id,
            @Valid @RequestBody VendorRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        VendorDto updated = vendorService.updateVendor(id, request, username);
        return ResponseEntity.ok(ApiResponse.ok("Vendor updated successfully.", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Void>> deleteVendor(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        vendorService.deleteVendor(id, username);
        return ResponseEntity.ok(ApiResponse.ok("Vendor deleted successfully.", null));
    }
}
