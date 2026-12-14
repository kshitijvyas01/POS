package com.medipoint.service;

import com.medipoint.dto.SaleItemRequestDto;
import com.medipoint.dto.SaleRequestDto;
import com.medipoint.dto.SaleResponseDto;
import com.medipoint.exception.CustomException;
import com.medipoint.model.*;
import com.medipoint.repository.CustomerRepository;
import com.medipoint.repository.MedicineRepository;
import com.medipoint.repository.SaleItemRepository;
import com.medipoint.repository.SaleRepository;
import com.medipoint.repository.StockMovementRepository;
import com.medipoint.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final MedicineRepository medicineRepository;
    private final StockMovementRepository stockMovementRepository;

    @Autowired(required = false)
    private CustomerRepository customerRepository;

    @Autowired(required = false)
    private EmployeeActivityService employeeActivityService;

    public SaleService(SaleRepository saleRepository,
                       SaleItemRepository saleItemRepository,
                       MedicineRepository medicineRepository,
                       StockMovementRepository stockMovementRepository) {
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.medicineRepository = medicineRepository;
        this.stockMovementRepository = stockMovementRepository;
    }

    @Transactional
    public SaleResponseDto checkout(SaleRequestDto request, UserPrincipal currentUser) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw CustomException.badRequest("Cannot process checkout: Cart is empty.");
        }

        String requestedPaymentMethod = request.getPaymentMethod() == null || request.getPaymentMethod().isBlank()
                ? "CASH" : request.getPaymentMethod().trim().toUpperCase(Locale.ROOT);
        String requestedPaymentStatus = request.getPaymentStatus() == null || request.getPaymentStatus().isBlank()
                ? "PAID" : request.getPaymentStatus().trim().toUpperCase(Locale.ROOT);
        if (!List.of("CASH", "UPI", "CARD", "OTHER").contains(requestedPaymentMethod)) {
            throw CustomException.badRequest("Invalid payment method. Allowed: CASH, UPI, CARD, OTHER.");
        }
        if (!List.of("PAID", "PENDING").contains(requestedPaymentStatus)) {
            throw CustomException.badRequest("Invalid payment status. Allowed: PAID, PENDING.");
        }
        if (request.getDiscount() != null && request.getDiscount().compareTo(BigDecimal.ZERO) < 0) {
            throw CustomException.badRequest("Discount cannot be negative.");
        }
        if (request.getTax() != null && request.getTax().compareTo(BigDecimal.ZERO) < 0) {
            throw CustomException.badRequest("Tax cannot be negative.");
        }

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        boolean isOwner = currentUser.getRole() == UserRole.OWNER;

        // UUID-based suffix avoids count-then-insert collisions during simultaneous checkouts.
        String datePrefix = today.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String invoiceNumber;
        do {
            invoiceNumber = "MED-" + datePrefix + "-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(Locale.ROOT);
        } while (saleRepository.existsByInvoiceNumber(invoiceNumber));

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalProfit = BigDecimal.ZERO;
        int totalItemsCount = 0;
        List<SaleItem> saleItems = new ArrayList<>();

        // 2. Validate items, check expiry, allocate using FEFO (First Expiry, First Out), compute totals
        for (SaleItemRequestDto itemReq : request.getItems()) {
            if (itemReq.getMedicineId() == null) {
                throw CustomException.badRequest("Medicine ID cannot be null in cart.");
            }
            if (itemReq.getQuantity() == null || itemReq.getQuantity() <= 0) {
                throw CustomException.badRequest("Invalid quantity for medicine ID: " + itemReq.getMedicineId());
            }

            Medicine requestedMedicine = medicineRepository.findById(itemReq.getMedicineId())
                    .orElseThrow(() -> CustomException.notFound("Medicine not found with ID: " + itemReq.getMedicineId()));

            // Safety Rule 1: Active medicine check
            if (!"ACTIVE".equalsIgnoreCase(requestedMedicine.getStatus())) {
                throw CustomException.badRequest("Medicine '" + requestedMedicine.getName() + "' is inactive and cannot be sold.");
            }

            // Safety Rule 2: Expiry check (Expired medicines cannot be sold)
            if (requestedMedicine.isExpired()) {
                throw CustomException.badRequest("Medicine '" + requestedMedicine.getName() + "' (Batch " + requestedMedicine.getBatchNumber() + ") is expired on " + requestedMedicine.getExpiryDate() + " and cannot be sold.");
            }

            // FEFO Batch Allocation: check earliest-expiring active non-expired batches of this medicine
            List<Medicine> fefoBatches = medicineRepository.findAvailableBatchesFefo(requestedMedicine.getName(), today);
            if (fefoBatches == null || fefoBatches.isEmpty()) {
                // Fallback to requested single batch (also preserves mocked single-medicine unit tests)
                if (requestedMedicine.getCurrentStock() < itemReq.getQuantity()) {
                    throw CustomException.badRequest("Insufficient stock for '" + requestedMedicine.getName() + "'. Available stock: " + requestedMedicine.getCurrentStock() + ", requested quantity: " + itemReq.getQuantity());
                }
                fefoBatches = List.of(requestedMedicine);
            } else {
                int totalAvailable = fefoBatches.stream().mapToInt(Medicine::getCurrentStock).sum();
                if (totalAvailable < itemReq.getQuantity()) {
                    throw CustomException.badRequest("Insufficient stock for '" + requestedMedicine.getName() + "'. Available stock: " + totalAvailable + ", requested quantity: " + itemReq.getQuantity());
                }
            }

            int remainingToAllocate = itemReq.getQuantity();
            for (Medicine batch : fefoBatches) {
                if (remainingToAllocate <= 0) break;
                if (batch.isExpired() || !"ACTIVE".equalsIgnoreCase(batch.getStatus()) || batch.getCurrentStock() <= 0) {
                    continue;
                }

                int takeQty = Math.min(remainingToAllocate, batch.getCurrentStock());
                BigDecimal sellingPrice = batch.getSellingPrice();
                BigDecimal purchasePrice = batch.getPurchasePrice();

                BigDecimal itemSubtotal = sellingPrice.multiply(BigDecimal.valueOf(takeQty));
                BigDecimal itemProfit = sellingPrice.subtract(purchasePrice).multiply(BigDecimal.valueOf(takeQty));

                subtotal = subtotal.add(itemSubtotal);
                totalProfit = totalProfit.add(itemProfit);
                totalItemsCount += takeQty;

                int prevStock = batch.getCurrentStock();
                int newStock = prevStock - takeQty;
                batch.setCurrentStock(newStock);
                batch.setUpdatedBy(currentUser.getUsername());
                medicineRepository.save(batch);

                StockMovement movement = new StockMovement(
                        batch,
                        batch.getName(),
                        batch.getBatchNumber(),
                        StockMovementType.SALE,
                        takeQty,
                        prevStock,
                        newStock,
                        invoiceNumber,
                        "Sale checkout (FEFO): " + invoiceNumber,
                        currentUser.getUsername()
                );
                stockMovementRepository.save(movement);

                SaleItem saleItem = new SaleItem(
                        null,
                        batch,
                        batch.getName(),
                        batch.getBatchNumber(),
                        takeQty,
                        sellingPrice,
                        purchasePrice,
                        itemSubtotal,
                        itemProfit
                );
                saleItems.add(saleItem);

                remainingToAllocate -= takeQty;
            }
        }

        // 3. Resolve & link Customer record if applicable
        Long resolvedCustomerId = null;
        String resolvedCustomerName = request.getCustomerName() != null && !request.getCustomerName().isBlank()
                ? request.getCustomerName().trim() : "Walk-in Customer";
        String resolvedCustomerPhone = request.getCustomerPhone() != null && !request.getCustomerPhone().isBlank()
                ? request.getCustomerPhone().trim() : null;
        String resolvedCustomerEmail = request.getCustomerEmail() != null && !request.getCustomerEmail().isBlank()
                ? request.getCustomerEmail().trim() : null;

        if (customerRepository != null) {
            if (request.getCustomerId() != null) {
                Customer customer = customerRepository.findById(request.getCustomerId())
                        .orElseThrow(() -> CustomException.notFound("Customer not found with ID: " + request.getCustomerId()));
                resolvedCustomerId = customer.getId();
                if (request.getCustomerName() == null || request.getCustomerName().isBlank() || "Walk-in Customer".equalsIgnoreCase(resolvedCustomerName)) {
                    resolvedCustomerName = customer.getName();
                }
                if (resolvedCustomerPhone == null) resolvedCustomerPhone = customer.getPhone();
                if (resolvedCustomerEmail == null) resolvedCustomerEmail = customer.getEmail();
            } else if (resolvedCustomerPhone != null) {
                Customer existing = customerRepository.findByPhone(resolvedCustomerPhone).orElse(null);
                if (existing != null) {
                    resolvedCustomerId = existing.getId();
                    if ("Walk-in Customer".equalsIgnoreCase(resolvedCustomerName)) {
                        resolvedCustomerName = existing.getName();
                    }
                    if (resolvedCustomerEmail == null) resolvedCustomerEmail = existing.getEmail();
                } else if (!"Walk-in Customer".equalsIgnoreCase(resolvedCustomerName)) {
                    Customer newCustomer = new Customer(
                            resolvedCustomerName,
                            resolvedCustomerPhone,
                            resolvedCustomerEmail,
                            null,
                            "Auto-created during POS billing",
                            currentUser.getUsername()
                    );
                    Customer savedCustomer = customerRepository.save(newCustomer);
                    resolvedCustomerId = savedCustomer.getId();
                }
            }
        }

        // Apply discount and tax
        BigDecimal discount = request.getDiscount() != null ? request.getDiscount() : BigDecimal.ZERO;
        BigDecimal tax = request.getTax() != null ? request.getTax() : BigDecimal.ZERO;
        if (discount.compareTo(BigDecimal.ZERO) < 0) {
            throw CustomException.badRequest("Discount cannot be negative.");
        }
        if (tax.compareTo(BigDecimal.ZERO) < 0) {
            throw CustomException.badRequest("Tax cannot be negative.");
        }
        if (discount.compareTo(subtotal) > 0) {
            throw CustomException.badRequest("Discount cannot exceed the sale subtotal.");
        }
        BigDecimal totalAmount = subtotal.subtract(discount).add(tax);

        BigDecimal netProfit = totalProfit.subtract(discount);

        String paymentMethod = requestedPaymentMethod;
        String paymentStatus = requestedPaymentStatus;

        Sale sale = new Sale(
                invoiceNumber,
                resolvedCustomerId,
                resolvedCustomerName,
                resolvedCustomerPhone,
                resolvedCustomerEmail,
                currentUser.getId(),
                currentUser.getFullName(),
                totalItemsCount,
                subtotal,
                discount,
                tax,
                totalAmount,
                netProfit,
                paymentMethod,
                paymentStatus,
                now,
                currentUser.getUsername()
        );

        for (SaleItem item : saleItems) {
            sale.addItem(item);
        }

        Sale savedSale = saleRepository.save(sale);

        if (employeeActivityService != null) {
            employeeActivityService.log(
                    currentUser,
                    "SALE_CREATED",
                    "POS",
                    "Completed POS bill " + invoiceNumber + " for " + resolvedCustomerName + " (₹" + totalAmount + ")",
                    invoiceNumber
            );
        }

        return SaleResponseDto.fromEntity(savedSale, isOwner);
    }

    @Transactional(readOnly = true)
    public Page<SaleResponseDto> getSales(String query, Long workerId, LocalDateTime startDate,
                                          LocalDateTime endDate, int page, int size, boolean isOwner) {
        Pageable pageable = PageRequest.of(page, size);
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;

        return saleRepository.filterSales(cleanQuery, workerId, startDate, endDate, pageable)
                .map(s -> SaleResponseDto.fromEntity(s, isOwner));
    }

    @Transactional(readOnly = true)
    public SaleResponseDto getSaleById(Long id, boolean isOwner) {
        Sale sale = saleRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Sale not found with ID: " + id));
        return SaleResponseDto.fromEntity(sale, isOwner);
    }

    @Transactional(readOnly = true)
    public SaleResponseDto getSaleByInvoiceNumber(String invoiceNumber, boolean isOwner) {
        Sale sale = saleRepository.findByInvoiceNumber(invoiceNumber)
                .orElseThrow(() -> CustomException.notFound("Sale not found with Invoice: " + invoiceNumber));
        return SaleResponseDto.fromEntity(sale, isOwner);
    }
}
