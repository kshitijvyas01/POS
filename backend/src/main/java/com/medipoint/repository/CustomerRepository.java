package com.medipoint.repository;

import com.medipoint.model.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByPhone(String phone);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndIdNot(String phone, Long id);

    @Query("SELECT c FROM Customer c WHERE " +
           "(:status IS NULL OR :status = '' OR c.status = :status) AND (" +
           ":query IS NULL OR :query = '' OR " +
           "LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(c.phone) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(c.email) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "(:numericId IS NOT NULL AND c.id = :numericId)) " +
           "ORDER BY c.id DESC")
    Page<Customer> searchCustomers(@Param("query") String query,
                                   @Param("numericId") Long numericId,
                                   @Param("status") String status,
                                   Pageable pageable);

    @Query("SELECT c FROM Customer c WHERE c.status = 'ACTIVE' AND (" +
           ":query IS NULL OR :query = '' OR " +
           "LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(c.phone) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "(:numericId IS NOT NULL AND c.id = :numericId)) " +
           "ORDER BY c.name ASC")
    List<Customer> quickSearchActive(@Param("query") String query,
                                     @Param("numericId") Long numericId,
                                     Pageable pageable);

    long countByStatus(String status);
}
