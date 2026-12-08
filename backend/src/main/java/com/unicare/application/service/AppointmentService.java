package com.unicare.application.service;

import com.unicare.application.dto.request.CancelAppointmentRequest;
import com.unicare.application.dto.request.CreateAppointmentRequest;
import com.unicare.application.dto.request.RescheduleAppointmentRequest;
import com.unicare.application.dto.response.AppointmentResponse;
import com.unicare.domain.enums.ServiceType;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Service xử lý các nghiệp vụ lịch hẹn khám bệnh (dùng chung cho Sinh viên và Bác sĩ).
 */
public interface AppointmentService {

    /**
     * Sinh viên đặt lịch hẹn mới: khóa bi quan dòng Shift (SELECT ... FOR UPDATE),
     * kiểm tra trùng khung giờ trong ngày, tạo lịch CONFIRMED kèm mã hẹn và tăng booked_slots.
     *
     * @param request         Thông tin ca khám và triệu chứng / lý do khám
     * @param currentUsername Tên đăng nhập của sinh viên
     * @return Thông tin lịch hẹn vừa tạo
     */
    AppointmentResponse createAppointment(CreateAppointmentRequest request, String currentUsername);

    /**
     * Hủy lịch hẹn khám và hoàn trả slot cho ca khám cũ.
     *
     * @param appointmentId   ID của lịch hẹn cần hủy
     * @param request         Thông tin lý do hủy
     * @param currentUsername Tên đăng nhập của người thực hiện
     * @return Thông tin lịch hẹn sau khi hủy
     */
    AppointmentResponse cancelAppointment(Long appointmentId, CancelAppointmentRequest request, String currentUsername);

    /**
     * Dời lịch hẹn sang ca khám mới, hoàn trả slot ca cũ và trừ slot ca mới trong cùng một transaction.
     *
     * @param appointmentId   ID của lịch hẹn cần dời
     * @param request         Thông tin ca khám mới và lý do dời lịch
     * @param currentUsername Tên đăng nhập của người thực hiện
     * @return Thông tin lịch hẹn sau khi dời lịch
     */
    AppointmentResponse rescheduleAppointment(Long appointmentId, RescheduleAppointmentRequest request, String currentUsername);

    /**
     * Lấy danh sách lịch hẹn của sinh viên đang đăng nhập.
     *
     * @param currentUsername Tên đăng nhập của sinh viên
     * @param status          Trạng thái lọc (CONFIRMED, COMPLETED, CANCELED, NO_SHOW, hoặc null)
     * @return Danh sách lịch hẹn tương ứng
     */
    List<AppointmentResponse> getStudentAppointments(String currentUsername, String status);

    /**
     * Lấy danh sách lịch hẹn thuộc phạm vi phụ trách của Bác sĩ / Chuyên gia đang đăng nhập.
     *
     * @param currentUsername Tên đăng nhập của bác sĩ
     * @param date            Ngày khám cần lọc (tùy chọn)
     * @param serviceType     Loại dịch vụ cần lọc: KHAM_DA_KHOA hoặc TU_VAN_TAM_LY (tùy chọn)
     * @param status          Trạng thái lịch hẹn cần lọc (CONFIRMED, COMPLETED, CANCELED, NO_SHOW, ALL hoặc null)
     * @return Danh sách lịch hẹn kèm thông tin sinh viên và triệu chứng ban đầu
     */
    List<AppointmentResponse> getDoctorAppointments(
            String currentUsername,
            LocalDate date,
            ServiceType serviceType,
            String status
    );

    /**
     * Lấy chi tiết lịch hẹn theo ID.
     *
     * @param appointmentId   ID của lịch hẹn
     * @param currentUsername Tên đăng nhập của người dùng
     * @return Thông tin chi tiết lịch hẹn
     */
    AppointmentResponse getAppointmentById(Long appointmentId, String currentUsername);

    /**
     * Phòng CTSV / Ban quản lý giám sát toàn bộ lịch hẹn toàn trường với bộ lọc đa tiêu chí (UC-13.A).
     */
    List<AppointmentResponse> getAdminAppointments(
            String currentUsername,
            String keyword,
            Long doctorId,
            Integer facultyId,
            LocalDate date,
            LocalTime startTime,
            String status
    );
}
