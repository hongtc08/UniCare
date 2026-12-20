import axiosClient from "./axiosClient.js";

function unwrap(response) {
  if (response?.success === false) {
    throw new Error(response.message || "Thao tác không thành công.");
  }
  return response?.data !== undefined ? response.data : response;
}

/**
 * Service API quản lý Thông báo cá nhân, Phát thông báo diện rộng & Cẩm nang sức khỏe tinh thần (v2.2).
 */
export const notificationApi = {
  // === CHUÔNG THÔNG BÁO CÁ NHÂN (UC-02.A) ===
  async getNotifications({ unreadOnly = false, type } = {}, signal) {
    const params = { unreadOnly };
    if (type) params.type = type;
    const response = await axiosClient.get("/notifications", { params, signal });
    const data = unwrap(response);
    if (!Array.isArray(data?.items)) throw new Error("Danh sách thông báo không đúng định dạng.");
    return {
      unreadCount: Number(data?.unreadCount ?? 0),
      items: data.items,
    };
  },

  async markAsRead(id) {
    const response = await axiosClient.put(`/notifications/${encodeURIComponent(id)}/read`);
    return unwrap(response);
  },

  async markAllAsRead() {
    const response = await axiosClient.put("/notifications/read-all");
    return unwrap(response);
  },

  // === PHÁT THÔNG BÁO DIỆN RỘNG (UC-12.A - BAN_QUAN_LY) ===
  async getBroadcastNotifications() {
    const response = await axiosClient.get("/admin/broadcast-notifications");
    const data = unwrap(response);
    return Array.isArray(data) ? data : [];
  },

  async createBroadcastNotification(payload) {
    const response = await axiosClient.post("/admin/broadcast-notifications", payload);
    return unwrap(response);
  },

  async updateBroadcastNotification(id, payload) {
    const response = await axiosClient.put(
      `/admin/broadcast-notifications/${encodeURIComponent(id)}`,
      payload
    );
    return unwrap(response);
  },

  async getFaculties() {
    const response = await axiosClient.get("/faculties");
    const data = unwrap(response);
    return Array.isArray(data) ? data : [];
  },

  // === QUẢN LÝ CẨM NANG SỨC KHỎE TINH THẦN (UC-12.B - BAN_QUAN_LY) ===
  async getAdminHandbooks(params = {}) {
    const query = {};
    if (params.keyword?.trim()) query.keyword = params.keyword.trim();
    if (params.topic) query.topic = params.topic;
    if (params.status) query.status = params.status;
    const response = await axiosClient.get("/admin/handbooks", { params: query });
    const data = unwrap(response);
    return Array.isArray(data) ? data : [];
  },

  async createHandbook(payload) {
    const response = await axiosClient.post("/admin/handbooks", payload);
    return unwrap(response);
  },

  async updateHandbook(id, payload) {
    const response = await axiosClient.put(
      `/admin/handbooks/${encodeURIComponent(id)}`,
      payload
    );
    return unwrap(response);
  },

  async updateHandbookStatus(id, status) {
    const response = await axiosClient.patch(
      `/admin/handbooks/${encodeURIComponent(id)}/status`,
      { status }
    );
    return unwrap(response);
  },

  async approveHandbook(id) {
    const response = await axiosClient.patch(
      `/admin/handbooks/${encodeURIComponent(id)}/approve`
    );
    return unwrap(response);
  },

  async rejectHandbook(id, rejectReason) {
    const trimmed = (rejectReason || "").trim();
    if (!trimmed) {
      throw new Error("Vui lòng nhập lý do từ chối bài viết.");
    }
    const response = await axiosClient.patch(
      `/admin/handbooks/${encodeURIComponent(id)}/reject`,
      { rejectReason: trimmed }
    );
    return unwrap(response);
  },

  async deleteHandbook(id) {
    const response = await axiosClient.delete(`/admin/handbooks/${encodeURIComponent(id)}`);
    return unwrap(response);
  },
};
