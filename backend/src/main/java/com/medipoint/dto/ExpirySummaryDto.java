package com.medipoint.dto;

import java.math.BigDecimal;

public class ExpirySummaryDto {
    private long expiredCount;
    private long expiring30Count;
    private long expiring60Count;
    private long expiring90Count;
    private long expiredStockUnits;
    private BigDecimal expiredLossValue; // Owner only
    private long totalExpiredRecords;
    private long pendingDisposalCount;

    public ExpirySummaryDto() {}

    public long getExpiredCount() { return expiredCount; }
    public void setExpiredCount(long expiredCount) { this.expiredCount = expiredCount; }

    public long getExpiring30Count() { return expiring30Count; }
    public void setExpiring30Count(long expiring30Count) { this.expiring30Count = expiring30Count; }

    public long getExpiring60Count() { return expiring60Count; }
    public void setExpiring60Count(long expiring60Count) { this.expiring60Count = expiring60Count; }

    public long getExpiring90Count() { return expiring90Count; }
    public void setExpiring90Count(long expiring90Count) { this.expiring90Count = expiring90Count; }

    public long getExpiredStockUnits() { return expiredStockUnits; }
    public void setExpiredStockUnits(long expiredStockUnits) { this.expiredStockUnits = expiredStockUnits; }

    public BigDecimal getExpiredLossValue() { return expiredLossValue; }
    public void setExpiredLossValue(BigDecimal expiredLossValue) { this.expiredLossValue = expiredLossValue; }

    public long getTotalExpiredRecords() { return totalExpiredRecords; }
    public void setTotalExpiredRecords(long totalExpiredRecords) { this.totalExpiredRecords = totalExpiredRecords; }

    public long getPendingDisposalCount() { return pendingDisposalCount; }
    public void setPendingDisposalCount(long pendingDisposalCount) { this.pendingDisposalCount = pendingDisposalCount; }
}
