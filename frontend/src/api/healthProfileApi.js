import axiosClient from "./axiosClient";

export const healthProfileApi = {
  uploadInsuranceImage: (file) => {
    const body = new FormData(); body.append("file", file);
    return axiosClient.post("/health-insurances/card-image", body, { timeout: 60000, headers: { "Content-Type": undefined } });
  },
  extractInsuranceImage: (file) => {
    const body = new FormData(); body.append("file", file);
    return axiosClient.post("/health-insurances/extract-from-image", body, { timeout: 60000, headers: { "Content-Type": undefined } });
  },
  getPersonalInfo: (signal) => axiosClient.get("/health-profile/personal-info", { signal, timeout: 15000 }),
  savePersonalInfo: (data) => axiosClient.put("/health-profile/personal-info", data, { timeout: 15000 }),
  get: (signal) => axiosClient.get("/health-profile", { signal, timeout: 15000 }),
  save: (data) => axiosClient.put("/health-profile", data, { timeout: 15000 }),
  getInsurance: (signal) => axiosClient.get("/health-insurances", { signal, timeout: 15000 }),
  createInsurance: (data) => axiosClient.post("/health-insurances", data, { timeout: 15000 }),
  updateInsurance: (id, data) => axiosClient.put(`/health-insurances/${id}`, data, { timeout: 15000 }),
  saveInsurance: (data, id) =>
    id != null
      ? axiosClient.put(`/health-insurances/${id}`, data, { timeout: 15000 })
      : axiosClient.post("/health-insurances", data, { timeout: 15000 }),
};
