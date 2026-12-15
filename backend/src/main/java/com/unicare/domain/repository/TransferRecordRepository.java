package com.unicare.domain.repository;

import com.unicare.domain.entity.TransferRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransferRecordRepository extends JpaRepository<TransferRecord, Long> {

    Optional<TransferRecord> findByMedicalCheckupId(Long checkupId);

    boolean existsByRecordCode(String recordCode);

    boolean existsByMedicalCheckupId(Long checkupId);

    @Query("SELECT t FROM TransferRecord t " +
           "JOIN FETCH t.medicalCheckup mc " +
           "JOIN FETCH mc.student s " +
           "LEFT JOIN FETCH s.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "WHERE t.transferredAt >= :startTime " +
           "AND t.transferredAt < :endTime " +
           "AND (:facultyId IS NULL OR f.id = :facultyId)")
    List<TransferRecord> findForDashboardReport(
            @Param("startTime") OffsetDateTime startTime,
            @Param("endTime") OffsetDateTime endTime,
            @Param("facultyId") Integer facultyId
    );
}
