package com.medipoint.service;

import com.medipoint.dto.ExpiredStockRecordDto;
import com.medipoint.dto.ExpirySummaryDto;
import com.medipoint.dto.MedicineDto;
import com.medipoint.exception.CustomException;
import com.medipoint.model.ExpiredStockRecord;
import com.medipoint.model.Medicine;
import com.medipoint.model.StockMovement;
import com.medipoint.model.StockMovementType;
import com.medipoint.repository.ExpiredStockRecordRepository;
import com.medipoint.repository.MedicineRepository;
import com.medipoint.repository.StockMovementRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ExpiryService {

    private final MedicineRepository medicineRepository;
    private final ExpiredStockRecordRepository expiredRecordRepository;
    private final StockMovementRepository stockMovementRepository;

    @Autowired(required = false)
    private EmployeeActivityService employeeActivityService;

    public ExpiryService(MedicineRepository medicineRepository,
                         ExpiredStockRecordRepository expiredRecordRepository,
                         StockMovementRepository stockMovementRepository) {
        this.medicineRepository = medicineRepository;
        this.expiredRecordRepository = expiredRecordRepository;
        this.stockMovementRepository = stockMovementRepository;
    }

    @Transactional
    public ExpirySummaryDto getSummary(boolean isOwner, String username) {
        syncExpiredRecordsInternal(username != null ? username : "SYSTEM");

        LocalDate today = LocalDate.now();
        ExpirySummaryDto summary = new ExpirySummaryDto();
        summary.setExpiredCount(medicineRepository.countExpired(today));
        summary.setExpiring30Count(medicineRepository.countExpiringSoon(today, today.plusDays(30)));
        summary.setExpiring60Count(medicineRepository.countExpiringSoon(today, today.plusDays(60)));
        summary.setExpiring90Count(medicineRepository.countExpiringSoon(today, today.plusDays(90)));

        List<Medicine> expiredWithStock = medicineRepository.findExpiredWithStock(today);
        long expiredUnits = expiredWithStock.stream().mapToLong(Medicine::getCurrentStock).sum();
        summary.setExpiredStockUnits(expiredUnits);

        if (isOwner) {
            BigDecimal totalLoss = expiredRecordRepository.findAll().stream()
                    .map(r -> r.getLossValue() != null ? r.getLossValue() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            summary.setExpiredLossValue(totalLoss);
        }

        summary.setTotalExpiredRecords(expiredRecordRepository.count());
        summary.setPendingDisposalCount(expiredRecordRepository.countByDisposalStatus("PENDING_DISPOSAL"));
        return summary;
    }

    @Transactional(readOnly = true)
    public Page<MedicineDto> getExpiringMedicines(int days, int page, int size, boolean isOwner) {
        int effectiveDays = (days == 30 || days == 60 || days == 90 || days > 0) ? days : 30;
        LocalDate today = LocalDate.now();
        LocalDate threshold = today.plusDays(effectiveDays);
        Pageable pageable = PageRequest.of(page, size, Sort.by("expiryDate").ascending());
        return medicineRepository.findExpiringSoon(today, threshold, pageable)
                .map(m -> MedicineDto.fromEntity(m, isOwner));
    }

    @Transactional(readOnly = true)
    public Page<MedicineDto> getExpiredMedicines(int page, int size, boolean isOwner) {
        LocalDate today = LocalDate.now();
        Pageable pageable = PageRequest.of(page, size, Sort.by("expiryDate").ascending());
        return medicineRepository.findExpired(today, pageable)
                .map(m -> MedicineDto.fromEntity(m, isOwner));
    }

    @Transactional(readOnly = true)
    public Page<MedicineDto> getBatchesFefo(String query, int page, int size, boolean isOwner) {
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        Pageable pageable = PageRequest.of(page, size);
        return medicineRepository.findAllBatchesFefoOrder(cleanQuery, pageable)
                .map(m -> MedicineDto.fromEntity(m, isOwner));
    }

    @Transactional
    public Page<ExpiredStockRecordDto> getExpiredRecords(String status, int page, int size, boolean isOwner, String username) {
        syncExpiredRecordsInternal(username != null ? username : "SYSTEM");
        Pageable pageable = PageRequest.of(page, size);
        String cleanStatus = (status != null && !status.trim().isEmpty()) ? status.trim().toUpperCase() : null;
        return expiredRecordRepository.findFiltered(cleanStatus, pageable)
                .map(r -> ExpiredStockRecordDto.fromEntity(r, isOwner));
    }

    @Transactional
    public int syncExpiredRecords(String username) {
        return syncExpiredRecordsInternal(username);
    }

    @Transactional
    public ExpiredStockRecordDto disposeExpiredRecord(Long recordId, String disposalStatus, String notes, String username) {
        ExpiredStockRecord record = expiredRecordRepository.findById(recordId)
                .orElseThrow(() -> CustomException.notFound("Expired stock record not found with ID: " + recordId));

        String targetStatus = (disposalStatus != null && !disposalStatus.isBlank())
                ? disposalStatus.trim().toUpperCase()
                : "DISPOSED";
        if (!"DISPOSED".equals(targetStatus) && !"RETURNED_TO_VENDOR".equals(targetStatus)) {
            throw CustomException.badRequest("Invalid disposal status. Allowed: DISPOSED, RETURNED_TO_VENDOR.");
        }

        // Write off remaining expired stock from medicine batch if still > 0
        Medicine med = record.getMedicine();
        if (med != null && med.getCurrentStock() > 0) {
            int prevStock = med.getCurrentStock();
            med.setCurrentStock(0);
            med.setUpdatedBy(username);
            medicineRepository.save(med);

            String movementReason = "Expired stock " + ( "RETURNED_TO_VENDOR".equals(targetStatus) ? "returned to vendor " : "written off" )
                    + (med.getSupplierName() != null && !med.getSupplierName().isBlank() ? med.getSupplierName() : " (vendor not recorded)")
                    + (med.getSupplierId() != null && !med.getSupplierId().isBlank() ? " [Supplier ID: " + med.getSupplierId() + "]" : "")
                    + (notes != null && !notes.isBlank() ? ": " + notes : "");
            StockMovement movement = new StockMovement(
                    med,
                    med.getName(),
                    med.getBatchNumber(),
                    "RETURNED_TO_VENDOR".equals(targetStatus) ? StockMovementType.RETURN : StockMovementType.ADJUSTMENT,
                    prevStock,
                    prevStock,
                    0,
                    "EXP-" + record.getId(),
                    movementReason,
                    username
            );
            stockMovementRepository.save(movement);
        }

        record.setDisposalStatus(targetStatus);
        if (notes != null && !notes.isBlank()) {
            record.setNotes(notes.trim());
        }
        record.setDisposedAt(LocalDateTime.now());
        record.setDisposedBy(username);

        ExpiredStockRecord saved = expiredRecordRepository.save(record);

        if (employeeActivityService != null) {
            employeeActivityService.logByUsername(username, "EXPIRED_STOCK_DISPOSED", "EXPIRY",
                    "Marked expired batch " + record.getBatchNumber() + " (" + record.getMedicineName() + ") as " + targetStatus,
                    "EXP-" + record.getId());
        }

        return ExpiredStockRecordDto.fromEntity(saved, true);
    }

    private int syncExpiredRecordsInternal(String username) {
        LocalDate today = LocalDate.now();
        List<Medicine> expiredWithStock = medicineRepository.findExpiredWithStock(today);
        int createdOrUpdated = 0;

        for (Medicine med : expiredWithStock) {
            ExpiredStockRecord existing = expiredRecordRepository.findByMedicineId(med.getId()).orElse(null);
            BigDecimal purchasePrice = med.getPurchasePrice() != null ? med.getPurchasePrice() : BigDecimal.ZERO;
            BigDecimal loss = purchasePrice.multiply(BigDecimal.valueOf(med.getCurrentStock()));

            if (existing == null) {
                ExpiredStockRecord record = new ExpiredStockRecord();
                record.setMedicine(med);
                record.setMedicineName(med.getName());
                record.setGenericName(med.getGenericName());
                record.setBatchNumber(med.getBatchNumber());
                record.setManufacturingDate(med.getManufacturingDate());
                record.setExpiryDate(med.getExpiryDate());
                record.setExpiredQuantity(med.getCurrentStock());
                record.setPurchasePrice(purchasePrice);
                record.setLossValue(loss);
                record.setDisposalStatus("PENDING_DISPOSAL");
                record.setNotes("Auto-recorded expired batch from inventory");
                record.setRecordedBy(username);
                expiredRecordRepository.save(record);
                createdOrUpdated++;
            } else if ("PENDING_DISPOSAL".equalsIgnoreCase(existing.getDisposalStatus())
                    && !med.getCurrentStock().equals(existing.getExpiredQuantity())) {
                existing.setExpiredQuantity(med.getCurrentStock());
                existing.setLossValue(loss);
                expiredRecordRepository.save(existing);
                createdOrUpdated++;
            }
        }
        return createdOrUpdated;
    }
}
