import axiosClient from "./axiosClient";

export const emergencyIntakeApi = {
  async searchStudents(keyword, signal) {
    const response = await axiosClient.get("/doctor/students/search", {
      params: { keyword },
      signal,
    });
    if (response?.success !== true || !Array.isArray(response.data)) {
      throw new Error(response?.message || "Không đọc được kết quả tra cứu sinh viên.");
    }
    return response.data;
  },

  async create(studentId) {
    const response = await axiosClient.post("/medical-records", {
      studentId,
      isEmergency: true,
      status: "DRAFT",
    });
    const id = Number(response?.data?.id);
    if (response?.success !== true || !Number.isSafeInteger(id) || id <= 0) {
      throw new Error(response?.message || "Chưa nhận được mã phiếu từ máy chủ.");
    }
    return response.data;
  },
};
