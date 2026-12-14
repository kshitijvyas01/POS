package com.medipoint.service;

import com.medipoint.dto.PurchaseResponseDto;
import com.medipoint.dto.VendorDto;
import com.medipoint.dto.VendorRequestDto;
import com.medipoint.exception.CustomException;
import com.medipoint.model.Purchase;
import com.medipoint.model.PurchaseStatus;
import com.medipoint.model.Vendor;
import com.medipoint.repository.PurchaseRepository;
import com.medipoint.repository.VendorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class VendorService {

    private final VendorRepository vendorRepository;
    private final PurchaseRepository purchaseRepository;

    @Autowired(required = false)
    private EmployeeActivityService employeeActivityService;

    public VendorService(VendorRepository vendorRepository, PurchaseRepository purchaseRepository) {
        this.vendorRepository = vendorRepository;
        this.purchaseRepository = purchaseRepository;
    }

    @Transactional(readOnly = true)
    public Page<VendorDto> getVendors(String query, String status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        String trimmedQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        String trimmedStatus = (status != null && !status.trim().isEmpty()) ? status.trim().toUpperCase() : null;
        Long numericId = parseNumericId(trimmedQuery);

        return vendorRepository.searchVendors(trimmedQuery, numericId, trimmedStatus, pageable)
                .map(v -> {
                    VendorDto dto = VendorDto.fromEntity(v);
                    List<Purchase> purchases = purchaseRepository.findByVendorIdOrderByOrderDateDesc(v.getId());
                    dto.setTotalOrders(purchases.size());
                    BigDecimal totalPurchased = purchases.stream()
                            .filter(p -> p.getStatus() == PurchaseStatus.RECEIVED)
                            .map(Purchase::getTotalAmount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    dto.setTotalPurchasedAmount(totalPurchased);
                    return dto;
                });
    }

    @Transactional(readOnly = true)
    public List<VendorDto> getActiveVendorsList() {
        return vendorRepository.findByStatusOrderByNameAsc("ACTIVE")
                .stream()
                .map(VendorDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public VendorDto getVendorById(Long id) {
        Vendor vendor = vendorRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Vendor not found with ID: " + id));

        VendorDto dto = VendorDto.fromEntity(vendor);
        List<Purchase> purchases = purchaseRepository.findByVendorIdOrderByOrderDateDesc(id);
        dto.setTotalOrders(purchases.size());
        BigDecimal totalPurchased = purchases.stream()
                .filter(p -> p.getStatus() == PurchaseStatus.RECEIVED)
                .map(Purchase::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        dto.setTotalPurchasedAmount(totalPurchased);
        dto.setPurchaseHistory(purchases.stream()
                .map(p -> PurchaseResponseDto.fromEntity(p, false))
                .collect(Collectors.toList()));
        return dto;
    }

    @Transactional
    public VendorDto createVendor(VendorRequestDto request, String username) {
        String cleanName = request.getName().trim();
        String cleanPhone = request.getPhone().trim();

        if (vendorRepository.existsByPhone(cleanPhone)) {
            throw CustomException.conflict("A vendor with phone number '" + cleanPhone + "' already exists.");
        }

        Vendor vendor = new Vendor(
                cleanName,
                request.getContactPerson() != null && !request.getContactPerson().isBlank() ? request.getContactPerson().trim() : null,
                cleanPhone,
                request.getEmail() != null && !request.getEmail().isBlank() ? request.getEmail().trim().toLowerCase() : null,
                request.getAddress() != null && !request.getAddress().isBlank() ? request.getAddress().trim() : null,
                request.getGstNumber() != null && !request.getGstNumber().isBlank() ? request.getGstNumber().trim().toUpperCase() : null,
                request.getPendingPayment() != null ? request.getPendingPayment() : BigDecimal.ZERO,
                request.getNotes() != null && !request.getNotes().isBlank() ? request.getNotes().trim() : null,
                username
        );
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            vendor.setStatus(request.getStatus().trim().toUpperCase());
        }

        Vendor saved = vendorRepository.save(vendor);
        logActivity(username, "VENDOR_CREATED", "Created vendor " + saved.getName(), "VEND-" + saved.getId());
        return VendorDto.fromEntity(saved);
    }

    @Transactional
    public VendorDto updateVendor(Long id, VendorRequestDto request, String username) {
        Vendor vendor = vendorRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Vendor not found with ID: " + id));

        String cleanName = request.getName().trim();
        String cleanPhone = request.getPhone().trim();

        if (vendorRepository.existsByPhoneAndIdNot(cleanPhone, id)) {
            throw CustomException.conflict("Another vendor already uses phone number '" + cleanPhone + "'.");
        }

        vendor.setName(cleanName);
        vendor.setContactPerson(request.getContactPerson() != null && !request.getContactPerson().isBlank() ? request.getContactPerson().trim() : null);
        vendor.setPhone(cleanPhone);
        vendor.setEmail(request.getEmail() != null && !request.getEmail().isBlank() ? request.getEmail().trim().toLowerCase() : null);
        vendor.setAddress(request.getAddress() != null && !request.getAddress().isBlank() ? request.getAddress().trim() : null);
        vendor.setGstNumber(request.getGstNumber() != null && !request.getGstNumber().isBlank() ? request.getGstNumber().trim().toUpperCase() : null);
        if (request.getPendingPayment() != null) {
            vendor.setPendingPayment(request.getPendingPayment());
        }
        vendor.setNotes(request.getNotes() != null && !request.getNotes().isBlank() ? request.getNotes().trim() : null);
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            vendor.setStatus(request.getStatus().trim().toUpperCase());
        }

        Vendor updated = vendorRepository.save(vendor);
        logActivity(username, "VENDOR_UPDATED", "Updated vendor " + updated.getName(), "VEND-" + updated.getId());
        return getVendorById(updated.getId());
    }

    @Transactional
    public void deleteVendor(Long id, String username) {
        Vendor vendor = vendorRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Vendor not found with ID: " + id));

        List<Purchase> existingPurchases = purchaseRepository.findByVendorIdOrderByOrderDateDesc(id);
        if (!existingPurchases.isEmpty()) {
            throw CustomException.badRequest("Cannot delete vendor '" + vendor.getName() + "' because they have " + existingPurchases.size() + " purchase orders on record. Mark as INACTIVE instead.");
        }

        String name = vendor.getName();
        vendorRepository.delete(vendor);
        logActivity(username, "VENDOR_DELETED", "Deleted vendor " + name, "VEND-" + id);
    }

    @Transactional
    public void syncVendorPendingPayment(Long vendorId) {
        Vendor vendor = vendorRepository.findById(vendorId).orElse(null);
        if (vendor == null) return;
        BigDecimal pendingFromPurchases = purchaseRepository.sumVendorPendingFromReceivedPurchases(vendorId);
        vendor.setPendingPayment(pendingFromPurchases != null ? pendingFromPurchases : BigDecimal.ZERO);
        vendorRepository.save(vendor);
    }

    private Long parseNumericId(String query) {
        if (query == null) return null;
        String stripped = query.toUpperCase().startsWith("VEND-") ? query.substring(5) : query;
        if (stripped.matches("\\d+")) {
            try {
                return Long.parseLong(stripped);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private void logActivity(String username, String action, String desc, String ref) {
        if (employeeActivityService != null) {
            employeeActivityService.logByUsername(username, action, "VENDORS", desc, ref);
        }
    }
}
