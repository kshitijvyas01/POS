package com.medipoint.service;

import com.medipoint.dto.PurchaseItemRequestDto;
import com.medipoint.dto.PurchaseRequestDto;
import com.medipoint.dto.PurchaseResponseDto;
import com.medipoint.exception.CustomException;
import com.medipoint.model.*;
import com.medipoint.repository.MedicineRepository;
import com.medipoint.repository.PurchaseRepository;
import com.medipoint.repository.StockMovementRepository;
import com.medipoint.repository.VendorRepository;
import org.junit.jupiter.api.BeforeEach;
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
class PurchaseServiceTest {

    @Mock
    private PurchaseRepository purchaseRepository;

    @Mock
    private VendorRepository vendorRepository;

    @Mock
    private MedicineRepository medicineRepository;

    @Mock
    private StockMovementRepository stockMovementRepository;

    @Mock
    private VendorService vendorService;

    @InjectMocks
    private PurchaseService purchaseService;

    private Vendor vendor;
    private Medicine existingBatch;

    @BeforeEach
    void setUp() {
        vendor = new Vendor("Apollo Med Logistics", "Raghav", "+91 98101 11223", "orders@apollo.in", "Mumbai", null, BigDecimal.ZERO, null, "owner");
        vendor.setId(1L);

        existingBatch = new Medicine(
                "Paracetamol 500mg", "Acetaminophen", "Crocin", "Pain Relief", "GSK",
                "PCM-BATCH-01", LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(12),
                new BigDecimal("15.00"), new BigDecimal("28.00"), 20, 10,
                "Strip", "VEND-1", "Apollo Med Logistics", "Desc", "ACTIVE"
        );
        existingBatch.setId(10L);
    }

    @Test
    @DisplayName("Pending purchase order must NOT increase inventory stock")
    void testPendingPurchaseDoesNotIncreaseStock() {
        PurchaseItemRequestDto item = new PurchaseItemRequestDto();
        item.setMedicineName("Paracetamol 500mg");
        item.setBatchNumber("PCM-BATCH-01");
        item.setManufacturingDate(LocalDate.now().minusDays(10));
        item.setExpiryDate(LocalDate.now().plusMonths(18));
        item.setQuantity(50);
        item.setPurchasePrice(new BigDecimal("15.00"));
        item.setTaxPercent(new BigDecimal("5.00"));

        PurchaseRequestDto req = new PurchaseRequestDto();
        req.setVendorId(1L);
        req.setStatus(PurchaseStatus.PENDING);
        req.setItems(List.of(item));

        when(vendorRepository.findById(1L)).thenReturn(Optional.of(vendor));
        when(purchaseRepository.countTodayPurchases(any(), any())).thenReturn(0L);
        when(purchaseRepository.existsByPurchaseNumber(any())).thenReturn(false);
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> {
            Purchase p = inv.getArgument(0);
            p.setId(100L);
            return p;
        });

        PurchaseResponseDto response = purchaseService.createPurchase(req, "owner@medipoint.com");

        assertEquals(PurchaseStatus.PENDING, response.getStatus());
        assertFalse(response.isStockUpdated());
        assertEquals(new BigDecimal("787.50"), response.getTotalAmount()); // 50*15 = 750 + 5% (37.50)
        assertEquals(20, existingBatch.getCurrentStock(), "Stock must remain unchanged for PENDING purchase");
        verify(medicineRepository, never()).save(any());
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    @DisplayName("Marking PENDING purchase as RECEIVED increases stock exactly once and blocks duplicate receive")
    void testReceivePurchaseUpdatesStockExactlyOnce() {
        Purchase pendingPo = new Purchase();
        pendingPo.setId(200L);
        pendingPo.setPurchaseNumber("PO-20261214-0001");
        pendingPo.setInvoiceNumber("PINV-20261214-0001");
        pendingPo.setVendor(vendor);
        pendingPo.setVendorName(vendor.getName());
        pendingPo.setStatus(PurchaseStatus.PENDING);
        pendingPo.setStockUpdated(false);
        pendingPo.setTotalAmount(new BigDecimal("750.00"));

        PurchaseItem pItem = new PurchaseItem();
        pItem.setMedicineName("Paracetamol 500mg");
        pItem.setBatchNumber("PCM-BATCH-01");
        pItem.setQuantity(30);
        pItem.setPurchasePrice(new BigDecimal("15.00"));
        pItem.setExpiryDate(LocalDate.now().plusMonths(12));
        pendingPo.addItem(pItem);

        when(purchaseRepository.findById(200L)).thenReturn(Optional.of(pendingPo));
        when(medicineRepository.findByNameIgnoreCaseAndBatchNumberIgnoreCase("Paracetamol 500mg", "PCM-BATCH-01"))
                .thenReturn(Optional.of(existingBatch));
        when(medicineRepository.save(any(Medicine.class))).thenAnswer(inv -> inv.getArgument(0));
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1st receive -> stock increases 20 + 30 = 50
        PurchaseResponseDto received = purchaseService.updatePurchaseStatus(200L, PurchaseStatus.RECEIVED, "owner@medipoint.com");
        assertEquals(PurchaseStatus.RECEIVED, received.getStatus());
        assertTrue(received.isStockUpdated());
        assertEquals(50, existingBatch.getCurrentStock());
        verify(stockMovementRepository, times(1)).save(any(StockMovement.class));
        verify(vendorService, times(1)).syncVendorPendingPayment(1L);

        // 2nd receive attempt -> must throw and NOT increase stock again
        CustomException ex = assertThrows(CustomException.class,
                () -> purchaseService.updatePurchaseStatus(200L, PurchaseStatus.RECEIVED, "owner@medipoint.com"));
        assertTrue(ex.getMessage().contains("already RECEIVED"));
        assertEquals(50, existingBatch.getCurrentStock(), "Stock must NEVER be increased twice");
    }

    @Test
    @DisplayName("Cancelling PENDING purchase must NOT increase stock and blocks future receive")
    void testCancelPurchaseNeverUpdatesStock() {
        Purchase pendingPo = new Purchase();
        pendingPo.setId(201L);
        pendingPo.setPurchaseNumber("PO-20261214-0002");
        pendingPo.setVendor(vendor);
        pendingPo.setVendorName(vendor.getName());
        pendingPo.setStatus(PurchaseStatus.PENDING);
        pendingPo.setStockUpdated(false);

        when(purchaseRepository.findById(201L)).thenReturn(Optional.of(pendingPo));
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> inv.getArgument(0));

        PurchaseResponseDto cancelled = purchaseService.updatePurchaseStatus(201L, PurchaseStatus.CANCELLED, "owner@medipoint.com");
        assertEquals(PurchaseStatus.CANCELLED, cancelled.getStatus());
        assertFalse(cancelled.isStockUpdated());
        verify(medicineRepository, never()).save(any());

        assertThrows(CustomException.class,
                () -> purchaseService.updatePurchaseStatus(201L, PurchaseStatus.RECEIVED, "owner@medipoint.com"));
    }
}
