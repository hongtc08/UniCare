import axiosClient from "./axiosClient";

function unwrap(response, valid) {
  if (response?.success !== true || !valid(response.data)) {
    throw new Error(response?.message || "Không tải được dữ liệu báo cáo.");
  }
  return response.data;
}

function query({ periodType, year, month, semester, facultyId }) {
  return {
    periodType, year,
    ...(periodType === "SEMESTER" ? { semester } : { month }),
    ...(facultyId ? { facultyId } : {}),
  };
}

export const reportApi = {
  async dashboard(filters, signal) {
    const response = await axiosClient.get("/admin/reports/dashboard", { params: query(filters), signal });
    return unwrap(response, (data) => Boolean(data?.summaryKpis));
  },
  async faculties(signal) {
    return unwrap(await axiosClient.get("/faculties", { signal }), Array.isArray);
  },
  export(filters, format) {
    return axiosClient.get("/admin/reports/export", {
      params: { ...query(filters), format }, responseType: "blob",
    });
  },
};
