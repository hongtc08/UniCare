import axiosClient from "../api/axiosClient";

/**
 * Service gọi API quản lý ca tư vấn 30 phút (/api/shifts)
 */
export const shiftService = {
  /**
   * Lấy danh sách ca tư vấn theo bộ lọc
   */
  getShifts: (filters = {}) => {
    const params = {};
    if (filters.date) params.date = filters.date;
    if (filters.fromDate) params.fromDate = filters.fromDate;
    if (filters.toDate) params.toDate = filters.toDate;
    const staffId = filters.staffId || filters.doctorId;
    if (staffId && staffId !== "ALL") params.doctorId = staffId;
    const type = filters.shiftType || filters.serviceType;
    if (type && type !== "ALL") params.serviceType = type;
    if (filters.status && filters.status !== "ALL") params.status = filters.status;
    if (filters.room && filters.room !== "ALL") params.room = filters.room;

    return axiosClient.get("/shifts", { params });
  },

  /**
   * Lấy danh sách Chuyên gia tâm lý hoạt động cho Dropdown
   * GET /api/shifts/doctors
   */
  getDoctors: () => {
    return axiosClient.get("/shifts/doctors");
  },

  /**
   * Xem thông tin chi tiết một khung tư vấn
   * @param {number|string} id
   */
  getShiftById: (id) => {
    return axiosClient.get(`/shifts/${id}`);
  },

  /**
   * Mở hàng loạt khung tư vấn 30 phút theo buổi (Contract B: POST /api/shifts/bulk)
   * @param {Object} data
   * @param {number|string} data.doctorId
   * @param {string} data.shiftDate YYYY-MM-DD
   * @param {"MORNING" | "AFTERNOON"} data.session
   * @param {"FULL_SESSION" | "CUSTOM_SLOTS"} data.mode
   * @param {string[]} [data.selectedSlots]
   * @param {string|null} [data.room]
   * @param {number} [data.maxQuantity=1]
   */
  createBulkShifts: (data) => {
    const payload = {
      doctorId: Number(data.doctorId),
      shiftDate: data.shiftDate,
      session: data.session,
      mode: data.mode,
      selectedSlots:
        data.mode === "CUSTOM_SLOTS" && Array.isArray(data.selectedSlots)
          ? data.selectedSlots
          : undefined,
      room: data.room && String(data.room).trim() ? String(data.room).trim() : null,
      maxQuantity: Number(data.maxQuantity ?? data.maxSlots ?? 1) || 1,
    };
    return axiosClient.post("/shifts/bulk", payload);
  },

  /**
   * Mở 1 khung tư vấn mới
   */
  createShift: (data) => {
    const payload = {
      ...data,
      staffId: data.staffId ?? data.doctorId,
      doctorId: data.doctorId ?? data.staffId,
      shiftType: data.shiftType ?? data.serviceType ?? "TU_VAN_TAM_LY",
      serviceType: data.serviceType ?? data.shiftType ?? "TU_VAN_TAM_LY",
      room: data.room && String(data.room).trim() ? String(data.room).trim() : null,
      maxSlots: Number(data.maxSlots ?? data.maxQuantity ?? 1) || 1,
      maxQuantity: Number(data.maxQuantity ?? data.maxSlots ?? 1) || 1,
      status: data.status || "OPEN",
    };
    return axiosClient.post("/shifts", payload);
  },

  /**
   * Cập nhật khung tư vấn
   */
  updateShift: (id, data) => {
    const payload = {
      ...data,
      staffId: data.staffId ?? data.doctorId,
      doctorId: data.doctorId ?? data.staffId,
      shiftType: data.shiftType ?? data.serviceType ?? "TU_VAN_TAM_LY",
      serviceType: data.serviceType ?? data.shiftType ?? "TU_VAN_TAM_LY",
      room: data.room && String(data.room).trim() ? String(data.room).trim() : null,
      maxSlots: Number(data.maxSlots ?? data.maxQuantity ?? 1) || 1,
      maxQuantity: Number(data.maxQuantity ?? data.maxSlots ?? 1) || 1,
    };
    return axiosClient.put(`/shifts/${id}`, payload);
  },

  /**
   * Xóa khung tư vấn
   */
  deleteShift: (id) => {
    return axiosClient.delete(`/shifts/${id}`);
  },
};

export default shiftService;
