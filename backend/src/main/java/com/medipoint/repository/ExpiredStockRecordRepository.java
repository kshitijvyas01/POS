package com.medipoint.repository;

import com.medipoint.model.ExpiredStockRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ExpiredStockRecordRepository extends JpaRepository<ExpiredStockRecord, Long> {

    Optional<ExpiredStockRecord> findByMedicineId(Long medicineId);

    boolean existsByMedicineId(Long medicineId);

    @Query("SELECT e FROM ExpiredStockRecord e WHERE " +
           "(:status IS NULL OR :status = '' OR UPPER(e.disposalStatus) = UPPER(:status)) " +
           "ORDER BY e.expiryDate DESC, e.id DESC")
    Page<ExpiredStockRecord> findFiltered(@Param("status") String status, Pageable pageable);

    long countByDisposalStatus(String disposalStatus);
}
