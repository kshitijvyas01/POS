package com.medipoint.dto;

import com.medipoint.model.Vendor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class VendorDto {
    private Long id;
    private String name;
    private String contactPerson;
    private String phone;
    private String email;
    private String address;
    private String gstNumber;
    private BigDecimal pendingPayment;
    private String notes;
    private String status;
    private long totalOrders;
    private BigDecimal totalPurchasedAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<PurchaseResponseDto> purchaseHistory;

    public VendorDto() {}

    public static VendorDto fromEntity(Vendor v) {
        if (v == null) return null;
        VendorDto dto = new VendorDto();
        dto.setId(v.getId());
        dto.setName(v.getName());
        dto.setContactPerson(v.getContactPerson());
        dto.setPhone(v.getPhone());
        dto.setEmail(v.getEmail());
        dto.setAddress(v.getAddress());
        dto.setGstNumber(v.getGstNumber());
        dto.setPendingPayment(v.getPendingPayment() != null ? v.getPendingPayment() : BigDecimal.ZERO);
        dto.setNotes(v.getNotes());
        dto.setStatus(v.getStatus());
        dto.setTotalOrders(0);
        dto.setTotalPurchasedAmount(BigDecimal.ZERO);
        dto.setCreatedAt(v.getCreatedAt());
        dto.setUpdatedAt(v.getUpdatedAt());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getGstNumber() { return gstNumber; }
    public void setGstNumber(String gstNumber) { this.gstNumber = gstNumber; }

    public BigDecimal getPendingPayment() { return pendingPayment; }
    public void setPendingPayment(BigDecimal pendingPayment) { this.pendingPayment = pendingPayment; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public long getTotalOrders() { return totalOrders; }
    public void setTotalOrders(long totalOrders) { this.totalOrders = totalOrders; }

    public BigDecimal getTotalPurchasedAmount() { return totalPurchasedAmount; }
    public void setTotalPurchasedAmount(BigDecimal totalPurchasedAmount) { this.totalPurchasedAmount = totalPurchasedAmount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<PurchaseResponseDto> getPurchaseHistory() { return purchaseHistory; }
    public void setPurchaseHistory(List<PurchaseResponseDto> purchaseHistory) { this.purchaseHistory = purchaseHistory; }
}
