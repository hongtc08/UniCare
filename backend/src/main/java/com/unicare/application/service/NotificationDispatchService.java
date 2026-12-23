package com.unicare.application.service;

import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.Handbook;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.User;

/**
 * Engine gửi thông báo In-App (bắt buộc, không qua cài đặt tắt) và kích hoạt hook gửi Email tự động
 * cho các sự kiện lịch hẹn tư vấn tâm lý (UC-16), kết quả tư vấn và duyệt cẩm nang.
 */
public interface NotificationDispatchService {

    /**
     * Gửi thông báo khi sinh viên đặt lịch hẹn tư vấn tâm lý thành công (UC-05).
     */
    void notifyAppointmentBooked(Appointment appointment);

    /**
     * Gửi thông báo khi lịch hẹn bị hủy theo actor STUDENT / DOCTOR / MANAGER (UC-05, UC-07, UC-13).
     */
    void notifyAppointmentCanceled(Appointment appointment, String actor, String reason);

    /**
     * Gửi thông báo khi lịch hẹn được dời khung giờ theo actor STUDENT / DOCTOR / MANAGER (UC-05, UC-07, UC-13).
     */
    void notifyAppointmentRescheduled(Appointment appointment, Shift oldShift, String actor, String reason);

    /**
     * Gửi thông báo nhắc lịch hẹn tư vấn tâm lý trước 2 giờ cho sinh viên (UC-05, @Scheduled).
     */
    void notifyAppointmentReminder2Hours(Appointment appointment);

    /**
     * Gửi thông báo khi Chuyên gia tâm lý hoàn tất buổi tư vấn:
     * - Cho Sinh viên: thông báo đã có nhận xét & đề xuất sau buổi tư vấn.
     * - Cho Phòng CTSV: thông báo tóm tắt hoàn tất + mức độ ưu tiên + đề xuất hỗ trợ (ẩn thông tin bệnh án nhạy cảm).
     */
    void notifyCounselingCompleted(MedicalCheckup checkup);

    /**
     * Gửi thông báo cho Phòng CTSV / Ban quản lý khi Bác sĩ / Chuyên gia nộp bài viết Cẩm nang mới (hoặc gửi duyệt lại).
     */
    void notifyHandbookSubmitted(Handbook handbook, User authorUser, boolean isResubmission);

    /**
     * Gửi thông báo cho Bác sĩ / Chuyên gia tác giả khi Phòng CTSV duyệt hoặc từ chối bài viết Cẩm nang.
     */
    void notifyHandbookReviewed(Handbook handbook, User authorUser, boolean approved, String rejectReason);
}
