/**
 * REST Controller phục vụ Phòng CTSV / Ban quản lý giám sát toàn bộ lịch hẹn tư vấn toàn trường (/api/admin/appointments - UC-13.A).
 */
package com.unicare.presentation.controller;

import com.unicare.application.dto.response.AppointmentResponse;
import com.unicare.application.service.AppointmentService;
import com.unicare.common.response.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/admin/appointments")
@PreAuthorize("hasRole('BAN_QUAN_LY')")
public class AdminAppointmentController {

    private final AppointmentService appointmentService;

    public AdminAppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<AppointmentResponse>>> getAdminAppointments(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Integer facultyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime fromTime,
            @RequestParam(required = false) String status,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : null;
        String effectiveKeyword = (keyword != null && !keyword.isBlank()) ? keyword : search;
        LocalTime effectiveStartTime = startTime != null ? startTime : fromTime;

        List<AppointmentResponse> appointments = appointmentService.getAdminAppointments(
                currentUsername,
                effectiveKeyword,
                doctorId,
                facultyId,
                date,
                effectiveStartTime,
                status
        );
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách lịch hẹn toàn trường thành công", appointments));
    }
}
