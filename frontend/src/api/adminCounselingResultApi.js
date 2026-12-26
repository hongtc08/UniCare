import axiosClient from "./axiosClient.js";

function unwrap(response) {
  if (response?.success === false) {
    throw new Error(response.message || "Thao tác không thành công.");
  }
  return response?.data !== undefined ? response.data : response;
}

/**
 * Service API Tiếp nhận & Xác nhận (Verify) Kết quả tư vấn tâm lý dành cho Phòng CTSV (BAN_QUAN_LY).
 * DTO trả về gồm thông tin hành chính, ghi nhận tư vấn của chuyên gia, phiếu đề xuất khám chuyên sâu (nếu có) và trạng thái CTSV tiếp nhận.
 */
export const adminCounselingResultApi = {
  /**
   * GET /api/admin/counseling-results?verified=false&priorityLevel=HIGH
   */
  async getCounselingResults({ ctsvVerified, verified, priorityLevel } = {}) {
    const params = {};
    const flag = verified !== undefined ? verified : ctsvVerified;
    if (flag === "true" || flag === true) {
      params.verified = true;
    } else if (flag === "false" || flag === false) {
      params.verified = false;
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
