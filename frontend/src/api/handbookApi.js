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
};
