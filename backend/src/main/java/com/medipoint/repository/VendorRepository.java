package com.medipoint.repository;

import com.medipoint.model.Vendor;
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
public interface VendorRepository extends JpaRepository<Vendor, Long> {

    Optional<Vendor> findByPhone(String phone);

    Optional<Vendor> findByNameIgnoreCase(String name);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndIdNot(String phone, Long id);

    @Query("SELECT v FROM Vendor v WHERE " +
           "(:status IS NULL OR :status = '' OR v.status = :status) AND (" +
           ":query IS NULL OR :query = '' OR " +
           "LOWER(v.name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(v.contactPerson) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(v.phone) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(v.email) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "(:numericId IS NOT NULL AND v.id = :numericId)) " +
           "ORDER BY v.name ASC")
    Page<Vendor> searchVendors(@Param("query") String query,
                               @Param("numericId") Long numericId,
                               @Param("status") String status,
                               Pageable pageable);

    List<Vendor> findByStatusOrderByNameAsc(String status);

    @Query("SELECT COALESCE(SUM(v.pendingPayment), 0) FROM Vendor v WHERE v.status = 'ACTIVE'")
    BigDecimal sumTotalPendingPayment();

    long countByStatus(String status);
}
