package com.medipoint.service;

import com.medipoint.dto.*;
import com.medipoint.model.*;
import com.medipoint.repository.*;
import com.medipoint.security.UserPrincipal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpiryAndFefoTest {

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private SaleItemRepository saleItemRepository;

    @Mock
    private MedicineRepository medicineRepository;

    @Mock
    private StockMovementRepository stockMovementRepository;

    @Mock
    private ExpiredStockRecordRepository expiredRecordRepository;

    @InjectMocks
    private SaleService saleService;

    @InjectMocks
    private ExpiryService expiryService;

    @Test
    @DisplayName("Checkout allocates stock across multiple batches using FEFO (First Expiry, First Out)")
    void testFefoMultiBatchAllocation() {
        User owner = new User("Owner", "owner@medipoint.com", "999", "hash", UserRole.OWNER, UserStatus.ACTIVE);
        owner.setId(1L);
        UserPrincipal principal = UserPrincipal.create(owner);

        // Batch A expires sooner (20 days) with 3 units
        Medicine batchA = new Medicine(
                "Paracetamol 500mg", "Acetaminophen", "Crocin", "Pain Relief", "GSK",
                "BATCH-EARLY", LocalDate.now().minusMonths(10), LocalDate.now().plusDays(20),
                new BigDecimal("10.00"), new BigDecimal("20.00"), 3, 5,
                "Strip", "SUP-1", "Dist", "Early expiry", "ACTIVE"
        );
        batchA.setId(101L);

        // Batch B expires later (180 days) with 10 units
        Medicine batchB = new Medicine(
                "Paracetamol 500mg", "Acetaminophen", "Crocin", "Pain Relief", "GSK",
                "BATCH-LATER", LocalDate.now().minusMonths(1), LocalDate.now().plusDays(180),
                new BigDecimal("10.00"), new BigDecimal("20.00"), 10, 5,
                "Strip", "SUP-1", "Dist", "Later expiry", "ACTIVE"
        );
        batchB.setId(102L);

        when(saleRepository.countTodaySales(any(), any())).thenReturn(0L);
        when(saleRepository.existsByInvoiceNumber(any())).thenReturn(false);
        when(medicineRepository.findById(102L)).thenReturn(Optional.of(batchB));
        when(medicineRepository.findAvailableBatchesFefo(eq("Paracetamol 500mg"), any(LocalDate.class)))
                .thenReturn(List.of(batchA, batchB));
        when(saleRepository.save(any(Sale.class))).thenAnswer(inv -> {
            Sale s = inv.getArgument(0);
            s.setId(999L);
            return s;
        });

        SaleRequestDto request = new SaleRequestDto(
                "Walk-in", null, null, BigDecimal.ZERO, BigDecimal.ZERO, "CASH", "PAID",
                List.of(new SaleItemRequestDto(102L, 5))
        );

        SaleResponseDto result = saleService.checkout(request, principal);

        assertEquals(0, batchA.getCurrentStock(), "Earliest-expiring batch must be depleted first (3 taken)");
        assertEquals(8, batchB.getCurrentStock(), "Remaining 2 units must be deducted from later batch");
        assertEquals(2, result.getItems().size(), "Sale must snapshot both FEFO batch items");
        assertEquals(new BigDecimal("100.00"), result.getTotalAmount());
        verify(stockMovementRepository, times(2)).save(any(StockMovement.class));
    }

    @Test
    @DisplayName("Expiry summary returns 30/60/90 day counts and disposing expired record zeroes stock")
    void testExpirySummaryAndDisposal() {
        Medicine expiredMed = new Medicine(
                "Amoxicillin 250mg", "Amoxicillin", "Novamox", "Antibiotic", "Cipla",
                "AMX-EXP", LocalDate.now().minusMonths(18), LocalDate.now().minusDays(5),
                new BigDecimal("40.00"), new BigDecimal("70.00"), 12, 10,
                "Strip", "SUP-1", "Dist", "Expired", "ACTIVE"
        );
        expiredMed.setId(50L);

        ExpiredStockRecord record = new ExpiredStockRecord();
        record.setId(5L);
        record.setMedicine(expiredMed);
        record.setMedicineName(expiredMed.getName());
        record.setBatchNumber(expiredMed.getBatchNumber());
        record.setExpiryDate(expiredMed.getExpiryDate());
        record.setExpiredQuantity(12);
        record.setPurchasePrice(new BigDecimal("40.00"));
        record.setLossValue(new BigDecimal("480.00"));
        record.setDisposalStatus("PENDING_DISPOSAL");

        when(medicineRepository.findExpiredWithStock(any())).thenReturn(List.of(expiredMed));
        when(expiredRecordRepository.findByMedicineId(50L)).thenReturn(Optional.of(record));
        when(medicineRepository.countExpired(any())).thenReturn(1L);
        when(medicineRepository.countExpiringSoon(any(), eq(LocalDate.now().plusDays(30)))).thenReturn(2L);
        when(medicineRepository.countExpiringSoon(any(), eq(LocalDate.now().plusDays(60)))).thenReturn(4L);
        when(medicineRepository.countExpiringSoon(any(), eq(LocalDate.now().plusDays(90)))).thenReturn(6L);
        when(expiredRecordRepository.findAll()).thenReturn(List.of(record));
        when(expiredRecordRepository.count()).thenReturn(1L);
        when(expiredRecordRepository.countByDisposalStatus("PENDING_DISPOSAL")).thenReturn(1L);

        ExpirySummaryDto summary = expiryService.getSummary(true, "owner@medipoint.com");
        assertEquals(1L, summary.getExpiredCount());
        assertEquals(2L, summary.getExpiring30Count());
        assertEquals(4L, summary.getExpiring60Count());
        assertEquals(6L, summary.getExpiring90Count());
        assertEquals(new BigDecimal("480.00"), summary.getExpiredLossValue());

        when(expiredRecordRepository.findById(5L)).thenReturn(Optional.of(record));
        when(expiredRecordRepository.save(any(ExpiredStockRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        ExpiredStockRecordDto disposed = expiryService.disposeExpiredRecord(5L, "DISPOSED", "Destroyed safely", "owner@medipoint.com");
        assertEquals("DISPOSED", disposed.getDisposalStatus());
        assertEquals(0, expiredMed.getCurrentStock(), "Disposing expired stock record must write off medicine stock to 0");
        verify(stockMovementRepository, times(1)).save(any(StockMovement.class));
    }
}
