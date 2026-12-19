import axiosClient from "./axiosClient.js";

function unwrap(response) {
  if (response?.success === false) {
    throw new Error(response.message || "Thao tác không thành công.");
  }
  return response?.data !== undefined ? response.data : response;
}

/**
 * Service API Tiếp nhận & Xác nhận (Verify) Kết quả tư vấn tâm lý dành cho Phòng CTSV (BAN_QUAN_LY).
 * DTO trả về chỉ gồm thông tin hành chính + mức độ ưu tiên + đề xuất hỗ trợ (ẩn triệu chứng & chẩn đoán lâm sàng).
 */
export const adminCounselingResultApi = {
  /**
   * GET /api/admin/counseling-results
   */
  async getCounselingResults({ ctsvVerified, priorityLevel } = {}) {
    const params = {};
    if (ctsvVerified === "true" || ctsvVerified === true) {
      params.ctsvVerified = true;
    } else if (ctsvVerified === "false" || ctsvVerified === false) {
      params.ctsvVerified = false;
    }
    if (priorityLevel && priorityLevel !== "ALL") {
      params.priorityLevel = priorityLevel;
    }

    const response = await axiosClient.get("/admin/counseling-results", { params });
    const data = unwrap(response);
    return Array.isArray(data) ? data : [];
  },

  /**
   * PATCH /api/admin/counseling-results/{id}/verify
   */
  async verifyCounselingResult(id, ctsvNote = "") {
    const response = await axiosClient.patch(
      `/admin/counseling-results/${encodeURIComponent(id)}/verify`,
      { ctsvNote: String(ctsvNote || "").trim() }
    );
    return unwrap(response);
  },
};
