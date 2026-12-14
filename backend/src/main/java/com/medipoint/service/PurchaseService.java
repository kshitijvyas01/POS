package com.medipoint.service;

import com.medipoint.dto.PurchaseItemRequestDto;
import com.medipoint.dto.PurchaseRequestDto;
import com.medipoint.dto.PurchaseResponseDto;
import com.medipoint.exception.CustomException;
import com.medipoint.model.*;
import com.medipoint.repository.MedicineRepository;
import com.medipoint.repository.PurchaseRepository;
import com.medipoint.repository.StockMovementRepository;
import com.medipoint.repository.VendorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

@Service
public class PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final VendorRepository vendorRepository;
    private final MedicineRepository medicineRepository;
    private final StockMovementRepository stockMovementRepository;
    private final VendorService vendorService;

    @Autowired(required = false)
    private EmployeeActivityService employeeActivityService;

    public PurchaseService(PurchaseRepository purchaseRepository,
                           VendorRepository vendorRepository,
                           MedicineRepository medicineRepository,
                           StockMovementRepository stockMovementRepository,
                           VendorService vendorService) {
        this.purchaseRepository = purchaseRepository;
        this.vendorRepository = vendorRepository;
        this.medicineRepository = medicineRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.vendorService = vendorService;
    }

    @Transactional(readOnly = true)
    public Page<PurchaseResponseDto> getPurchases(String query, PurchaseStatus status, Long vendorId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        return purchaseRepository.searchPurchases(cleanQuery, status, vendorId, pageable)
                .map(p -> PurchaseResponseDto.fromEntity(p, false));
    }

    @Transactional(readOnly = true)
    public PurchaseResponseDto getPurchaseById(Long id) {
        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Purchase order not found with ID: " + id));
        return PurchaseResponseDto.fromEntity(purchase, true);
    }

    @Transactional
    public PurchaseResponseDto createPurchase(PurchaseRequestDto request, String username) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw CustomException.badRequest("Purchase order must contain at least one medicine item.");
        }

        Vendor vendor = vendorRepository.findById(request.getVendorId())
                .orElseThrow(() -> CustomException.notFound("Vendor not found with ID: " + request.getVendorId()));

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        String datePrefix = today.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long todayCount = purchaseRepository.countTodayPurchases(today.atStartOfDay(), today.atTime(LocalTime.MAX));
        String purchaseNumber = String.format("PO-%s-%04d", datePrefix, todayCount + 1);
        int retry = 1;
        while (purchaseRepository.existsByPurchaseNumber(purchaseNumber)) {
            purchaseNumber = String.format("PO-%s-%04d", datePrefix, todayCount + 1 + retry);
            retry++;
        }

        String invoiceNumber = (request.getInvoiceNumber() != null && !request.getInvoiceNumber().isBlank())
                ? request.getInvoiceNumber().trim()
                : String.format("PINV-%s-%04d", datePrefix, todayCount + retry);

        PurchaseStatus requestedStatus = request.getStatus() != null ? request.getStatus() : PurchaseStatus.PENDING;
        if (requestedStatus == PurchaseStatus.CANCELLED) {
            throw CustomException.badRequest("Cannot create a new purchase order directly in CANCELLED status.");
        }

        Purchase purchase = new Purchase();
        purchase.setPurchaseNumber(purchaseNumber);
        purchase.setInvoiceNumber(invoiceNumber);
        purchase.setVendor(vendor);
        purchase.setVendorName(vendor.getName());
        purchase.setOrderDate(now);
        purchase.setStatus(PurchaseStatus.PENDING); // always starts PENDING; receipt transitions cleanly once
        purchase.setStockUpdated(false);
        purchase.setNotes(request.getNotes() != null ? request.getNotes().trim() : null);
        purchase.setCreatedBy(username);

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;

        for (PurchaseItemRequestDto itemReq : request.getItems()) {
            if (itemReq.getManufacturingDate() != null && itemReq.getExpiryDate() != null
                    && itemReq.getManufacturingDate().isAfter(itemReq.getExpiryDate())) {
                throw CustomException.badRequest("Manufacturing date cannot be after expiry date for '" + itemReq.getMedicineName() + "'.");
            }

            Medicine linkedMedicine = null;
            if (itemReq.getMedicineId() != null) {
                linkedMedicine = medicineRepository.findById(itemReq.getMedicineId()).orElse(null);
            }

            BigDecimal qtyBd = BigDecimal.valueOf(itemReq.getQuantity());
            BigDecimal baseCost = itemReq.getPurchasePrice().multiply(qtyBd);
            BigDecimal taxPct = itemReq.getTaxPercent() != null ? itemReq.getTaxPercent() : BigDecimal.ZERO;
            BigDecimal itemTax = baseCost.multiply(taxPct).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = baseCost.add(itemTax);

            subtotal = subtotal.add(baseCost);
            totalTax = totalTax.add(itemTax);

            PurchaseItem pItem = new PurchaseItem();
            pItem.setMedicine(linkedMedicine);
            pItem.setMedicineName(itemReq.getMedicineName().trim());
            pItem.setGenericName(firstNonBlank(itemReq.getGenericName(), linkedMedicine != null ? linkedMedicine.getGenericName() : null));
            pItem.setBrand(firstNonBlank(itemReq.getBrand(), linkedMedicine != null ? linkedMedicine.getBrand() : null));
            pItem.setCategory(firstNonBlank(itemReq.getCategory(), linkedMedicine != null ? linkedMedicine.getCategory() : null));
            pItem.setManufacturer(firstNonBlank(itemReq.getManufacturer(), linkedMedicine != null ? linkedMedicine.getManufacturer() : null));
            pItem.setUnit(firstNonBlank(itemReq.getUnit(), linkedMedicine != null ? linkedMedicine.getUnit() : "Strip"));
            pItem.setBatchNumber(itemReq.getBatchNumber().trim());
            pItem.setManufacturingDate(itemReq.getManufacturingDate());
            pItem.setExpiryDate(itemReq.getExpiryDate());
            pItem.setQuantity(itemReq.getQuantity());
            pItem.setPurchasePrice(itemReq.getPurchasePrice());
            pItem.setSellingPrice(itemReq.getSellingPrice() != null
                    ? itemReq.getSellingPrice()
                    : (linkedMedicine != null ? linkedMedicine.getSellingPrice() : itemReq.getPurchasePrice()));
            pItem.setTaxPercent(taxPct);
            pItem.setTaxAmount(itemTax);
            pItem.setLineTotal(lineTotal);

            purchase.addItem(pItem);
        }

        BigDecimal discount = request.getDiscountAmount() != null ? request.getDiscountAmount() : BigDecimal.ZERO;
        BigDecimal totalAmount = subtotal.add(totalTax).subtract(discount);
        if (totalAmount.compareTo(BigDecimal.ZERO) < 0) {
            totalAmount = BigDecimal.ZERO;
        }

        BigDecimal paidAmount = request.getPaidAmount() != null ? request.getPaidAmount() : BigDecimal.ZERO;
        if (paidAmount.compareTo(totalAmount) > 0) {
            paidAmount = totalAmount;
        }

        purchase.setSubtotal(subtotal);
        purchase.setTaxAmount(totalTax);
        purchase.setDiscountAmount(discount);
        purchase.setTotalAmount(totalAmount);
        purchase.setPaidAmount(paidAmount);
        purchase.setPaymentStatus(computePaymentStatus(totalAmount, paidAmount));

        Purchase saved = purchaseRepository.save(purchase);

        if (requestedStatus == PurchaseStatus.RECEIVED) {
            applyReceiveToInventory(saved, username);
            saved = purchaseRepository.save(saved);
        }

        logActivity(username, "PURCHASE_CREATED",
                "Created purchase order " + saved.getPurchaseNumber() + " from " + vendor.getName() + " [" + saved.getStatus() + "]",
                saved.getPurchaseNumber());

        return PurchaseResponseDto.fromEntity(saved, true);
    }

    @Transactional
    public PurchaseResponseDto updatePurchaseStatus(Long id, PurchaseStatus newStatus, String username) {
        if (newStatus == null) {
            throw CustomException.badRequest("Target purchase status is required.");
        }

        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Purchase order not found with ID: " + id));

        if (purchase.getStatus() == PurchaseStatus.RECEIVED || purchase.isStockUpdated()) {
            throw CustomException.badRequest("Purchase order '" + purchase.getPurchaseNumber() + "' is already RECEIVED and stock has already been updated. Stock cannot be updated twice.");
        }

        if (purchase.getStatus() == PurchaseStatus.CANCELLED) {
            throw CustomException.badRequest("Purchase order '" + purchase.getPurchaseNumber() + "' is CANCELLED and cannot change status.");
        }

        if (newStatus == PurchaseStatus.PENDING) {
            return PurchaseResponseDto.fromEntity(purchase, true);
        }

        if (newStatus == PurchaseStatus.CANCELLED) {
            purchase.setStatus(PurchaseStatus.CANCELLED);
            purchase.setStockUpdated(false);
            Purchase saved = purchaseRepository.save(purchase);
            vendorService.syncVendorPendingPayment(purchase.getVendor().getId());
            logActivity(username, "PURCHASE_CANCELLED",
                    "Cancelled purchase order " + saved.getPurchaseNumber(), saved.getPurchaseNumber());
            return PurchaseResponseDto.fromEntity(saved, true);
        }

        if (newStatus == PurchaseStatus.RECEIVED) {
            applyReceiveToInventory(purchase, username);
            Purchase saved = purchaseRepository.save(purchase);
            logActivity(username, "PURCHASE_RECEIVED",
                    "Marked purchase order " + saved.getPurchaseNumber() + " as RECEIVED and updated stock",
                    saved.getPurchaseNumber());
            return PurchaseResponseDto.fromEntity(saved, true);
        }

        throw CustomException.badRequest("Unsupported purchase status: " + newStatus);
    }

    @Transactional
    public PurchaseResponseDto updatePurchasePayment(Long id, BigDecimal paidAmount, String username) {
        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Purchase order not found with ID: " + id));

        if (purchase.getStatus() == PurchaseStatus.CANCELLED) {
            throw CustomException.badRequest("Cannot record payment on a cancelled purchase order.");
        }
        if (paidAmount == null || paidAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw CustomException.badRequest("Paid amount must be non-negative.");
        }
        if (paidAmount.compareTo(purchase.getTotalAmount()) > 0) {
            throw CustomException.badRequest("Paid amount cannot exceed purchase total (₹" + purchase.getTotalAmount() + ").");
        }

        purchase.setPaidAmount(paidAmount);
        purchase.setPaymentStatus(computePaymentStatus(purchase.getTotalAmount(), paidAmount));
        Purchase saved = purchaseRepository.save(purchase);

        vendorService.syncVendorPendingPayment(purchase.getVendor().getId());
        logActivity(username, "PURCHASE_PAYMENT_UPDATED",
                "Updated payment on " + saved.getPurchaseNumber() + " to ₹" + paidAmount,
                saved.getPurchaseNumber());

        return PurchaseResponseDto.fromEntity(saved, true);
    }

    @Transactional
    public void deletePurchase(Long id, String username) {
        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Purchase order not found with ID: " + id));

        if (purchase.getStatus() == PurchaseStatus.RECEIVED || purchase.isStockUpdated()) {
            throw CustomException.badRequest("Cannot delete a RECEIVED purchase order that has already updated inventory.");
        }

        String poNum = purchase.getPurchaseNumber();
        purchaseRepository.delete(purchase);
        logActivity(username, "PURCHASE_DELETED", "Deleted purchase order " + poNum, poNum);
    }

    private void applyReceiveToInventory(Purchase purchase, String username) {
        if (purchase.isStockUpdated()) {
            throw CustomException.badRequest("Stock has already been increased for purchase order " + purchase.getPurchaseNumber());
        }

        Vendor vendor = purchase.getVendor();
        for (PurchaseItem item : purchase.getItems()) {
            Medicine existingBatch = medicineRepository
                    .findByNameIgnoreCaseAndBatchNumberIgnoreCase(item.getMedicineName(), item.getBatchNumber())
                    .orElse(null);

            Medicine targetMedicine;
            int previousStock;
            int newStock;

            if (existingBatch != null) {
                previousStock = existingBatch.getCurrentStock();
                newStock = previousStock + item.getQuantity();
                existingBatch.setCurrentStock(newStock);
                existingBatch.setPurchasePrice(item.getPurchasePrice());
                if (item.getSellingPrice() != null) {
                    existingBatch.setSellingPrice(item.getSellingPrice());
                }
                if (item.getManufacturingDate() != null) {
                    existingBatch.setManufacturingDate(item.getManufacturingDate());
                }
                if (item.getExpiryDate() != null) {
                    existingBatch.setExpiryDate(item.getExpiryDate());
                }
                existingBatch.setSupplierId("VEND-" + vendor.getId());
                existingBatch.setSupplierName(vendor.getName());
                existingBatch.setStatus("ACTIVE");
                existingBatch.setUpdatedBy(username);
                targetMedicine = medicineRepository.save(existingBatch);
            } else {
                // Create a new medicine batch entry in catalog
                Medicine template = item.getMedicine();
                previousStock = 0;
                newStock = item.getQuantity();

                Medicine newBatch = new Medicine();
                newBatch.setName(item.getMedicineName());
                newBatch.setGenericName(firstNonBlank(item.getGenericName(), template != null ? template.getGenericName() : null));
                newBatch.setBrand(firstNonBlank(item.getBrand(), template != null ? template.getBrand() : null));
                newBatch.setCategory(firstNonBlank(item.getCategory(), template != null ? template.getCategory() : "General"));
                newBatch.setManufacturer(firstNonBlank(item.getManufacturer(), template != null ? template.getManufacturer() : null));
                newBatch.setBatchNumber(item.getBatchNumber());
                newBatch.setManufacturingDate(item.getManufacturingDate());
                newBatch.setExpiryDate(item.getExpiryDate());
                newBatch.setPurchasePrice(item.getPurchasePrice());
                newBatch.setSellingPrice(item.getSellingPrice() != null
                        ? item.getSellingPrice()
                        : (template != null ? template.getSellingPrice() : item.getPurchasePrice()));
                newBatch.setCurrentStock(newStock);
                newBatch.setMinimumStock(template != null && template.getMinimumStock() != null ? template.getMinimumStock() : 10);
                newBatch.setUnit(firstNonBlank(item.getUnit(), template != null ? template.getUnit() : "Strip"));
                newBatch.setSupplierId("VEND-" + vendor.getId());
                newBatch.setSupplierName(vendor.getName());
                newBatch.setDescription(template != null ? template.getDescription() : "Added via Purchase Order " + purchase.getPurchaseNumber());
                newBatch.setStatus("ACTIVE");
                newBatch.setCreatedBy(username);
                newBatch.setUpdatedBy(username);

                targetMedicine = medicineRepository.save(newBatch);
            }

            item.setMedicine(targetMedicine);

            StockMovement movement = new StockMovement(
                    targetMedicine,
                    targetMedicine.getName(),
                    targetMedicine.getBatchNumber(),
                    StockMovementType.PURCHASE,
                    item.getQuantity(),
                    previousStock,
                    newStock,
                    purchase.getPurchaseNumber(),
                    "Purchase order received from " + vendor.getName(),
                    username
            );
            stockMovementRepository.save(movement);
        }

        purchase.setStatus(PurchaseStatus.RECEIVED);
        purchase.setStockUpdated(true);
        purchase.setReceivedDate(LocalDateTime.now());
        purchase.setReceivedBy(username);

        vendorService.syncVendorPendingPayment(vendor.getId());
    }

    private PurchasePaymentStatus computePaymentStatus(BigDecimal totalAmount, BigDecimal paidAmount) {
        if (totalAmount == null || totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return PurchasePaymentStatus.PAID;
        }
        if (paidAmount == null || paidAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return PurchasePaymentStatus.PENDING;
        }
        if (paidAmount.compareTo(totalAmount) >= 0) {
            return PurchasePaymentStatus.PAID;
        }
        return PurchasePaymentStatus.PARTIAL;
    }

    private String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) return primary.trim();
        return fallback;
    }

    private void logActivity(String username, String action, String desc, String ref) {
        if (employeeActivityService != null) {
            employeeActivityService.logByUsername(username, action, "PURCHASES", desc, ref);
        }
    }
}
