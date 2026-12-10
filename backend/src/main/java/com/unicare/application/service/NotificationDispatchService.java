package com.unicare.application.service;

import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.Shift;

/**
 * Engine gửi thông báo In-App (bắt buộc, không qua cài đặt tắt) và kích hoạt hook gửi Email tự động
 * cho các sự kiện lịch hẹn tư vấn tâm lý (UC-16).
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
}
