package com.medipoint.dto;

import com.medipoint.model.UserRole;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class DashboardSummaryDto {
    private UserRole userRole;
    private long totalMedicines;
    private long lowStockCount;
    private long outOfStockCount;
    private long expiringSoonCount;
    private long todaySalesCount;
    private String todayRevenue;      // Masked "RESTRICTED" for Worker
    private String todayProfit;       // Masked "RESTRICTED" for Worker
    private boolean financialsVisible;
    private List<SaleResponseDto> recentSales;
    private List<Map<String, String>> recentAlerts;
    private String emptyStateNotice;

    // Phase 3 Dashboard Integrations
    private long totalCustomers;
    private long totalVendors;
    private long totalPurchases;
    private long pendingPurchases;
    private long expiredMedicinesCount;
    private long expiring30Count;
    private long expiring60Count;
    private long expiring90Count;
    private long totalEmployees;
    private List<PurchaseResponseDto> recentPurchases = Collections.emptyList();

    public DashboardSummaryDto() {}

    public DashboardSummaryDto(UserRole userRole, long totalMedicines, long lowStockCount,
                               long outOfStockCount, long expiringSoonCount, long todaySalesCount,
                               String todayRevenue, String todayProfit, boolean financialsVisible,
                               List<SaleResponseDto> recentSales, List<Map<String, String>> recentAlerts,
                               String emptyStateNotice) {
        this.userRole = userRole;
        this.totalMedicines = totalMedicines;
        this.lowStockCount = lowStockCount;
        this.outOfStockCount = outOfStockCount;
        this.expiringSoonCount = expiringSoonCount;
        this.todaySalesCount = todaySalesCount;
        this.todayRevenue = todayRevenue;
        this.todayProfit = todayProfit;
        this.financialsVisible = financialsVisible;
        this.recentSales = recentSales;
        this.recentAlerts = recentAlerts;
        this.emptyStateNotice = emptyStateNotice;
    }

    public UserRole getUserRole() { return userRole; }
    public void setUserRole(UserRole userRole) { this.userRole = userRole; }

    public long getTotalMedicines() { return totalMedicines; }
    public void setTotalMedicines(long totalMedicines) { this.totalMedicines = totalMedicines; }

    public long getLowStockCount() { return lowStockCount; }
    public void setLowStockCount(long lowStockCount) { this.lowStockCount = lowStockCount; }

    public long getOutOfStockCount() { return outOfStockCount; }
    public void setOutOfStockCount(long outOfStockCount) { this.outOfStockCount = outOfStockCount; }

    public long getExpiringSoonCount() { return expiringSoonCount; }
    public void setExpiringSoonCount(long expiringSoonCount) { this.expiringSoonCount = expiringSoonCount; }

    public long getTodaySalesCount() { return todaySalesCount; }
    public void setTodaySalesCount(long todaySalesCount) { this.todaySalesCount = todaySalesCount; }

    public String getTodayRevenue() { return todayRevenue; }
    public void setTodayRevenue(String todayRevenue) { this.todayRevenue = todayRevenue; }

    public String getTodayProfit() { return todayProfit; }
    public void setTodayProfit(String todayProfit) { this.todayProfit = todayProfit; }

    public boolean isFinancialsVisible() { return financialsVisible; }
    public void setFinancialsVisible(boolean financialsVisible) { this.financialsVisible = financialsVisible; }

    public List<SaleResponseDto> getRecentSales() { return recentSales; }
    public void setRecentSales(List<SaleResponseDto> recentSales) { this.recentSales = recentSales; }

    public List<Map<String, String>> getRecentAlerts() { return recentAlerts; }
    public void setRecentAlerts(List<Map<String, String>> recentAlerts) { this.recentAlerts = recentAlerts; }

    public String getEmptyStateNotice() { return emptyStateNotice; }
    public void setEmptyStateNotice(String emptyStateNotice) { this.emptyStateNotice = emptyStateNotice; }

    public long getTotalCustomers() { return totalCustomers; }
    public void setTotalCustomers(long totalCustomers) { this.totalCustomers = totalCustomers; }

    public long getTotalVendors() { return totalVendors; }
    public void setTotalVendors(long totalVendors) { this.totalVendors = totalVendors; }

    public long getTotalPurchases() { return totalPurchases; }
    public void setTotalPurchases(long totalPurchases) { this.totalPurchases = totalPurchases; }

    public long getPendingPurchases() { return pendingPurchases; }
    public void setPendingPurchases(long pendingPurchases) { this.pendingPurchases = pendingPurchases; }

    public long getExpiredMedicinesCount() { return expiredMedicinesCount; }
    public void setExpiredMedicinesCount(long expiredMedicinesCount) { this.expiredMedicinesCount = expiredMedicinesCount; }

    public long getExpiring30Count() { return expiring30Count; }
    public void setExpiring30Count(long expiring30Count) { this.expiring30Count = expiring30Count; }

    public long getExpiring60Count() { return expiring60Count; }
    public void setExpiring60Count(long expiring60Count) { this.expiring60Count = expiring60Count; }

    public long getExpiring90Count() { return expiring90Count; }
    public void setExpiring90Count(long expiring90Count) { this.expiring90Count = expiring90Count; }

    public long getTotalEmployees() { return totalEmployees; }
    public void setTotalEmployees(long totalEmployees) { this.totalEmployees = totalEmployees; }

    public List<PurchaseResponseDto> getRecentPurchases() { return recentPurchases; }
    public void setRecentPurchases(List<PurchaseResponseDto> recentPurchases) { this.recentPurchases = recentPurchases; }
}
