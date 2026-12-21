package com.unicare.domain.repository;

import com.unicare.domain.entity.Shift;
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.ShiftStatus;

import java.time.LocalDate;
import java.util.List;

/**
 * Truy vấn động cho Shift bằng JPQL chỉ ghép điều kiện lọc khi tham số khác null/rỗng.
 */
public interface ShiftRepositoryCustom {

    List<Shift> searchShiftsWithDoctor(
            LocalDate date,
            LocalDate fromDate,
            LocalDate toDate,
            Long doctorId,
            ServiceType serviceType,
            ShiftStatus status,
            String room
    );
}
