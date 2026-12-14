package com.medipoint.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "expired_stock_records",
    indexes = {
        @Index(name = "idx_expired_medicine_id", columnList = "medicine_id"),
        @Index(name = "idx_expired_date", columnList = "expiry_date"),
        @Index(name = "idx_expired_status", columnList = "disposal_status")
    }
)
public class ExpiredStockRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "medicine_id", foreignKey = @ForeignKey(name = "fk_expired_medicine"))
    private Medicine medicine;

    @Column(name = "medicine_name", nullable = false, length = 150)
    private String medicineName;

    @Column(name = "generic_name", length = 150)
    private String genericName;

    @Column(name = "batch_number", nullable = false, length = 50)
    private String batchNumber;

    @Column(name = "manufacturing_date")
    private LocalDate manufacturingDate;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Column(name = "expired_quantity", nullable = false)
    private Integer expiredQuantity = 0;

    @Column(name = "purchase_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal purchasePrice = BigDecimal.ZERO;

    @Column(name = "loss_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal lossValue = BigDecimal.ZERO;

    @Column(name = "disposal_status", nullable = false, length = 30)
    private String disposalStatus = "PENDING_DISPOSAL"; // PENDING_DISPOSAL, DISPOSED, RETURNED_TO_VENDOR

    @Column(name = "notes", length = 255)
    private String notes;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private LocalDateTime recordedAt;

    @Column(name = "recorded_by", length = 100)
    private String recordedBy;

    @Column(name = "disposed_at")
    private LocalDateTime disposedAt;

    @Column(name = "disposed_by", length = 100)
    private String disposedBy;

    public ExpiredStockRecord() {}

    @PrePersist
    protected void onCreate() {
        if (this.recordedAt == null) this.recordedAt = LocalDateTime.now();
        if (this.disposalStatus == null) this.disposalStatus = "PENDING_DISPOSAL";
        if (this.purchasePrice == null) this.purchasePrice = BigDecimal.ZERO;
        if (this.lossValue == null) this.lossValue = BigDecimal.ZERO;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Medicine getMedicine() { return medicine; }
    public void setMedicine(Medicine medicine) { this.medicine = medicine; }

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
