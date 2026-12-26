import axiosClient from "./axiosClient";

function unwrap(response) {
  if (response?.success === false) throw new Error(response.message || "Thao tác không thành công.");
  return response?.data ?? response;
}

// Accounts follow BE3 AdminUserController; catalog endpoints await BE2.
function endpoint(resource) {
  return resource === "accounts" ? "/admin/users" : `/catalogs/${resource}`;
}

export const adminApi = {
  async list(resource) {
    const result = unwrap(await axiosClient.get(endpoint(resource)));
    if (!Array.isArray(result))
      throw new Error(
        "Dữ liệu danh sách trả về chưa đúng định dạng. Vui lòng liên hệ nhóm backend.",
      );
    return result;
  },
  async save(resource, record) {
    const { id, ...fields } = record;
    // Status uses its own endpoint.
    const payload = resource === "accounts"
      ? {
          ...(!id ? { username: fields.username.trim() } : {}),
          fullName: fields.fullName.trim(),
          role: fields.role,
          ...(typeof fields.email === "string" ? { email: fields.email.trim() } : {}),
          ...(typeof fields.phoneNumber === "string" ? { phoneNumber: fields.phoneNumber.trim() } : {}),
          ...(fields.role === "SINH_VIEN" && fields.classId ? { classId: Number(fields.classId) } : {}),
          ...(fields.role === "NHAN_VIEN_Y_TE" ? {
            ...(fields.title ? { title: fields.title } : {}),
            ...(fields.specialty ? { specialty: fields.specialty } : {}),
          } : {}),
        }
      : fields;
    return unwrap(
      await (id
        ? axiosClient.put(
            `${endpoint(resource)}/${encodeURIComponent(id)}`,
            payload,
          )
        : axiosClient.post(endpoint(resource), payload)),
    );
  },
  async setStatus(account, status) {
    return unwrap(
      await axiosClient.patch(
        `${endpoint("accounts")}/${encodeURIComponent(account.id)}/status`,
        { status },
      ),
    );
  },
  async resetPassword(id) {
    return unwrap(
      await axiosClient.post(
        `${endpoint("accounts")}/${encodeURIComponent(id)}/reset-password`,
      ),
    );
  },
  async remove(resource, id) {
    return unwrap(await axiosClient.delete(
      `${endpoint(resource)}/${encodeURIComponent(id)}`,
    ));
  },
  async downloadImportTemplate() {
    const result = await axiosClient.get("/admin/users/import-template", {
      responseType: "blob",
    });
    if (result instanceof Blob) return result;
    if (result?.data instanceof Blob) return result.data;
    return new Blob([result], {
      type: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    });
  },
  async importStudentsExcel(file) {
    const formData = new FormData();
    formData.append("file", file);
    const response = await axiosClient.post("/admin/users/import-excel", formData, {
      headers: { "Content-Type": "multipart/form-data" },
    });
    return unwrap(response);
  },
  async previewImportStudentsExcel(file) {
    const formData = new FormData();
    formData.append("file", file);
    const response = await axiosClient.post("/admin/users/import-preview", formData, {
      headers: { "Content-Type": "multipart/form-data" },
    });
    return unwrap(response);
  },
  async importStudentsRows(rows) {
    const response = await axiosClient.post("/admin/users/import-rows", rows);
    return unwrap(response);
  },
};

export function errorMessage(error) {
  const data = error?.response?.data;
  if (data) {
    const rawErrors = data.fieldErrors || data.errors;
    if (Array.isArray(rawErrors) && rawErrors.length > 0) {
      const details = rawErrors
        .map((item) =>
          typeof item === "string"
            ? item
            : item?.defaultMessage || item?.message || ""
        )
        .filter(Boolean);
      if (details.length > 0) return details.join(" • ");
    } else if (rawErrors && typeof rawErrors === "object") {
      const details = Object.values(rawErrors)
        .map((val) => (typeof val === "string" ? val : String(val || "")))
        .filter(Boolean);
      if (details.length > 0) return details.join(" • ");
    }
    if (data.message) return data.message;
  }
  if (error?.response?.status === 404)
    return "API chưa khả dụng. Vui lòng liên hệ nhóm backend hoặc thử lại sau.";
  if (!error?.response && error?.code === "ERR_NETWORK")
    return "Không thể kết nối máy chủ. Vui lòng kiểm tra backend và thử lại.";
  return (
    error?.response?.data?.message ||
    error?.message ||
    "Không thể thực hiện. Vui lòng thử lại."
  );
}
