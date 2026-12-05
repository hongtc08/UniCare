package com.unicare.application.service;

import com.unicare.application.dto.request.CreateMedicalCheckupRequest;
import com.unicare.application.dto.request.CreateTransferRecordRequest;
import com.unicare.application.dto.request.UpdateMedicalCheckupRequest;
import com.unicare.application.dto.response.MedicalCheckupDetailResponse;
import com.unicare.application.dto.response.TransferReferralPrintResponse;

import java.util.List;

public interface MedicalCheckupService {

    /**
     * Tiếp nhận sinh viên từ lịch hẹn CONFIRMED và lập Phiếu tư vấn tâm lý trên bảng medical_checkups.
     */
    MedicalCheckupDetailResponse createCheckup(CreateMedicalCheckupRequest request, String currentUsername);

    /**
     * Cập nhật nội dung chuyên môn của Phiếu tư vấn tâm lý (biểu hiện tâm lý, tóm tắt buổi tư vấn, đề xuất giải tỏa)
     * và quản lý trạng thái DRAFT / COMPLETED (khóa cứng Read-only vĩnh viễn khi COMPLETED).
     */
    MedicalCheckupDetailResponse updateCheckup(Long checkupId, UpdateMedicalCheckupRequest request, String currentUsername);

    /**
     * Hoàn tất buổi tư vấn: chuyển trạng thái phiếu sang COMPLETED, đổi lịch hẹn sang COMPLETED,
     * ghi nhận completed_at và khóa cứng Read-only vĩnh viễn.
     */
    MedicalCheckupDetailResponse completeCheckup(Long checkupId, String currentUsername);

    /**
     * Xóa phiếu tư vấn tâm lý nháp (DRAFT). Chặn cứng vĩnh viễn nếu phiếu đã COMPLETED.
     */
    void deleteCheckup(Long checkupId, String currentUsername);

    /**
     * Lấy chi tiết Phiếu tư vấn tâm lý theo mã lịch hẹn (appointmentId).
     */
    MedicalCheckupDetailResponse getCheckupByAppointment(Long appointmentId, String currentUsername);

    /**
     * Lấy chi tiết Phiếu tư vấn tâm lý theo ID.
     */
    MedicalCheckupDetailResponse getCheckupDetail(Long checkupId, String currentUsername);

    /**
     * Lấy dòng thời gian (Timeline) toàn bộ lịch sử tư vấn tâm lý đã hoàn tất
     * kèm phiếu đề xuất khám chuyên sâu (nếu có) của chính Sinh viên đang đăng nhập.
     */
    List<MedicalCheckupDetailResponse> getStudentMedicalHistory(String currentUsername, Long requestedStudentId);

    /**
     * Lập Phiếu đề xuất khám chuyên sâu trên bảng transfer_records (POST /api/medical-records/{id}/transfer):
     * Lưu thông tin đề xuất khám chuyên sâu, khóa chỉ đọc và tự động kết thúc buổi tư vấn tại trường.
     */
    MedicalCheckupDetailResponse createTransferRecord(Long checkupId, CreateTransferRecordRequest request, String currentUsername);

    /**
     * Kết xuất dữ liệu chuẩn / bản in để xuất Phiếu đề xuất khám chuyên sâu (GET /api/medical-records/{id}/transfer/print).
     */
    TransferReferralPrintResponse getTransferReferralPaper(Long checkupId, String currentUsername);
}
