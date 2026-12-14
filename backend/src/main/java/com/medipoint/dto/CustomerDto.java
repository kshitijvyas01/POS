package com.medipoint.dto;

import com.medipoint.model.Customer;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class CustomerDto {
    private Long id;
    private String name;
    private String phone;
    private String email;
    private String address;
    private String notes;
    private String status;
    private long totalPurchases;
    private BigDecimal totalSpending;
    private LocalDateTime lastPurchaseDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<SaleResponseDto> purchaseHistory;

    public CustomerDto() {}

    public static CustomerDto fromEntity(Customer c) {
        if (c == null) return null;
        CustomerDto dto = new CustomerDto();
        dto.setId(c.getId());
        dto.setName(c.getName());
        dto.setPhone(c.getPhone());
        dto.setEmail(c.getEmail());
        dto.setAddress(c.getAddress());
        dto.setNotes(c.getNotes());
        dto.setStatus(c.getStatus());
        dto.setTotalPurchases(0);
        dto.setTotalSpending(BigDecimal.ZERO);
        dto.setCreatedAt(c.getCreatedAt());
        dto.setUpdatedAt(c.getUpdatedAt());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public long getTotalPurchases() { return totalPurchases; }
    public void setTotalPurchases(long totalPurchases) { this.totalPurchases = totalPurchases; }

    public BigDecimal getTotalSpending() { return totalSpending; }
    public void setTotalSpending(BigDecimal totalSpending) { this.totalSpending = totalSpending; }

    public LocalDateTime getLastPurchaseDate() { return lastPurchaseDate; }
    public void setLastPurchaseDate(LocalDateTime lastPurchaseDate) { this.lastPurchaseDate = lastPurchaseDate; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<SaleResponseDto> getPurchaseHistory() { return purchaseHistory; }
    public void setPurchaseHistory(List<SaleResponseDto> purchaseHistory) { this.purchaseHistory = purchaseHistory; }
}
