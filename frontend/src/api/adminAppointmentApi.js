import axiosClient from "./axiosClient.js";

function unwrap(response) {
  if (response?.success === false) {
    throw new Error(response.message || "Thao tác không thành công.");
  }
  return response?.data !== undefined ? response.data : response;
}

/**
 * Service API Giám sát & Điều phối Lịch hẹn toàn trường dành cho Phòng CTSV / Ban quản lý (UC-13).
 */
export const adminAppointmentApi = {
  /**
   * Lấy toàn bộ lịch hẹn toàn trường theo bộ lọc
   * GET /api/admin/appointments
   */
  async getAdminAppointments(filters = {}) {
    const params = {};
    if (filters.keyword?.trim()) params.keyword = filters.keyword.trim();
    if (filters.doctorId && filters.doctorId !== "ALL") params.doctorId = filters.doctorId;
    if (filters.facultyId && filters.facultyId !== "ALL") params.facultyId = filters.facultyId;
    if (filters.date) params.date = filters.date;
    if (filters.startTime && filters.startTime !== "ALL") params.startTime = filters.startTime;
    if (filters.status && filters.status !== "ALL") params.status = filters.status;

    const response = await axiosClient.get("/admin/appointments", { params });
    const data = unwrap(response);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Hủy lịch hẹn thay Sinh viên / Chuyên gia tâm lý (canceledBy = 'MANAGER')
   * PUT /api/appointments/{id}/cancel
   */
  async cancelAppointment(id, reason) {
    const trimmed = (reason || "").trim();
    if (!trimmed) {
      throw new Error("Vui lòng nhập lý do hủy lịch hẹn.");
    }
    const response = await axiosClient.put(
      `/appointments/${encodeURIComponent(id)}/cancel`,
      { reason: trimmed }
    );
    return unwrap(response);
  },

  /**
   * Dời lịch hẹn thay Sinh viên / Chuyên gia tâm lý
   * PUT /api/appointments/{id}/reschedule
   */
  async rescheduleAppointment(id, newShiftId, reason) {
    if (!newShiftId) {
      throw new Error("Vui lòng chọn khung giờ tư vấn mới.");
    }
    const trimmed = (reason || "").trim();
    if (!trimmed) {
      throw new Error("Vui lòng nhập lý do dời lịch hẹn.");
    }
    const response = await axiosClient.put(
      `/appointments/${encodeURIComponent(id)}/reschedule`,
      { newShiftId: Number(newShiftId), reason: trimmed }
    );
    return unwrap(response);
  },

  /**
   * Lấy danh sách khung giờ tư vấn còn trống theo ngày cho Dropdown dời lịch
   * GET /api/shifts
   */
  async getAvailableShifts({ date, doctorId } = {}) {
    const params = {
      serviceType: "TU_VAN_TAM_LY",
      status: "OPEN",
    };
    if (date) params.date = date;
    if (doctorId && doctorId !== "ALL") params.doctorId = doctorId;

    const response = await axiosClient.get("/shifts", { params });
    const data = unwrap(response);
    const list = Array.isArray(data) ? data : [];
    return list.filter((s) => {
      const max = Number(s.maxSlots ?? s.max_slots ?? s.maxQuantity ?? 1);
      const booked = Number(s.bookedSlots ?? s.booked_slots ?? 0);
      return String(s.status || "OPEN").toUpperCase() === "OPEN" && booked < max;
    });
  },
};
