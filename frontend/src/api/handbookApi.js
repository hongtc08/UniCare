import axiosClient from "./axiosClient";

function read(response, valid) {
  if (response?.success !== true || !valid(response.data)) {
    throw new Error(response?.message || "Chưa tải được cẩm nang sức khỏe tinh thần.");
  }
  return response.data;
}

export const handbookApi = {
  async list({ keyword, topic }, signal) {
    const params = { ...(keyword ? { keyword } : {}), ...(topic ? { topic } : {}) };
    const response = await axiosClient.get("/handbooks", { params, signal });
    return read(response, Array.isArray).filter((article) => article.status == null || article.status === "PUBLISHED");
  },
  async detail(id, signal) {
    const response = await axiosClient.get(`/handbooks/${encodeURIComponent(id)}`, { signal });
    return read(response, (article) => Boolean(article?.title) && (article.status == null || article.status === "PUBLISHED"));
  },
  async listMine({ keyword, topic, status } = {}, signal) {
    const params = {
      ...(keyword ? { keyword } : {}),
      ...(topic ? { topic } : {}),
      ...(status && status !== "ALL" ? { status } : {}),
    };
    const response = await axiosClient.get("/doctor/handbooks", { params, signal });
    return read(response, Array.isArray);
  },
  async detailMine(id, signal) {
    const response = await axiosClient.get(`/doctor/handbooks/${encodeURIComponent(id)}`, { signal });
    return read(response, (article) => Boolean(article?.title));
  },
  async createMine(payload) {
    const response = await axiosClient.post("/doctor/handbooks", payload);
    return read(response, (article) => Boolean(article?.id));
  },
  async updateMine(id, payload) {
    const response = await axiosClient.put(`/doctor/handbooks/${encodeURIComponent(id)}`, payload);
    return read(response, (article) => Boolean(article?.id));
  },
  async uploadImage(file) {
    const formData = new FormData();
    formData.append("file", file);
    const response = await axiosClient.post("/doctor/handbooks/images", formData);
    return read(response, (data) => Boolean(data?.secureUrl || data?.url));
  },
};
