package com.medipoint.controller;

import com.medipoint.dto.ApiResponse;
import com.medipoint.dto.ExpiredStockRecordDto;
import com.medipoint.dto.ExpirySummaryDto;
import com.medipoint.dto.MedicineDto;
import com.medipoint.model.UserRole;
import com.medipoint.security.UserPrincipal;
import com.medipoint.service.ExpiryService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping({"/api/v1/expiry", "/api/expiry"})
public class ExpiryController {

    private final ExpiryService expiryService;

    public ExpiryController(ExpiryService expiryService) {
        this.expiryService = expiryService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<ExpirySummaryDto>> getExpirySummary(
            @AuthenticationPrincipal UserPrincipal principal) {

        boolean isOwner = principal != null && principal.getRole() == UserRole.OWNER;
        String username = principal != null ? principal.getUsername() : "system";
        ExpirySummaryDto summary = expiryService.getSummary(isOwner, username);
        return ResponseEntity.ok(ApiResponse.ok("Expiry summary retrieved successfully.", summary));
    }

    @GetMapping("/expiring")
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<Page<MedicineDto>>> getExpiringMedicines(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {

        boolean isOwner = principal != null && principal.getRole() == UserRole.OWNER;
        Page<MedicineDto> list = expiryService.getExpiringMedicines(days, page, size, isOwner);
        return ResponseEntity.ok(ApiResponse.ok("Medicines expiring within " + days + " days retrieved.", list));
    }

    @GetMapping("/expired")
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<Page<MedicineDto>>> getExpiredMedicines(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {

        boolean isOwner = principal != null && principal.getRole() == UserRole.OWNER;
        Page<MedicineDto> list = expiryService.getExpiredMedicines(page, size, isOwner);
        return ResponseEntity.ok(ApiResponse.ok("Expired medicines retrieved.", list));
    }

    @GetMapping("/batches")
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<Page<MedicineDto>>> getBatchesFefo(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal principal) {

        boolean isOwner = principal != null && principal.getRole() == UserRole.OWNER;
        Page<MedicineDto> batches = expiryService.getBatchesFefo(query, page, size, isOwner);
        return ResponseEntity.ok(ApiResponse.ok("FEFO ordered batches retrieved.", batches));
    }

    @GetMapping("/records")
    @PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
    public ResponseEntity<ApiResponse<Page<ExpiredStockRecordDto>>> getExpiredRecords(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {

        boolean isOwner = principal != null && principal.getRole() == UserRole.OWNER;
        String username = principal != null ? principal.getUsername() : "system";
        Page<ExpiredStockRecordDto> records = expiryService.getExpiredRecords(status, page, size, isOwner, username);
        return ResponseEntity.ok(ApiResponse.ok("Expired stock records retrieved.", records));
    }

    @PostMapping("/records/sync")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> syncExpiredRecords(
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        int count = expiryService.syncExpiredRecords(username);
        return ResponseEntity.ok(ApiResponse.ok("Expired stock records synchronized.", Map.of("syncedCount", count)));
    }

    @PostMapping("/records/{id}/dispose")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<ExpiredStockRecordDto>> disposeExpiredRecord(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        String disposalStatus = body != null ? body.get("disposalStatus") : "DISPOSED";
        String notes = body != null ? body.get("notes") : null;
        ExpiredStockRecordDto updated = expiryService.disposeExpiredRecord(id, disposalStatus, notes, username);
        return ResponseEntity.ok(ApiResponse.ok("Expired stock record updated successfully.", updated));
    }
}
