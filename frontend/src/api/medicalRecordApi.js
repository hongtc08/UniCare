import axiosClient from "./axiosClient.js";

/**
 * @typedef {"PSYCHOLOGICAL"} CheckupType
 * @typedef {"DRAFT" | "COMPLETED"} CheckupStatus
 *
 * @typedef {Object} TransferRecord
 * @property {number} id
 * @property {string} recordCode
 * @property {number} checkupId
 * @property {string} targetHospital
 * @property {string} transferReason
 * @property {string} currentCondition
 * @property {string} transferredAt
 *
 * @typedef {Object} CreateTransferRecordPayload
 * @property {string} targetHospital
 * @property {string} transferReason
 * @property {string} currentCondition
 * @property {string} [transferredAt]
 *
 * @typedef {Object} TransferReferralPrintResponse
 * @property {string} referringUnitName
 * @property {number} transferId
 * @property {string} recordCode
 * @property {number} checkupId
 * @property {string} checkupCode
 * @property {string} targetHospital
 * @property {string} transferReason
 * @property {string} currentCondition
 * @property {string} transferredAt
 * @property {boolean} readOnly
 * @property {boolean} [insuranceWarning]
 * @property {number | null} studentId
 * @property {string | null} studentCode
 * @property {string | null} studentName
 * @property {string | null} dateOfBirth
 * @property {string | null} gender
 * @property {string | null} studentPhone
 * @property {string | null} studentEmail
 * @property {string | null} classCode
 * @property {string | null} className
 * @property {string | null} facultyName
 * @property {string | null} insuranceCardNumber
 * @property {string | null} insuranceInitialHospital
 * @property {string | null} insuranceEffectiveDate
 * @property {string | null} insuranceExpirationDate
 * @property {number | null} height
 * @property {number | null} weight
 * @property {string | null} bloodType
 * @property {number | null} bmi
 * @property {string | null} allergies
 * @property {string | null} underlyingDiseases
 * @property {CheckupType | null} checkupType
 * @property {string | null} symptoms
 * @property {string | null} diagnosisNotes
 * @property {string | null} treatmentSuggestions
 * @property {string | null} checkupCreatedAt
 * @property {string | null} checkupCompletedAt
 * @property {CheckupStatus | null} checkupStatus
 * @property {number | null} staffId
 * @property {string | null} staffCode
 * @property {string | null} doctorName
 * @property {string | null} doctorTitle
 * @property {string | null} doctorSpecialty
 *
 * @typedef {Object} MedicalCheckupPayload
 * @property {number} appointmentId
 * @property {CheckupType} [checkupType]
 * @property {string | null} [symptoms]
 * @property {string | null} [diagnosisNotes]
 * @property {string | null} [treatmentSuggestions]
 * @property {CheckupStatus} [status]
 */

export const CHECKUP_TYPES = Object.freeze({
  PSYCHOLOGICAL: "PSYCHOLOGICAL",
});

/**
 * Helper unwrap response bọc bởi ApiResponse<T>
 */
function unwrap(response) {
  if (response?.success === false) {
    throw new Error(response.message || "Thao tác không thành công.");
  }
  return response?.data !== undefined ? response.data : response;
}

/**
 * Service API quản lý Phiếu tư vấn tâm lý và Phiếu đề xuất khám chuyên sâu.
 * Kết nối các endpoint chuẩn của Spring Boot MedicalCheckupController:
 * 1. POST   /api/medical-records
 * 2. PUT    /api/medical-records/{id}
 * 3. PUT    /api/medical-records/{id}/complete
 * 4. GET    /api/medical-records/{id}
 * 5. GET    /api/medical-records/by-appointment/{appointmentId}
 * 6. DELETE /api/medical-records/{id}
 * 7. POST   /api/medical-records/{id}/transfer
 * 8. GET    /api/medical-records/{id}/transfer/print
 * 9. GET    /api/doctor/students/{studentId}/medical-overview
 * 10. GET   /api/appointments/{id}
 */
