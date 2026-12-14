package com.medipoint.dto;

import com.medipoint.model.Purchase;
import com.medipoint.model.PurchasePaymentStatus;
import com.medipoint.model.PurchaseStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

public class PurchaseResponseDto {
    private Long id;
    private String purchaseNumber;
    private String invoiceNumber;
    private Long vendorId;
    private String vendorName;
    private String vendorPhone;
    private String vendorAddress;
    private String vendorGstNumber;
    private LocalDateTime orderDate;
    private LocalDateTime receivedDate;
    private PurchaseStatus status;
    private boolean stockUpdated;
    private BigDecimal subtotal;
    private BigDecimal taxAmount;
    private BigDecimal discountAmount;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal pendingAmount;
    private PurchasePaymentStatus paymentStatus;
    private String notes;
    private LocalDateTime createdAt;
    private String createdBy;
    private String receivedBy;
    private int itemsCount;
    private List<PurchaseItemResponseDto> items;

    public PurchaseResponseDto() {}

    public static PurchaseResponseDto fromEntity(Purchase p, boolean includeItems) {
        if (p == null) return null;
        PurchaseResponseDto dto = new PurchaseResponseDto();
        dto.setId(p.getId());
        dto.setPurchaseNumber(p.getPurchaseNumber());
        dto.setInvoiceNumber(p.getInvoiceNumber());
        if (p.getVendor() != null) {
            dto.setVendorId(p.getVendor().getId());
            dto.setVendorPhone(p.getVendor().getPhone());
            dto.setVendorAddress(p.getVendor().getAddress());
            dto.setVendorGstNumber(p.getVendor().getGstNumber());
        }
        dto.setVendorName(p.getVendorName());
        dto.setOrderDate(p.getOrderDate());
        dto.setReceivedDate(p.getReceivedDate());
        dto.setStatus(p.getStatus());
        dto.setStockUpdated(p.isStockUpdated());
        dto.setSubtotal(p.getSubtotal());
        dto.setTaxAmount(p.getTaxAmount());
        dto.setDiscountAmount(p.getDiscountAmount());
        dto.setTotalAmount(p.getTotalAmount());
        dto.setPaidAmount(p.getPaidAmount());
        dto.setPendingAmount(p.getPendingAmount());
        dto.setPaymentStatus(p.getPaymentStatus());
        dto.setNotes(p.getNotes());
        dto.setCreatedAt(p.getCreatedAt());
        dto.setCreatedBy(p.getCreatedBy());
        dto.setReceivedBy(p.getReceivedBy());
        dto.setItemsCount(p.getItems() != null ? p.getItems().size() : 0);
        if (includeItems && p.getItems() != null) {
            dto.setItems(p.getItems().stream()
                    .map(PurchaseItemResponseDto::fromEntity)
                    .collect(Collectors.toList()));
        }
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPurchaseNumber() { return purchaseNumber; }
    public void setPurchaseNumber(String purchaseNumber) { this.purchaseNumber = purchaseNumber; }

    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }

    public Long getVendorId() { return vendorId; }
    public void setVendorId(Long vendorId) { this.vendorId = vendorId; }

    public String getVendorName() { return vendorName; }
    public void setVendorName(String vendorName) { this.vendorName = vendorName; }

    public String getVendorPhone() { return vendorPhone; }
    public void setVendorPhone(String vendorPhone) { this.vendorPhone = vendorPhone; }

    public String getVendorAddress() { return vendorAddress; }
    public void setVendorAddress(String vendorAddress) { this.vendorAddress = vendorAddress; }

    public String getVendorGstNumber() { return vendorGstNumber; }
    public void setVendorGstNumber(String vendorGstNumber) { this.vendorGstNumber = vendorGstNumber; }

    public LocalDateTime getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDateTime orderDate) { this.orderDate = orderDate; }

    public LocalDateTime getReceivedDate() { return receivedDate; }
    public void setReceivedDate(LocalDateTime receivedDate) { this.receivedDate = receivedDate; }

    public PurchaseStatus getStatus() { return status; }
    public void setStatus(PurchaseStatus status) { this.status = status; }

    public boolean isStockUpdated() { return stockUpdated; }
    public void setStockUpdated(boolean stockUpdated) { this.stockUpdated = stockUpdated; }

    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }

    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }

    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }

    public BigDecimal getPendingAmount() { return pendingAmount; }
    public void setPendingAmount(BigDecimal pendingAmount) { this.pendingAmount = pendingAmount; }

    public PurchasePaymentStatus getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(PurchasePaymentStatus paymentStatus) { this.paymentStatus = paymentStatus; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public String getReceivedBy() { return receivedBy; }
    public void setReceivedBy(String receivedBy) { this.receivedBy = receivedBy; }

    public int getItemsCount() { return itemsCount; }
    public void setItemsCount(int itemsCount) { this.itemsCount = itemsCount; }

    public List<PurchaseItemResponseDto> getItems() { return items; }
    public void setItems(List<PurchaseItemResponseDto> items) { this.items = items; }
}
