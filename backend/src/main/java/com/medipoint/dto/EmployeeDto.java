package com.medipoint.dto;

import com.medipoint.model.User;
import com.medipoint.model.UserRole;
import com.medipoint.model.UserStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class EmployeeDto {
    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private UserRole role;
    private UserStatus status;
    private String address;
    private String designation;
    private LocalDate joiningDate;
    private LocalDateTime lastLoginAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private long totalSalesCount;
    private BigDecimal totalRevenueGenerated;
    private long totalItemsSold;
    private LocalDateTime lastSaleDate;
    private List<EmployeeActivityDto> recentActivities;
    private List<SaleResponseDto> recentSales;

    public EmployeeDto() {}

    public static EmployeeDto fromEntity(User user) {
        if (user == null) return null;
        EmployeeDto dto = new EmployeeDto();
        dto.setId(user.getId());
        dto.setFullName(user.getFullName());
        dto.setEmail(user.getEmail());
        dto.setPhone(user.getPhone());
        dto.setRole(user.getRole());
        dto.setStatus(user.getStatus());
        dto.setAddress(user.getAddress());
        dto.setDesignation(user.getDesignation());
        dto.setJoiningDate(user.getJoiningDate());
        dto.setLastLoginAt(user.getLastLoginAt());
        dto.setCreatedAt(user.getCreatedAt());
        dto.setUpdatedAt(user.getUpdatedAt());
        dto.setTotalSalesCount(0);
        dto.setTotalRevenueGenerated(BigDecimal.ZERO);
        dto.setTotalItemsSold(0);
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }

    public UserStatus getStatus() { return status; }
    public void setStatus(UserStatus status) { this.status = status; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }

    public LocalDate getJoiningDate() { return joiningDate; }
    public void setJoiningDate(LocalDate joiningDate) { this.joiningDate = joiningDate; }

    public LocalDateTime getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(LocalDateTime lastLoginAt) { this.lastLoginAt = lastLoginAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public long getTotalSalesCount() { return totalSalesCount; }
    public void setTotalSalesCount(long totalSalesCount) { this.totalSalesCount = totalSalesCount; }

    public BigDecimal getTotalRevenueGenerated() { return totalRevenueGenerated; }
    public void setTotalRevenueGenerated(BigDecimal totalRevenueGenerated) { this.totalRevenueGenerated = totalRevenueGenerated; }

    public long getTotalItemsSold() { return totalItemsSold; }
    public void setTotalItemsSold(long totalItemsSold) { this.totalItemsSold = totalItemsSold; }

    public LocalDateTime getLastSaleDate() { return lastSaleDate; }
    public void setLastSaleDate(LocalDateTime lastSaleDate) { this.lastSaleDate = lastSaleDate; }

    public List<EmployeeActivityDto> getRecentActivities() { return recentActivities; }
    public void setRecentActivities(List<EmployeeActivityDto> recentActivities) { this.recentActivities = recentActivities; }

    public List<SaleResponseDto> getRecentSales() { return recentSales; }
    public void setRecentSales(List<SaleResponseDto> recentSales) { this.recentSales = recentSales; }
}
