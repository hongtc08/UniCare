/**
 * DTO nhận yêu cầu mở ca tư vấn 30 phút hàng loạt theo buổi hoặc theo danh sách khung giờ chọn lẻ (POST /api/shifts/bulk - Contract B).
 */
package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class BulkShiftRequest {

    @JsonAlias({"nhanVienYTeId", "bacSiId", "doctor_id", "staff_id", "staffId"})
    private Long doctorId;

    @NotNull(message = "Ngày tư vấn không được để trống")
    @JsonAlias({"ngayKham", "date", "shift_date"})
    private LocalDate shiftDate;

    @NotBlank(message = "Buổi tư vấn (session) không được để trống")
    private String session;

    private String mode;

    @JsonAlias({"selected_slots", "slots"})
    private List<String> selectedSlots;

    @Size(max = 100, message = "Phòng tư vấn không được vượt quá 100 ký tự")
    @JsonAlias({"phongKham"})
    private String room;

    @Min(value = 1, message = "Số lượng tối đa phải từ 1 sinh viên trở lên")
    @Max(value = 500, message = "Số lượng tối đa không được vượt quá 500")
    @JsonAlias({"soLuongToiDa", "max_quantity", "maxSlots", "max_slots", "maxCapacity"})
    private Integer maxQuantity;

    public BulkShiftRequest() {
    }

    public BulkShiftRequest(
            Long doctorId,
            LocalDate shiftDate,
            String session,
            String mode,
            List<String> selectedSlots,
            String room,
            Integer maxQuantity
    ) {
        this.doctorId = doctorId;
        this.shiftDate = shiftDate;
        this.session = session;
        this.mode = mode;
        this.selectedSlots = selectedSlots;
        this.room = room;
        this.maxQuantity = maxQuantity;
    }

    public Long getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Long doctorId) {
        this.doctorId = doctorId;
    }

    public LocalDate getShiftDate() {
        return shiftDate;
    }

    public void setShiftDate(LocalDate shiftDate) {
        this.shiftDate = shiftDate;
    }

    public String getSession() {
        return session;
    }

    public void setSession(String session) {
        this.session = session;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public List<String> getSelectedSlots() {
        return selectedSlots;
    }

    public void setSelectedSlots(List<String> selectedSlots) {
        this.selectedSlots = selectedSlots;
    }

    public String getRoom() {
        return room;
    }

    public void setRoom(String room) {
        this.room = room;
    }

    public Integer getMaxQuantity() {
        return maxQuantity;
    }

    public void setMaxQuantity(Integer maxQuantity) {
        this.maxQuantity = maxQuantity;
    }
}
