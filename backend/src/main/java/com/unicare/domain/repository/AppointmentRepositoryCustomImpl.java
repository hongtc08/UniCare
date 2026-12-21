package com.unicare.domain.repository;

import com.unicare.domain.entity.Appointment;
import com.unicare.domain.enums.ServiceType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AppointmentRepositoryCustomImpl implements AppointmentRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Appointment> searchByStaffIdWithDetails(
            Long staffId,
            LocalDate date,
            ServiceType serviceType,
            String status
    ) {
        StringBuilder jpql = new StringBuilder(
                "SELECT a FROM Appointment a " +
                "JOIN FETCH a.shift s " +
                "JOIN FETCH s.staff st " +
                "JOIN FETCH st.user u " +
                "JOIN FETCH a.student std " +
                "JOIN FETCH std.user su " +
                "LEFT JOIN FETCH std.academicClass ac " +
                "LEFT JOIN FETCH ac.faculty f " +
                "WHERE st.id = :staffId "
        );
        Map<String, Object> params = new HashMap<>();
        params.put("staffId", staffId);

        if (date != null) {
            jpql.append("AND s.shiftDate = :date ");
            params.put("date", date);
        }
        if (serviceType != null) {
            jpql.append("AND s.shiftType = :serviceType ");
            params.put("serviceType", serviceType);
        }
        if (status != null && !status.isBlank()) {
            jpql.append("AND UPPER(a.status) = UPPER(:status) ");
            params.put("status", status.trim());
        }
        jpql.append("ORDER BY s.shiftDate ASC, s.startTime ASC, a.id ASC");

        TypedQuery<Appointment> query = entityManager.createQuery(jpql.toString(), Appointment.class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }

    @Override
    public List<Appointment> searchForAdminWithDetails(
            String keyword,
            Long doctorId,
            Integer facultyId,
            LocalDate date,
            LocalTime startTime,
            String status
    ) {
        StringBuilder jpql = new StringBuilder(
                "SELECT a FROM Appointment a " +
                "JOIN FETCH a.shift s " +
                "JOIN FETCH s.staff st " +
                "JOIN FETCH st.user u " +
                "JOIN FETCH a.student std " +
                "JOIN FETCH std.user su " +
                "LEFT JOIN FETCH std.academicClass ac " +
                "LEFT JOIN FETCH ac.faculty f " +
                "WHERE 1 = 1 "
        );
        Map<String, Object> params = new HashMap<>();

        if (keyword != null && !keyword.isBlank()) {
            jpql.append("AND (LOWER(a.appointmentCode) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
                        "OR LOWER(std.studentCode) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
                        "OR LOWER(su.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))) ");
            params.put("keyword", keyword.trim());
        }
        if (doctorId != null) {
            jpql.append("AND st.id = :doctorId ");
            params.put("doctorId", doctorId);
        }
        if (facultyId != null) {
            jpql.append("AND f.id = :facultyId ");
            params.put("facultyId", facultyId);
        }
        if (date != null) {
            jpql.append("AND s.shiftDate = :date ");
            params.put("date", date);
        }
        if (startTime != null) {
            jpql.append("AND s.startTime = :startTime ");
            params.put("startTime", startTime);
        }
        if (status != null && !status.isBlank()) {
            jpql.append("AND UPPER(a.status) = UPPER(:status) ");
            params.put("status", status.trim());
        }
        jpql.append("ORDER BY s.shiftDate DESC, s.startTime ASC, a.id DESC");

        TypedQuery<Appointment> query = entityManager.createQuery(jpql.toString(), Appointment.class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }
}
