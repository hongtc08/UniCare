import axiosClient from "./axiosClient";

function unwrap(response) {
  if (response?.success !== true) throw new Error(response?.message || "Không thể xử lý thông báo.");
  return response.data;
}

export const notificationApi = {
  async list({ unreadOnly = false, type } = {}, signal) {
    const data = unwrap(await axiosClient.get("/notifications", {
      params: { unreadOnly, ...(type ? { type } : {}) }, signal,
    }));
    if (!Array.isArray(data?.items)) throw new Error("Danh sách thông báo không đúng định dạng.");
    return data;
  },
  async markRead(id) {
    return unwrap(await axiosClient.put(`/notifications/${encodeURIComponent(id)}/read`));
  },
  async markAllRead() {
    return unwrap(await axiosClient.put("/notifications/read-all"));
  },
};
