package com.medipoint.dto;

import com.medipoint.model.ExpiredStockRecord;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class ExpiredStockRecordDto {
    private Long id;
    private Long medicineId;
    private String medicineName;
    private String genericName;
    private String batchNumber;
    private LocalDate manufacturingDate;
    private LocalDate expiryDate;
    private Integer expiredQuantity;
    private BigDecimal purchasePrice; // Owner only
    private BigDecimal lossValue;     // Owner only
    private String disposalStatus;
    private String notes;
    private LocalDateTime recordedAt;
    private String recordedBy;
    private LocalDateTime disposedAt;
    private String disposedBy;

    public ExpiredStockRecordDto() {}

    public static ExpiredStockRecordDto fromEntity(ExpiredStockRecord e, boolean isOwner) {
        if (e == null) return null;
        ExpiredStockRecordDto dto = new ExpiredStockRecordDto();
        dto.setId(e.getId());
        dto.setMedicineId(e.getMedicine() != null ? e.getMedicine().getId() : null);
        dto.setMedicineName(e.getMedicineName());
        dto.setGenericName(e.getGenericName());
        dto.setBatchNumber(e.getBatchNumber());
        dto.setManufacturingDate(e.getManufacturingDate());
        dto.setExpiryDate(e.getExpiryDate());
        dto.setExpiredQuantity(e.getExpiredQuantity());
        dto.setPurchasePrice(isOwner ? e.getPurchasePrice() : null);
        dto.setLossValue(isOwner ? e.getLossValue() : null);
        dto.setDisposalStatus(e.getDisposalStatus());
        dto.setNotes(e.getNotes());
        dto.setRecordedAt(e.getRecordedAt());
        dto.setRecordedBy(e.getRecordedBy());
        dto.setDisposedAt(e.getDisposedAt());
        dto.setDisposedBy(e.getDisposedBy());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMedicineId() { return medicineId; }
    public void setMedicineId(Long medicineId) { this.medicineId = medicineId; }

    public String getMedicineName() { return medicineName; }
    public void setMedicineName(String medicineName) { this.medicineName = medicineName; }

    public String getGenericName() { return genericName; }
    public void setGenericName(String genericName) { this.genericName = genericName; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public LocalDate getManufacturingDate() { return manufacturingDate; }
    public void setManufacturingDate(LocalDate manufacturingDate) { this.manufacturingDate = manufacturingDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public Integer getExpiredQuantity() { return expiredQuantity; }
    public void setExpiredQuantity(Integer expiredQuantity) { this.expiredQuantity = expiredQuantity; }

    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) { this.purchasePrice = purchasePrice; }

    public BigDecimal getLossValue() { return lossValue; }
    public void setLossValue(BigDecimal lossValue) { this.lossValue = lossValue; }

    public String getDisposalStatus() { return disposalStatus; }
    public void setDisposalStatus(String disposalStatus) { this.disposalStatus = disposalStatus; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }

    public String getRecordedBy() { return recordedBy; }
    public void setRecordedBy(String recordedBy) { this.recordedBy = recordedBy; }

    public LocalDateTime getDisposedAt() { return disposedAt; }
    public void setDisposedAt(LocalDateTime disposedAt) { this.disposedAt = disposedAt; }

    public String getDisposedBy() { return disposedBy; }
    public void setDisposedBy(String disposedBy) { this.disposedBy = disposedBy; }
}
