package com.unicare.domain.repository;

import com.unicare.domain.entity.MedicalCheckup;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MedicalCheckupRepositoryCustomImpl implements MedicalCheckupRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<MedicalCheckup> searchCompletedForCtsvWithDetails(Boolean verified, String priorityLevel) {
        StringBuilder jpql = new StringBuilder(
                "SELECT DISTINCT mc FROM MedicalCheckup mc " +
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
                "WHERE UPPER(mc.status) = 'COMPLETED' "
        );
        Map<String, Object> params = new HashMap<>();

        if (Boolean.TRUE.equals(verified)) {
            jpql.append("AND mc.ctsvVerifiedAt IS NOT NULL ");
        } else if (Boolean.FALSE.equals(verified)) {
            jpql.append("AND mc.ctsvVerifiedAt IS NULL ");
        }
        if (priorityLevel != null && !priorityLevel.isBlank()) {
            jpql.append("AND UPPER(mc.priorityLevel) = UPPER(:priorityLevel) ");
            params.put("priorityLevel", priorityLevel.trim());
        }
        jpql.append("ORDER BY mc.completedAt DESC, mc.createdAt DESC, mc.id DESC");

        TypedQuery<MedicalCheckup> query = entityManager.createQuery(jpql.toString(), MedicalCheckup.class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }
}
