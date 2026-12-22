/**
 * Repository quản lý truy vấn dữ liệu cho thực thể Shift (Ca khám).
 */
package com.unicare.domain.repository;

import com.unicare.domain.entity.Shift;
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.ShiftStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ShiftRepository extends JpaRepository<Shift, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Shift s WHERE s.id = :id")
    Optional<Shift> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT s FROM Shift s JOIN FETCH s.staff st JOIN FETCH st.user ORDER BY s.shiftDate ASC, s.startTime ASC")
    List<Shift> findAllWithDoctor();

    @Query("SELECT s FROM Shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "WHERE (CAST(:date AS date) IS NULL OR s.shiftDate = :date) " +
           "AND (CAST(:fromDate AS date) IS NULL OR s.shiftDate >= :fromDate) " +
           "AND (CAST(:toDate AS date) IS NULL OR s.shiftDate <= :toDate) " +
           "AND (CAST(:doctorId AS long) IS NULL OR st.id = :doctorId) " +
           "AND (:serviceType IS NULL OR s.shiftType = :serviceType) " +
           "AND (:status IS NULL OR s.status = :status) " +
           "AND (:room = '' OR (s.room IS NOT NULL AND LOWER(s.room) LIKE LOWER(CONCAT('%', :room, '%')))) " +
           "ORDER BY s.shiftDate ASC, s.startTime ASC")
    List<Shift> searchShiftsWithDoctor(
            @Param("date") LocalDate date,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("doctorId") Long doctorId,
            @Param("serviceType") ServiceType serviceType,
            @Param("status") ShiftStatus status,
            @Param("room") String room
    );

    @Query("SELECT s FROM Shift s JOIN FETCH s.staff st JOIN FETCH st.user WHERE s.id = :id")
    Optional<Shift> findByIdWithDoctor(@Param("id") Long id);

    @Query("SELECT COUNT(s) > 0 FROM Shift s WHERE " +
           "s.staff.id = :staffId AND " +
           "s.shiftDate = :shiftDate AND " +
           "s.status <> com.unicare.domain.enums.ShiftStatus.ENDED AND " +
           "s.startTime < :endTime AND s.endTime > :startTime")
    boolean existsOverlappingShift(
            @Param("staffId") Long staffId,
            @Param("shiftDate") LocalDate shiftDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime
    );

    @Query("SELECT COUNT(s) > 0 FROM Shift s WHERE " +
           "s.id <> :excludeId AND " +
           "s.staff.id = :staffId AND " +
           "s.shiftDate = :shiftDate AND " +
           "s.status <> com.unicare.domain.enums.ShiftStatus.ENDED AND " +
           "s.startTime < :endTime AND s.endTime > :startTime")
    boolean existsOverlappingShiftExcludingId(
            @Param("excludeId") Long excludeId,
            @Param("staffId") Long staffId,
            @Param("shiftDate") LocalDate shiftDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime
    );

    @Query("SELECT COUNT(s) > 0 FROM Shift s WHERE " +
           "s.room IS NOT NULL AND LOWER(s.room) = LOWER(:room) AND " +
           "s.shiftDate = :shiftDate AND " +
           "s.status <> com.unicare.domain.enums.ShiftStatus.ENDED AND " +
           "s.startTime < :endTime AND s.endTime > :startTime")
    boolean existsOverlappingRoom(
            @Param("room") String room,
            @Param("shiftDate") LocalDate shiftDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime
    );

    @Query("SELECT COUNT(s) > 0 FROM Shift s WHERE " +
           "s.id <> :excludeId AND " +
           "s.room IS NOT NULL AND LOWER(s.room) = LOWER(:room) AND " +
           "s.shiftDate = :shiftDate AND " +
           "s.status <> com.unicare.domain.enums.ShiftStatus.ENDED AND " +
           "s.startTime < :endTime AND s.endTime > :startTime")
    boolean existsOverlappingRoomExcludingId(
            @Param("excludeId") Long excludeId,
            @Param("room") String room,
            @Param("shiftDate") LocalDate shiftDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime
    );

    @Query("SELECT s FROM Shift s " +
           "WHERE s.status IN (com.unicare.domain.enums.ShiftStatus.OPEN, com.unicare.domain.enums.ShiftStatus.FULL) " +
           "AND s.shiftDate <= :maxDate")
    List<Shift> findActiveShiftsUpToDate(@Param("maxDate") LocalDate maxDate);
}
