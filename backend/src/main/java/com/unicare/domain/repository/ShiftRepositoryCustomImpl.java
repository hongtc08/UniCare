package com.unicare.domain.repository;

import com.unicare.domain.entity.Shift;
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.ShiftStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ShiftRepositoryCustomImpl implements ShiftRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Shift> searchShiftsWithDoctor(
            LocalDate date,
            LocalDate fromDate,
            LocalDate toDate,
            Long doctorId,
            ServiceType serviceType,
            ShiftStatus status,
            String room
    ) {
        StringBuilder jpql = new StringBuilder(
                "SELECT s FROM Shift s " +
                "JOIN FETCH s.staff st " +
                "JOIN FETCH st.user u " +
                "WHERE 1 = 1 "
        );
        Map<String, Object> params = new HashMap<>();

        if (date != null) {
            jpql.append("AND s.shiftDate = :date ");
            params.put("date", date);
        }
        if (fromDate != null) {
            jpql.append("AND s.shiftDate >= :fromDate ");
            params.put("fromDate", fromDate);
        }
        if (toDate != null) {
            jpql.append("AND s.shiftDate <= :toDate ");
            params.put("toDate", toDate);
        }
        if (doctorId != null) {
            jpql.append("AND st.id = :doctorId ");
            params.put("doctorId", doctorId);
        }
        if (serviceType != null) {
            jpql.append("AND s.shiftType = :serviceType ");
            params.put("serviceType", serviceType);
        }
        if (status != null) {
            jpql.append("AND s.status = :status ");
            params.put("status", status);
        }
        if (room != null && !room.isBlank()) {
            jpql.append("AND s.room IS NOT NULL AND LOWER(s.room) LIKE LOWER(CONCAT('%', :room, '%')) ");
            params.put("room", room.trim());
        }
        jpql.append("ORDER BY s.shiftDate ASC, s.startTime ASC");

        TypedQuery<Shift> query = entityManager.createQuery(jpql.toString(), Shift.class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }
}
