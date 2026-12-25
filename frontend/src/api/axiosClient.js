import axios from "axios";

const axiosClient = axios.create({
  baseURL: (typeof import.meta !== "undefined" && import.meta.env?.VITE_API_BASE_URL) || "http://localhost:8080/api",
  headers: {
    "Content-Type": "application/json",
  },
});

// Request Interceptor: Tự động đính kèm Token nếu có
axiosClient.interceptors.request.use(
  (config) => {
    if (typeof localStorage !== "undefined") {
      const token = localStorage.getItem("token");
      if (token) {
        config.headers.Authorization = `Bearer ${token}`;
      }
    }
    if (typeof FormData !== "undefined" && config.data instanceof FormData && config.headers) {
      config.headers.delete?.("Content-Type");
      delete config.headers["Content-Type"];
    }
    return config;
  },
  (error) => Promise.reject(error),
);

// Response Interceptor: Trả về response.data, xử lý 401, 403 và reject lỗi
axiosClient.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const status = error.response?.status;

    const isLoginRequest = error.config?.url === "/auth/login";

    if (status === 401 && !isLoginRequest && typeof localStorage !== "undefined") {
      // Xóa token và role trong localStorage, ép chuyển hướng về trang /login
      localStorage.removeItem("token");
      localStorage.removeItem("role");
      localStorage.removeItem("user");
      if (typeof window !== "undefined") {
        window.location.href = "/login";
      }
    } else if (status === 403 && !isLoginRequest && typeof window !== "undefined") {
      // Chuyển hướng sang trang /unauthorized khi không có quyền truy cập
      window.location.href = "/unauthorized";
    }

    // Luôn reject để component gọi API vẫn có thể catch được lỗi
    return Promise.reject(error);
  },
);

export default axiosClient;
