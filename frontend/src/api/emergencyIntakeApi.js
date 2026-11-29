import axiosClient from "./axiosClient";

export const emergencySteps = {
  TIEP_NHAN: "Tiếp nhận",
  SO_CUU: "Đang sơ cứu",
  CHUYEN_VIEN: "Đang chuyển viện",
  KET_THUC: "Đã kết thúc",
};

const endpoint = "/medical-records/emergencies";

function read(response, isValid, fallback) {
  if (response?.success !== true || !isValid(response.data)) {
    throw new Error(response?.message || fallback);
  }
  return response.data;
}

const hasId = (data) => Number.isSafeInteger(Number(data?.id)) && Number(data.id) > 0;

export const emergencyIntakeApi = {
  async searchStudents(keyword, signal) {
    return read(await axiosClient.get("/doctor/students/search", { params: { keyword }, signal }),
      Array.isArray, "Không đọc được kết quả tra cứu sinh viên.");
  },
  async create({ studentId, emergencyLevel, emergencyType, reporterContact }) {
    return read(await axiosClient.post(endpoint, {
      studentId,
      isEmergency: true,
      status: "DRAFT",
      emergencyLevel: emergencyLevel.trim() || null,
      emergencyType: emergencyType.trim() || null,
      reporterContact: reporterContact.trim() || null,
    }), hasId, "Chưa nhận được mã phiếu từ máy chủ.");
  },
  async list(filters, page, signal) {
    const params = Object.fromEntries(Object.entries(filters).filter(([, value]) => value));
    return read(await axiosClient.get(endpoint, { params: { ...params, page, size: 10 }, signal }),
      (data) => Array.isArray(data?.items) && Number.isInteger(data.page) && Number.isInteger(data.totalPages),
      "Không tải được danh sách ca cấp cứu.");
  },
  async stats(signal) {
    return read(await axiosClient.get(`${endpoint}/stats`, { signal }),
      (data) => Number.isInteger(data?.inProgressCount), "Không tải được thống kê ca cấp cứu.");
  },
  async updateProgress(id, currentStep) {
    return read(await axiosClient.put(`/medical-records/${encodeURIComponent(id)}/progress`, { currentStep }),
      hasId, "Máy chủ chưa xác nhận bước xử lý.");
  },
};
