package com.unicare.domain.repository;

import com.unicare.domain.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByStudentCode(String studentCode);

    boolean existsByStudentCodeIgnoreCase(String studentCode);

    boolean existsByStudentCodeIgnoreCaseAndIdNot(String studentCode, Long id);

    boolean existsByAcademicClassId(Integer classId);

    @Query("SELECT s FROM Student s " +
           "LEFT JOIN FETCH s.user u " +
           "LEFT JOIN FETCH s.academicClass c " +
           "LEFT JOIN FETCH c.faculty f " +
           "WHERE s.id = :id")
    Optional<Student> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT s FROM Student s " +
           "LEFT JOIN FETCH s.user u " +
           "LEFT JOIN FETCH s.academicClass c " +
           "LEFT JOIN FETCH c.faculty f " +
           "WHERE LOWER(s.studentCode) = LOWER(:studentCode)")
    Optional<Student> findByStudentCodeWithDetails(@Param("studentCode") String studentCode);

    @Query("SELECT s FROM Student s " +
           "JOIN FETCH s.user u " +
           "LEFT JOIN FETCH s.academicClass c " +
           "LEFT JOIN FETCH c.faculty f " +
           "WHERE (:keyword = '' OR " +
           "LOWER(s.studentCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(c.classCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(c.className) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY s.studentCode ASC")
    List<Student> searchStudentsByKeyword(@Param("keyword") String keyword);

    @Query("SELECT DISTINCT s FROM Student s " +
           "JOIN FETCH s.user u " +
           "LEFT JOIN FETCH s.academicClass c " +
           "LEFT JOIN FETCH c.faculty f " +
           "WHERE (EXISTS (" +
           "  SELECT 1 FROM Appointment a " +
           "  WHERE a.student.id = s.id " +
           "    AND a.shift.staff.id = :staffId " +
           "    AND UPPER(COALESCE(a.status, '')) NOT IN ('CANCELED', 'CANCELLED')" +
           ") OR EXISTS (" +
           "  SELECT 1 FROM MedicalCheckup mc " +
           "  WHERE mc.student.id = s.id " +
           "    AND mc.staff.id = :staffId" +
           ")) " +
           "AND (:keyword = '' OR " +
           "LOWER(s.studentCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(c.classCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(c.className) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY s.studentCode ASC")
    List<Student> searchStudentsForDoctorByStaffId(@Param("staffId") Long staffId, @Param("keyword") String keyword);

    @Query("SELECT f.id, f.facultyName, COUNT(s) " +
           "FROM Student s " +
           "LEFT JOIN s.academicClass c " +
           "LEFT JOIN c.faculty f " +
           "WHERE (:facultyId IS NULL OR f.id = :facultyId) " +
           "GROUP BY f.id, f.facultyName")
    List<Object[]> countStudentsGroupedByFaculty(@Param("facultyId") Integer facultyId);
}
