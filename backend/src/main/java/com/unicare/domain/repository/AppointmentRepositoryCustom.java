package com.unicare.domain.repository;

import com.unicare.domain.entity.Appointment;
import com.unicare.domain.enums.ServiceType;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Truy vấn động cho Appointment bằng JPQL chỉ ghép điều kiện lọc khi tham số khác null/rỗng,
 * tránh lỗi suy luận kiểu tham số NULL của PostgreSQL và tối ưu việc dùng index.
 */
public interface AppointmentRepositoryCustom {

    List<Appointment> searchByStaffIdWithDetails(
            Long staffId,
            LocalDate date,
            ServiceType serviceType,
            String status
    );

    List<Appointment> searchForAdminWithDetails(
            String keyword,
            Long doctorId,
            Integer facultyId,
            LocalDate date,
            LocalTime startTime,
            String status
    );
}
