package com.medipoint.repository;

import com.medipoint.model.Purchase;
import com.medipoint.model.PurchaseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    Optional<Purchase> findByPurchaseNumber(String purchaseNumber);

    boolean existsByPurchaseNumber(String purchaseNumber);

    long countByStatus(PurchaseStatus status);

    @Query("SELECT COUNT(p) FROM Purchase p WHERE p.orderDate >= :startOfDay AND p.orderDate <= :endOfDay")
    long countTodayPurchases(@Param("startOfDay") java.time.LocalDateTime startOfDay,
                             @Param("endOfDay") java.time.LocalDateTime endOfDay);

    @Query("SELECT p FROM Purchase p WHERE " +
           "(:status IS NULL OR p.status = :status) AND " +
           "(:vendorId IS NULL OR p.vendor.id = :vendorId) AND (" +
           ":query IS NULL OR :query = '' OR " +
           "LOWER(p.purchaseNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(p.invoiceNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(p.vendorName) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY p.orderDate DESC")
    Page<Purchase> searchPurchases(@Param("query") String query,
                                   @Param("status") PurchaseStatus status,
                                   @Param("vendorId") Long vendorId,
                                   Pageable pageable);

    List<Purchase> findByVendorIdOrderByOrderDateDesc(Long vendorId);

    List<Purchase> findTop5ByOrderByOrderDateDesc();

    @Query("SELECT COALESCE(SUM(p.totalAmount - p.paidAmount), 0) FROM Purchase p " +
           "WHERE p.vendor.id = :vendorId AND p.status = 'RECEIVED' AND p.totalAmount > p.paidAmount")
    BigDecimal sumVendorPendingFromReceivedPurchases(@Param("vendorId") Long vendorId);

    @Query("SELECT COALESCE(SUM(p.totalAmount), 0) FROM Purchase p WHERE p.vendor.id = :vendorId AND p.status = 'RECEIVED'")
    BigDecimal sumVendorTotalPurchased(@Param("vendorId") Long vendorId);
}
