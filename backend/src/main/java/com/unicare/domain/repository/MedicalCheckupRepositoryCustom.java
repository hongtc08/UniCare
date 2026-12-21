package com.unicare.domain.repository;

import com.unicare.domain.entity.MedicalCheckup;

import java.util.List;

/**
 * Truy vấn động cho danh sách phiếu tư vấn hoàn tất (CTSV) chỉ ghép điều kiện lọc khi tham số khác null/rỗng.
 */
public interface MedicalCheckupRepositoryCustom {

    List<MedicalCheckup> searchCompletedForCtsvWithDetails(Boolean verified, String priorityLevel);
}
