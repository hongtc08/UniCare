package com.unicare.domain.repository;

import com.unicare.domain.entity.Appointment;
import com.unicare.domain.enums.ServiceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "JOIN FETCH a.student std " +
           "JOIN FETCH std.user su " +
           "LEFT JOIN FETCH std.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "WHERE a.id = :id")
    Optional<Appointment> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "JOIN FETCH a.student std " +
           "JOIN FETCH std.user su " +
           "LEFT JOIN FETCH std.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "WHERE std.id = :studentId " +
           "ORDER BY s.shiftDate DESC, s.startTime DESC, a.id DESC")
    List<Appointment> findByStudentIdWithDetails(@Param("studentId") Long studentId);

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "JOIN FETCH a.student std " +
           "JOIN FETCH std.user su " +
           "LEFT JOIN FETCH std.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "WHERE std.id = :studentId AND UPPER(a.status) = UPPER(:status) " +
           "ORDER BY s.shiftDate DESC, s.startTime DESC, a.id DESC")
    List<Appointment> findByStudentIdAndStatusWithDetails(
            @Param("studentId") Long studentId,
            @Param("status") String status
    );

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "JOIN FETCH a.student std " +
           "JOIN FETCH std.user su " +
           "LEFT JOIN FETCH std.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "WHERE st.id = :staffId " +
           "ORDER BY s.shiftDate ASC, s.startTime ASC, a.id ASC")
    List<Appointment> findByStaffIdWithDetails(@Param("staffId") Long staffId);

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "JOIN FETCH a.student std " +
           "JOIN FETCH std.user su " +
           "LEFT JOIN FETCH std.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "WHERE st.id = :staffId " +
           "AND (CAST(:date AS date) IS NULL OR s.shiftDate = :date) " +
           "AND (:serviceType IS NULL OR s.shiftType = :serviceType) " +
           "AND (:status = '' OR UPPER(a.status) = UPPER(:status)) " +
           "ORDER BY s.shiftDate ASC, s.startTime ASC, a.id ASC")
    List<Appointment> searchByStaffIdWithDetails(
            @Param("staffId") Long staffId,
            @Param("date") LocalDate date,
            @Param("serviceType") ServiceType serviceType,
            @Param("status") String status
    );

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "JOIN FETCH a.student std " +
           "JOIN FETCH std.user su " +
           "LEFT JOIN FETCH std.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "WHERE (:keyword = '' OR " +
           "LOWER(a.appointmentCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(std.studentCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(su.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (CAST(:doctorId AS long) IS NULL OR st.id = :doctorId) " +
           "AND (CAST(:facultyId AS integer) IS NULL OR f.id = :facultyId) " +
           "AND (CAST(:date AS date) IS NULL OR s.shiftDate = :date) " +
           "AND (CAST(:startTime AS time) IS NULL OR s.startTime = :startTime) " +
           "AND (:status = '' OR UPPER(a.status) = UPPER(:status)) " +
           "ORDER BY s.shiftDate DESC, s.startTime ASC, a.id DESC")
    List<Appointment> searchForAdminWithDetails(
            @Param("keyword") String keyword,
            @Param("doctorId") Long doctorId,
            @Param("facultyId") Integer facultyId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("status") String status
    );

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "JOIN FETCH a.student std " +
           "JOIN FETCH std.user su " +
           "LEFT JOIN FETCH std.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "ORDER BY s.shiftDate DESC, s.startTime ASC, a.id DESC")
    List<Appointment> findAllWithDetailsForAdmin();

    @Query("SELECT COUNT(a) > 0 FROM Appointment a " +
           "WHERE a.student.id = :studentId AND a.shift.id = :shiftId AND UPPER(a.status) = UPPER(:status)")
    boolean existsByStudentIdAndShiftIdAndStatus(
            @Param("studentId") Long studentId,
            @Param("shiftId") Long shiftId,
            @Param("status") String status
    );

    @Query("SELECT COUNT(a) > 0 FROM Appointment a " +
           "JOIN a.shift s " +
           "WHERE a.student.id = :studentId " +
           "AND UPPER(a.status) = UPPER(:status) " +
           "AND s.shiftDate = :shiftDate " +
           "AND s.startTime < :endTime " +
           "AND s.endTime > :startTime")
    boolean existsOverlappingAppointment(
            @Param("studentId") Long studentId,
            @Param("shiftDate") LocalDate shiftDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("status") String status
    );

    @Query("SELECT COUNT(a) > 0 FROM Appointment a " +
           "JOIN a.shift s " +
           "WHERE a.student.id = :studentId " +
           "AND a.id <> :excludedAppointmentId " +
           "AND UPPER(a.status) = UPPER(:status) " +
           "AND s.shiftDate = :shiftDate " +
           "AND s.startTime < :endTime " +
           "AND s.endTime > :startTime")
    boolean existsOverlappingAppointmentExcludingId(
            @Param("studentId") Long studentId,
            @Param("excludedAppointmentId") Long excludedAppointmentId,
            @Param("shiftDate") LocalDate shiftDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("status") String status
    );

    Optional<Appointment> findByAppointmentCode(String appointmentCode);

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "JOIN FETCH a.student std " +
           "JOIN FETCH std.user su " +
           "WHERE UPPER(a.status) = 'CONFIRMED' " +
           "AND a.isReminded = false " +
           "AND s.shiftDate IN :dates")
    List<Appointment> findUnremindedConfirmedForDates(@Param("dates") List<LocalDate> dates);

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH s.staff st " +
           "JOIN FETCH st.user u " +
           "JOIN FETCH a.student std " +
           "JOIN FETCH std.user su " +
           "WHERE UPPER(a.status) = 'CONFIRMED' " +
           "AND s.shiftDate <= :maxDate")
    List<Appointment> findConfirmedUpToDateWithDetails(@Param("maxDate") LocalDate maxDate);

    @Query("SELECT UPPER(a.status), COUNT(a) " +
           "FROM Appointment a " +
           "JOIN a.shift s " +
           "JOIN a.student std " +
           "LEFT JOIN std.academicClass ac " +
           "LEFT JOIN ac.faculty f " +
           "WHERE s.shiftDate >= :startDate " +
           "AND s.shiftDate < :endDate " +
           "AND (:facultyId IS NULL OR f.id = :facultyId) " +
           "GROUP BY UPPER(a.status)")
    List<Object[]> countStatusForDashboardReport(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("facultyId") Integer facultyId
    );

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.shift s " +
           "JOIN FETCH a.student std " +
           "WHERE std.id IN :studentIds " +
           "ORDER BY s.shiftDate DESC, s.startTime DESC, a.id DESC")
    List<Appointment> findLatestByStudentIdsForReport(@Param("studentIds") List<Long> studentIds);
}
