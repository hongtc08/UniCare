package com.unicare.domain.repository;

import com.unicare.domain.entity.MedicalCheckup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MedicalCheckupRepository extends JpaRepository<MedicalCheckup, Long> {

    @Query("SELECT DISTINCT mc FROM MedicalCheckup mc " +
           "LEFT JOIN FETCH mc.student s " +
           "LEFT JOIN FETCH s.user su " +
           "LEFT JOIN FETCH s.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "LEFT JOIN FETCH mc.staff st " +
           "LEFT JOIN FETCH st.user tu " +
           "LEFT JOIN FETCH mc.appointment a " +
           "LEFT JOIN FETCH a.shift sh " +
           "LEFT JOIN FETCH mc.transferRecord tr " +
           "WHERE mc.id = :id")
    Optional<MedicalCheckup> findByIdWithDetails(@Param("id") Long id);

    Optional<MedicalCheckup> findByCheckupCode(String checkupCode);

    boolean existsByCheckupCode(String checkupCode);

    boolean existsByAppointmentId(Long appointmentId);

    @Query("SELECT DISTINCT mc FROM MedicalCheckup mc " +
           "LEFT JOIN FETCH mc.student s " +
           "LEFT JOIN FETCH s.user su " +
           "LEFT JOIN FETCH s.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "LEFT JOIN FETCH mc.staff st " +
           "LEFT JOIN FETCH st.user tu " +
           "LEFT JOIN FETCH mc.appointment a " +
           "LEFT JOIN FETCH a.shift sh " +
           "LEFT JOIN FETCH mc.transferRecord tr " +
           "WHERE mc.appointment.id = :appointmentId")
    Optional<MedicalCheckup> findByAppointmentIdWithDetails(@Param("appointmentId") Long appointmentId);

    @Query("SELECT DISTINCT mc FROM MedicalCheckup mc " +
           "LEFT JOIN FETCH mc.student s " +
           "LEFT JOIN FETCH s.user su " +
           "LEFT JOIN FETCH s.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "LEFT JOIN FETCH mc.staff st " +
           "LEFT JOIN FETCH st.user tu " +
           "LEFT JOIN FETCH mc.appointment a " +
           "LEFT JOIN FETCH a.shift sh " +
           "LEFT JOIN FETCH mc.transferRecord tr " +
           "WHERE mc.student.id = :studentId " +
           "AND UPPER(mc.status) = 'COMPLETED' " +
           "ORDER BY mc.completedAt DESC, mc.createdAt DESC, mc.id DESC")
    List<MedicalCheckup> findCompletedTimelineByStudentIdWithDetails(@Param("studentId") Long studentId);

    List<MedicalCheckup> findByStudentId(Long studentId);

    List<MedicalCheckup> findByStaffId(Long staffId);

    @Query("SELECT mc FROM MedicalCheckup mc " +
           "LEFT JOIN FETCH mc.staff st " +
           "LEFT JOIN FETCH st.user tu " +
           "LEFT JOIN FETCH mc.appointment a " +
           "LEFT JOIN FETCH mc.transferRecord tr " +
           "WHERE mc.student.id = :studentId " +
           "ORDER BY mc.createdAt DESC")
    List<MedicalCheckup> findByStudentIdWithDetailsOrderByCreatedAtDesc(@Param("studentId") Long studentId);

    @Query("SELECT DISTINCT mc FROM MedicalCheckup mc " +
           "LEFT JOIN FETCH mc.student s " +
           "LEFT JOIN FETCH s.user su " +
           "LEFT JOIN FETCH s.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "LEFT JOIN FETCH mc.staff st " +
           "LEFT JOIN FETCH st.user tu " +
           "LEFT JOIN FETCH mc.appointment a " +
           "LEFT JOIN FETCH a.shift sh " +
           "LEFT JOIN FETCH mc.ctsvVerifiedBy vb " +
           "LEFT JOIN FETCH mc.transferRecord tr " +
           "WHERE UPPER(mc.status) = 'COMPLETED' " +
           "ORDER BY mc.completedAt DESC, mc.createdAt DESC, mc.id DESC")
    List<MedicalCheckup> findAllCompletedForCtsvWithDetails();

    @Query("SELECT DISTINCT mc FROM MedicalCheckup mc " +
           "LEFT JOIN FETCH mc.student s " +
           "LEFT JOIN FETCH s.user su " +
           "LEFT JOIN FETCH s.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "LEFT JOIN FETCH mc.staff st " +
           "LEFT JOIN FETCH st.user tu " +
           "LEFT JOIN FETCH mc.appointment a " +
           "LEFT JOIN FETCH a.shift sh " +
           "LEFT JOIN FETCH mc.ctsvVerifiedBy vb " +
           "LEFT JOIN FETCH mc.transferRecord tr " +
           "WHERE UPPER(mc.status) = 'COMPLETED' " +
           "AND (CAST(:verified AS boolean) IS NULL " +
           "     OR (:verified = true AND mc.ctsvVerifiedAt IS NOT NULL) " +
           "     OR (:verified = false AND mc.ctsvVerifiedAt IS NULL)) " +
           "AND (:priorityLevel = '' OR UPPER(mc.priorityLevel) = UPPER(:priorityLevel)) " +
           "ORDER BY mc.completedAt DESC, mc.createdAt DESC, mc.id DESC")
    List<MedicalCheckup> searchCompletedForCtsvWithDetails(
            @Param("verified") Boolean verified,
            @Param("priorityLevel") String priorityLevel
    );

    @Query("SELECT DISTINCT mc FROM MedicalCheckup mc " +
           "LEFT JOIN FETCH mc.student s " +
           "LEFT JOIN FETCH s.user su " +
           "LEFT JOIN FETCH s.academicClass ac " +
           "LEFT JOIN FETCH ac.faculty f " +
           "LEFT JOIN FETCH mc.staff st " +
           "LEFT JOIN FETCH st.user tu " +
           "LEFT JOIN FETCH mc.appointment a " +
           "LEFT JOIN FETCH a.shift sh " +
           "LEFT JOIN FETCH mc.ctsvVerifiedBy vb " +
           "LEFT JOIN FETCH mc.transferRecord tr " +
           "WHERE mc.id = :id")
    Optional<MedicalCheckup> findByIdForCtsvWithDetails(@Param("id") Long id);
}