export const medicalRecordApi = {
  /**
   * Tiếp nhận sinh viên từ lịch hẹn CONFIRMED và khởi tạo Phiếu tư vấn tâm lý
   * POST /api/medical-records
   * @param {MedicalCheckupPayload} payload
   */
  async createCheckup(payload) {
    const response = await axiosClient.post("/medical-records", payload);
    return unwrap(response);
  },

  /**
   * Cập nhật thông tin chuyên môn của Phiếu tư vấn tâm lý
   * PUT /api/medical-records/{id}
   * @param {number|string} id
   * @param {MedicalCheckupPayload} payload
   */
  async updateCheckup(id, payload) {
    const response = await axiosClient.put(`/medical-records/${encodeURIComponent(id)}`, payload);
    return unwrap(response);
  },

  /**
   * Hoàn tất buổi tư vấn: chuyển trạng thái sang COMPLETED và khóa Read-only
   * PUT /api/medical-records/{id}/complete
   * @param {number|string} id
   */
  async completeCheckup(id) {
    const response = await axiosClient.put(`/medical-records/${encodeURIComponent(id)}/complete`);
    return unwrap(response);
  },

  /**
   * Lấy chi tiết Phiếu tư vấn tâm lý theo ID
   * GET /api/medical-records/{id}
   * @param {number|string} id
   */
  async getCheckupDetail(id) {
    const response = await axiosClient.get(`/medical-records/${encodeURIComponent(id)}`);
    return unwrap(response);
  },

  /**
   * Lấy Phiếu tư vấn tâm lý theo mã lịch hẹn (appointmentId)
   * GET /api/medical-records/by-appointment/{appointmentId}
   * @param {number|string} appointmentId
   */
  async getCheckupByAppointment(appointmentId) {
    const response = await axiosClient.get(
      `/medical-records/by-appointment/${encodeURIComponent(appointmentId)}`
    );
    return unwrap(response);
  },

  /**
   * Xóa phiếu tư vấn đang ở trạng thái DRAFT
   * DELETE /api/medical-records/{id}
   * @param {number|string} id
   */
  async deleteCheckup(id) {
    const response = await axiosClient.delete(`/medical-records/${encodeURIComponent(id)}`);
    return unwrap(response);
  },

  /**
   * Lập Phiếu đề xuất khám chuyên sâu Tâm lý / Tâm thần, khóa chỉ đọc và hoàn tất buổi tư vấn
   * POST /api/medical-records/{id}/transfer
   * @param {number|string} id
   * @param {CreateTransferRecordPayload} payload
   */
  async createTransferRecord(id, payload) {
    const response = await axiosClient.post(
      `/medical-records/${encodeURIComponent(id)}/transfer`,
      payload
    );
    return unwrap(response);
  },

  /**
   * Kết xuất dữ liệu chuẩn để xem / in Phiếu đề xuất khám chuyên sâu
   * GET /api/medical-records/{id}/transfer/print
   * @param {number|string} id
   * @returns {Promise<TransferReferralPrintResponse>}
   */
  async getTransferReferralPrint(id) {
    const response = await axiosClient.get(
      `/medical-records/${encodeURIComponent(id)}/transfer/print`
    );
    return unwrap(response);
  },

  /**
   * Tra cứu hồ sơ tổng hợp của Sinh viên
   * GET /api/doctor/students/{studentId}/medical-overview
   * @param {number|string} studentId
   */
  async getStudentMedicalOverview(studentId) {
    const response = await axiosClient.get(
      `/doctor/students/${encodeURIComponent(studentId)}/medical-overview`
    );
    return unwrap(response);
  },

  /**
   * Tra cứu thông tin chi tiết Lịch hẹn theo ID
   * GET /api/appointments/{id}
   * @param {number|string} id
   */
  async getAppointmentById(id) {
    const response = await axiosClient.get(`/appointments/${encodeURIComponent(id)}`);
    return unwrap(response);
  },
};
