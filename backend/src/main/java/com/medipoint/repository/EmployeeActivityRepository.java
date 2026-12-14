package com.medipoint.repository;

import com.medipoint.model.EmployeeActivity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EmployeeActivityRepository extends JpaRepository<EmployeeActivity, Long> {

    @Query("SELECT a FROM EmployeeActivity a WHERE " +
           "(:userId IS NULL OR a.user.id = :userId) AND " +
           "(:module IS NULL OR :module = '' OR UPPER(a.module) = UPPER(:module)) " +
           "ORDER BY a.createdAt DESC")
    Page<EmployeeActivity> findFiltered(@Param("userId") Long userId,
                                        @Param("module") String module,
                                        Pageable pageable);

    List<EmployeeActivity> findTop20ByUserIdOrderByCreatedAtDesc(Long userId);

    @Modifying
    @Query("UPDATE EmployeeActivity a SET a.user = null WHERE a.user.id = :userId")
    void detachUser(@Param("userId") Long userId);
}
