import { useCallback, useEffect, useMemo, useState } from "react";
import { createPortal } from "react-dom";
import {
  AlertTriangle,
  GraduationCap,
  Loader2,
  Pencil,
  Plus,
  Search,
  Trash2,
  X,
} from "lucide-react";
import axiosClient from "../../api/axiosClient";
import { errorMessage } from "../../api/adminApi";
import { normalizeSearch } from "../../utils/search";

const EMPTY_FORM = {
  id: null,
  classCode: "",
  className: "",
  academicYear: "",
  facultyId: "",
};

function unwrap(response) {
  if (response?.success === false) {
    throw new Error(response.message || "Thao tác không thành công.");
  }
  return response?.data ?? response;
}

/**
 * Modal Quản lý lớp học (CRUD gọi /api/classes & /api/faculties) nhúng trong trang /admin/accounts (Vấn đề 2).
 */
export default function ClassManagementModal(props) {
  if (!props.isOpen) return null;
  return <ClassManagementModalContent {...props} />;
}

function ClassManagementModalContent({ onClose, onChanged }) {
  const [classes, setClasses] = useState([]);
  const [faculties, setFaculties] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState("");
  const [feedback, setFeedback] = useState("");

  const [form, setForm] = useState(EMPTY_FORM);
  const [search, setSearch] = useState("");
  const [facultyFilter, setFacultyFilter] = useState("");
  const [deleteTarget, setDeleteTarget] = useState(null);

  const defaultFacultyId = faculties[0]?.id ? String(faculties[0].id) : "";

  const resetForm = useCallback(
    (fallbackFacultyId) => {
      setForm({
        ...EMPTY_FORM,
        facultyId: fallbackFacultyId ?? defaultFacultyId,
      });
    },
    [defaultFacultyId]
  );

  const loadData = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const [clsRes, facRes] = await Promise.all([
        axiosClient.get("/classes"),
        axiosClient.get("/faculties"),
      ]);
      const clsList = unwrap(clsRes);
      const facList = unwrap(facRes);
      const safeFaculties = Array.isArray(facList) ? facList : [];
      setClasses(Array.isArray(clsList) ? clsList : []);
      setFaculties(safeFaculties);
      if (safeFaculties[0]?.id) {
        const firstId = String(safeFaculties[0].id);
        setForm((prev) => (prev.facultyId ? prev : { ...prev, facultyId: firstId }));
      }
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    Promise.all([axiosClient.get("/classes"), axiosClient.get("/faculties")])
      .then(([clsRes, facRes]) => {
        if (!active) return;
        const clsList = unwrap(clsRes);
        const facList = unwrap(facRes);
        const safeFaculties = Array.isArray(facList) ? facList : [];
        setClasses(Array.isArray(clsList) ? clsList : []);
        setFaculties(safeFaculties);
        if (safeFaculties[0]?.id) {
          const firstId = String(safeFaculties[0].id);
          setForm((prev) => (prev.facultyId ? prev : { ...prev, facultyId: firstId }));
        }
      })
      .catch((err) => {
        if (!active) return;
        setError(errorMessage(err));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const facultyMap = useMemo(() => {
    const map = new Map();
    faculties.forEach((f) => {
      map.set(String(f.id), f.facultyName || f.name || f.facultyCode || `Khoa #${f.id}`);
    });
    return map;
  }, [faculties]);

  const filteredClasses = useMemo(() => {
    const q = normalizeSearch(search);
    return classes.filter((item) => {
      const matchFaculty =
        !facultyFilter || String(item.facultyId) === String(facultyFilter);
      const matchSearch =
        !q ||
        normalizeSearch(
          `${item.classCode || ""} ${item.className || ""} ${item.academicYear || ""} ${item.facultyName || ""}`
        ).includes(q);
      return matchFaculty && matchSearch;
    });
  }, [classes, search, facultyFilter]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (saving) return;
    setError("");
    setFeedback("");

    const resolvedFacultyId = form.facultyId || defaultFacultyId;
    const payload = {
      classCode: form.classCode.trim(),
      className: form.className.trim(),
      academicYear: form.academicYear.trim(),
      facultyId: resolvedFacultyId ? Number(resolvedFacultyId) : null,
    };

    if (!payload.classCode || !payload.className || !payload.academicYear || !payload.facultyId) {
      setError("Vui lòng điền đầy đủ Mã lớp, Tên lớp, Niên khóa và Khoa đào tạo.");
      return;
    }

    try {
      setSaving(true);
      if (form.id) {
        unwrap(
          await axiosClient.put(`/classes/${encodeURIComponent(form.id)}`, payload)
        );
        setFeedback(`Đã cập nhật lớp ${payload.classCode}.`);
      } else {
        unwrap(await axiosClient.post("/classes", payload));
        setFeedback(`Đã thêm lớp học ${payload.classCode}.`);
      }
      resetForm();
      await loadData();
      onChanged?.();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget || deleting) return;
    setError("");
    setFeedback("");
    try {
      setDeleting(true);
      unwrap(await axiosClient.delete(`/classes/${encodeURIComponent(deleteTarget.id)}`));
      setFeedback(`Đã xóa lớp ${deleteTarget.classCode || deleteTarget.className}.`);
      setDeleteTarget(null);
      if (form.id === deleteTarget.id) resetForm();
      await loadData();
      onChanged?.();
    } catch (err) {
      setError(errorMessage(err));
      setDeleteTarget(null);
    } finally {
      setDeleting(false);
    }
  };

  return createPortal(
    <div
      className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="class-mgmt-title"
      onClick={(e) => {
        if (e.target === e.currentTarget && !saving && !deleting) {
          onClose?.();
        }
      }}
    >
      <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-3xl w-full max-h-[90vh] flex flex-col overflow-hidden">
        {/* Header Modal */}
        <div className="px-6 py-4 bg-gradient-to-r from-sky-50 via-blue-50/90 to-indigo-50/80 border-b border-blue-200/80 flex items-center justify-between gap-3 shrink-0">
          <div className="flex items-center gap-3">
            <div className="w-9 h-9 rounded-xl bg-white border border-blue-200/80 text-blue-600 shadow-xs flex items-center justify-center shrink-0">
              <GraduationCap className="w-5 h-5" />
            </div>
            <div>
              <h2 id="class-mgmt-title" className="text-base font-bold text-slate-900 m-0">
                Quản lý lớp học
              </h2>
              <p className="text-xs text-blue-700 mt-0.5 mb-0">
                Thêm, chỉnh sửa và quản lý danh mục lớp học theo Khoa đào tạo.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={saving || deleting}
            className="w-9 h-9 text-slate-500 hover:text-slate-800 hover:bg-blue-100/70 rounded-lg flex items-center justify-center transition-colors shrink-0"
            aria-label="Đóng"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-6 overflow-y-auto flex-1 space-y-5">
          {error && (
            <div
              role="alert"
              className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-700"
            >
              {error}
            </div>
          )}
          {feedback && (
            <div
              role="status"
              className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs font-medium text-emerald-700"
            >
              {feedback}
            </div>
          )}

          {/* Form thêm / sửa lớp học */}
          <form
            onSubmit={handleSubmit}
            className="p-4 rounded-2xl bg-slate-50/80 border border-slate-200/80 space-y-3"
          >
            <div className="flex items-center justify-between gap-2">
              <h3 className="text-xs font-bold uppercase tracking-wider text-slate-700 m-0">
                {form.id ? `Chỉnh sửa lớp ${form.classCode}` : "Thêm lớp học mới"}
              </h3>
              {form.id && (
                <button
                  type="button"
                  onClick={() => resetForm()}
                  className="text-xs font-semibold text-slate-500 hover:text-slate-800"
                >
                  Hủy sửa
                </button>
              )}
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-12 gap-3">
              <div className="sm:col-span-3">
                <label className="block text-xs font-semibold text-slate-600 mb-1">
                  Mã lớp <span className="text-rose-500">*</span>
                </label>
                <input
                  type="text"
                  maxLength={10}
                  value={form.classCode}
                  onChange={(e) => setForm((p) => ({ ...p, classCode: e.target.value }))}
                  placeholder="VD: KTPM2025.2"
                  className="w-full h-10 px-3 text-sm bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                />
              </div>
              <div className="sm:col-span-3">
                <label className="block text-xs font-semibold text-slate-600 mb-1">
                  Tên lớp <span className="text-rose-500">*</span>
                </label>
                <input
                  type="text"
                  maxLength={50}
                  value={form.className}
                  onChange={(e) => setForm((p) => ({ ...p, className: e.target.value }))}
                  placeholder="VD: KTPM2025.2"
                  className="w-full h-10 px-3 text-sm bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                />
              </div>
              <div className="sm:col-span-2">
                <label className="block text-xs font-semibold text-slate-600 mb-1">
                  Niên khóa <span className="text-rose-500">*</span>
                </label>
                <input
                  type="text"
                  maxLength={10}
                  value={form.academicYear}
                  onChange={(e) => setForm((p) => ({ ...p, academicYear: e.target.value }))}
                  placeholder="VD: 2025"
                  className="w-full h-10 px-3 text-sm bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                />
              </div>
              <div className="sm:col-span-4">
                <label className="block text-xs font-semibold text-slate-600 mb-1">
                  Khoa đào tạo <span className="text-rose-500">*</span>
                </label>
                <select
                  value={form.facultyId || defaultFacultyId}
                  onChange={(e) => setForm((p) => ({ ...p, facultyId: e.target.value }))}
                  className="w-full h-10 px-3 text-sm bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                >
                  {faculties.map((f) => (
                    <option key={f.id} value={f.id}>
                      {f.facultyName || f.name || f.facultyCode}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="flex justify-end pt-1">
              <button
                type="submit"
                disabled={saving}
                className="h-9 px-4 rounded-xl bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] text-white text-xs font-semibold shadow-cta inline-flex items-center gap-1.5 disabled:opacity-50"
              >
                {saving ? (
                  <>
                    <Loader2 className="w-3.5 h-3.5 animate-spin" />
                    <span>Đang lưu…</span>
                  </>
                ) : (
                  <>
                    <Plus className="w-3.5 h-3.5" />
                    <span>{form.id ? "Cập nhật lớp" : "Thêm lớp học"}</span>
                  </>
                )}
              </button>
            </div>
          </form>

          {/* Bộ lọc bảng lớp học */}
          <div className="flex flex-wrap items-center gap-2.5">
            <div className="relative flex-1 min-w-[200px]">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Tìm mã lớp, tên lớp, niên khóa..."
                className="w-full h-10 pl-9 pr-3 text-sm border border-slate-200 rounded-xl bg-slate-50 focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
              />
            </div>
            <select
              aria-label="Lọc theo khoa"
              value={facultyFilter}
              onChange={(e) => setFacultyFilter(e.target.value)}
              className="h-10 px-3 text-sm bg-white border border-slate-200 rounded-xl text-slate-700 focus:outline-none focus:border-blue-600"
            >
              <option value="">Tất cả khoa</option>
              {faculties.map((f) => (
                <option key={f.id} value={f.id}>
                  {f.facultyName || f.name || f.facultyCode}
                </option>
              ))}
            </select>
          </div>

          {/* Bảng danh sách lớp học */}
          <div className="rounded-xl border border-slate-200/90 overflow-hidden">
            {loading ? (
              <div className="p-6 space-y-2.5 animate-pulse">
                {[1, 2, 3].map((i) => (
                  <div key={i} className="h-10 rounded-lg bg-slate-100" />
                ))}
              </div>
            ) : filteredClasses.length === 0 ? (
              <div className="p-10 text-center text-sm text-slate-500">
                Chưa có lớp học nào phù hợp.
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse text-sm">
                  <thead>
                    <tr className="bg-[#F1F5F9] border-b border-slate-200 text-xs font-bold uppercase tracking-wider text-slate-500">
                      <th className="px-4 py-3 whitespace-nowrap">Mã lớp</th>
                      <th className="px-4 py-3">Tên lớp</th>
                      <th className="px-4 py-3 whitespace-nowrap">Niên khóa</th>
                      <th className="px-4 py-3">Khoa đào tạo</th>
                      <th className="px-4 py-3 text-right whitespace-nowrap">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {filteredClasses.map((item) => (
                      <tr key={item.id} className="hover:bg-slate-50/70 transition-colors">
                        <td className="px-4 py-3 font-mono text-xs font-bold text-blue-700 whitespace-nowrap tabular-nums">
                          {item.classCode}
                        </td>
                        <td className="px-4 py-3 font-medium text-slate-900">
                          {item.className}
                        </td>
                        <td className="px-4 py-3 text-xs text-slate-600 whitespace-nowrap tabular-nums">
                          {item.academicYear || "—"}
                        </td>
                        <td className="px-4 py-3 text-sm text-slate-700">
                          {item.facultyName || facultyMap.get(String(item.facultyId)) || "—"}
                        </td>
                        <td className="px-4 py-3 text-right whitespace-nowrap">
                          <div className="inline-flex items-center gap-1.5">
                            <button
                              type="button"
                              onClick={() =>
                                setForm({
                                  id: item.id,
                                  classCode: item.classCode || "",
                                  className: item.className || "",
                                  academicYear: item.academicYear || "",
                                  facultyId: item.facultyId ? String(item.facultyId) : "",
                                })
                              }
                              className="w-8 h-8 rounded-lg inline-flex items-center justify-center border bg-blue-50/70 border-blue-200/70 text-blue-600 hover:bg-blue-100 transition-colors"
                              title="Sửa lớp học"
                            >
                              <Pencil className="w-3.5 h-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => setDeleteTarget(item)}
                              className="w-8 h-8 rounded-lg inline-flex items-center justify-center border bg-rose-50/70 border-rose-200/70 text-rose-600 hover:bg-rose-100 transition-colors"
                              title="Xóa lớp học"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>

        {/* Footer */}
        <div className="px-6 py-3.5 bg-slate-50/80 border-t border-slate-200/80 flex justify-end shrink-0">
          <button
            type="button"
            onClick={onClose}
            className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
          >
            Đóng
          </button>
        </div>
      </div>

      {/* Confirm Delete Overlay */}
      {deleteTarget && (
        <div
          className="fixed inset-0 !m-0 z-[10000] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
          role="dialog"
          aria-modal="true"
          onClick={(e) => {
            if (e.target === e.currentTarget && !deleting) setDeleteTarget(null);
          }}
        >
          <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-md w-full overflow-hidden">
            <div className="p-6 flex items-start gap-3.5">
              <div className="w-10 h-10 rounded-xl bg-rose-50 text-rose-600 border border-rose-100 flex items-center justify-center shrink-0">
                <AlertTriangle className="w-5 h-5" />
              </div>
              <div className="space-y-1">
                <h3 className="text-base font-bold text-slate-900">Xác nhận xóa lớp học</h3>
                <p className="text-sm text-slate-600 leading-relaxed">
                  Bạn có chắc muốn xóa lớp{" "}
                  <strong className="text-slate-900">{deleteTarget.classCode}</strong> (
                  {deleteTarget.className})?
                </p>
              </div>
            </div>
            <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex justify-end gap-2.5">
              <button
                type="button"
                onClick={() => setDeleteTarget(null)}
                disabled={deleting}
                className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
              >
                Hủy
              </button>
              <button
                type="button"
                onClick={handleConfirmDelete}
                disabled={deleting}
                className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-rose-600 hover:bg-rose-700 rounded-xl disabled:opacity-50"
              >
                {deleting ? (
                  <>
                    <Loader2 className="w-4 h-4 animate-spin" />
                    <span>Đang xóa…</span>
                  </>
                ) : (
                  <span>Xóa lớp học</span>
                )}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>,
    document.body
  );
}
