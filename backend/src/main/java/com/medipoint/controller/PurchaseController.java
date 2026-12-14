package com.medipoint.controller;

import com.medipoint.dto.*;
import com.medipoint.model.PurchaseStatus;
import com.medipoint.security.UserPrincipal;
import com.medipoint.service.PurchaseService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/purchases", "/api/purchases"})
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @GetMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Page<PurchaseResponseDto>>> getPurchases(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) PurchaseStatus status,
            @RequestParam(required = false) Long vendorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {

        Page<PurchaseResponseDto> purchases = purchaseService.getPurchases(query, status, vendorId, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Purchases retrieved successfully.", purchases));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<PurchaseResponseDto>> getPurchaseById(@PathVariable Long id) {
        PurchaseResponseDto purchase = purchaseService.getPurchaseById(id);
        return ResponseEntity.ok(ApiResponse.ok("Purchase order details retrieved successfully.", purchase));
    }

    @PostMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<PurchaseResponseDto>> createPurchase(
            @Valid @RequestBody PurchaseRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        PurchaseResponseDto created = purchaseService.createPurchase(request, username);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Purchase order created successfully.", created));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<PurchaseResponseDto>> updatePurchaseStatus(
            @PathVariable Long id,
            @Valid @RequestBody PurchaseStatusUpdateDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        PurchaseResponseDto updated = purchaseService.updatePurchaseStatus(id, request.getStatus(), username);
        return ResponseEntity.ok(ApiResponse.ok("Purchase order status updated to " + updated.getStatus() + ".", updated));
    }

    @PostMapping("/{id}/receive")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<PurchaseResponseDto>> receivePurchase(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        PurchaseResponseDto updated = purchaseService.updatePurchaseStatus(id, PurchaseStatus.RECEIVED, username);
        return ResponseEntity.ok(ApiResponse.ok("Purchase order marked RECEIVED and inventory updated.", updated));
    }

    @PatchMapping("/{id}/payment")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<PurchaseResponseDto>> updatePurchasePayment(
            @PathVariable Long id,
            @Valid @RequestBody PurchasePaymentUpdateDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        PurchaseResponseDto updated = purchaseService.updatePurchasePayment(id, request.getPaidAmount(), username);
        return ResponseEntity.ok(ApiResponse.ok("Purchase payment updated successfully.", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Void>> deletePurchase(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        String username = principal != null ? principal.getUsername() : "system";
        purchaseService.deletePurchase(id, username);
        return ResponseEntity.ok(ApiResponse.ok("Purchase order deleted successfully.", null));
    }
}
