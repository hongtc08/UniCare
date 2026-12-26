import { useState, useEffect, useCallback, useRef } from "react";
import { createPortal } from "react-dom";
import {
  AlertTriangle,
  Building2,
  Check,
  CheckCircle2,
  ChevronDown,
  ClipboardCheck,
  Clock,
  Eye,
  FileHeart,
  Loader2,
  RefreshCw,
  ShieldCheck,
  Stethoscope,
  UserCheck,
  X,
} from "lucide-react";
import { adminCounselingResultApi } from "../../api/adminCounselingResultApi";
import Toast from "../../components/common/Toast";

const VERIFY_TABS = [
  { value: "false", label: "Chờ xác nhận" },
  { value: "true", label: "Đã tiếp nhận" },
  { value: "ALL", label: "Tất cả" },
];

const PRIORITY_OPTIONS = [
  { value: "ALL", label: "Tất cả mức độ", dotClass: "bg-slate-300" },
  { value: "CRITICAL", label: "Khẩn cấp", dotClass: "bg-rose-500" },
  { value: "HIGH", label: "Ưu tiên cao", dotClass: "bg-orange-500" },
  { value: "MEDIUM", label: "Trung bình", dotClass: "bg-amber-500" },
  { value: "LOW", label: "Thấp", dotClass: "bg-emerald-500" },
];

const PRIORITY_META = {
  CRITICAL: {
    label: "Khẩn cấp",
    badgeClass: "bg-rose-50 text-rose-700 border-rose-200",
    dotClass: "bg-rose-500",
  },
  HIGH: {
    label: "Ưu tiên cao",
    badgeClass: "bg-orange-50 text-orange-700 border-orange-200",
    dotClass: "bg-orange-500",
  },
  MEDIUM: {
    label: "Trung bình",
    badgeClass: "bg-amber-50 text-amber-700 border-amber-200",
    dotClass: "bg-amber-500",
  },
  LOW: {
    label: "Thấp",
    badgeClass: "bg-emerald-50 text-emerald-700 border-emerald-200",
    dotClass: "bg-emerald-500",
  },
};

const QUICK_NOTE_CHIPS = [
  "Đã tiếp nhận & lưu hồ sơ",
  "Đã liên hệ cố vấn học tập",
  "Đang phối hợp hỗ trợ sinh viên",
];

function getSuggestionBoxClass(priorityLevel) {
  const key = String(priorityLevel || "").trim().toUpperCase();
  if (key === "CRITICAL") {
    return "bg-rose-50/75 border-rose-100 border-l-4 border-l-rose-500";
  }
  if (key === "HIGH") {
    return "bg-amber-50/75 border-amber-100 border-l-4 border-l-amber-500";
  }
  return "bg-blue-50/70 border-blue-100 border-l-4 border-l-blue-500";
}

function formatDateTime(value) {
  if (!value) return "—";
  const d = new Date(value);
  return Number.isNaN(d.getTime())
    ? "—"
    : d.toLocaleString("vi-VN", {
        day: "2-digit",
        month: "2-digit",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
      });
}

function getPriorityInfo(rawLevel) {
  const key = String(rawLevel || "").trim().toUpperCase();
  return (
    PRIORITY_META[key] || {
      label: rawLevel || "Chưa phân loại",
      badgeClass: "bg-slate-100 text-slate-600 border-slate-200",
      dotClass: "bg-slate-400",
    }
  );
}

/**
 * Trang Tiếp nhận & Xác nhận (Verify) Kết quả tư vấn tâm lý dành cho Phòng CTSV (/admin/counseling-results).
 * Hiển thị ghi nhận tư vấn từ chuyên gia, phiếu đề xuất khám chuyên sâu (nếu có) và trạng thái tiếp nhận.
 */
export default function AdminCounselingResultsPage() {
  const [verifiedFilter, setVerifiedFilter] = useState("false");
  const [priorityFilter, setPriorityFilter] = useState("ALL");
  const [priorityMenuOpen, setPriorityMenuOpen] = useState(false);
  const priorityMenuRef = useRef(null);
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [revision, setRevision] = useState(0);

  const [detailTarget, setDetailTarget] = useState(null);
  const [verifyTarget, setVerifyTarget] = useState(null);
  const [ctsvNote, setCtsvNote] = useState("");
  const [verifying, setVerifying] = useState(false);

  const [toast, setToast] = useState(null);

  useEffect(() => {
    if (!priorityMenuOpen) return undefined;
    const handlePointerDown = (event) => {
      if (!priorityMenuRef.current?.contains(event.target)) {
        setPriorityMenuOpen(false);
      }
    };
    const handleKeyDown = (event) => {
      if (event.key === "Escape") {
        setPriorityMenuOpen(false);
      }
    };
    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [priorityMenuOpen]);

  useEffect(() => {
    if (!detailTarget) return undefined;
    const handleKeyDown = (event) => {
      if (event.key === "Escape") {
        setDetailTarget(null);
      }
    };
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  }, [detailTarget]);

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 4000);
  }, []);

  const reload = useCallback(() => {
    setLoading(true);
    setError(null);
    setRevision((prev) => prev + 1);
  }, []);

  const handleVerifiedFilterChange = (value) => {
    setVerifiedFilter(value);
    setLoading(true);
    setError(null);
  };

  const handlePriorityFilterChange = (value) => {
    setPriorityFilter(value);
    setLoading(true);
    setError(null);
  };

  useEffect(() => {
    let active = true;

    adminCounselingResultApi
      .getCounselingResults({
        ctsvVerified: verifiedFilter === "ALL" ? undefined : verifiedFilter,
        priorityLevel: priorityFilter === "ALL" ? undefined : priorityFilter,
      })
      .then((list) => {
        if (!active) return;
        setItems(Array.isArray(list) ? list : []);
      })
      .catch((err) => {
        if (!active) return;
        const status = err?.response?.status;
        if (status === 404 || status === 501) {
          setError(
            "API tiếp nhận kết quả tư vấn (/api/admin/counseling-results) chưa được kích hoạt trên máy chủ. Vui lòng thử lại sau khi Backend hoàn tất."
          );
        } else {
          setError(
            err?.response?.data?.message ||
              err?.message ||
              "Không thể tải danh sách kết quả tư vấn. Vui lòng thử lại."
          );
        }
        setItems([]);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [verifiedFilter, priorityFilter, revision]);

  const openVerifyModal = (item) => {
    setVerifyTarget(item);
    setCtsvNote(item?.ctsvNote || "");
  };

  const handleConfirmVerify = async (e) => {
    e.preventDefault();
    if (!verifyTarget || verifying) return;
    try {
      setVerifying(true);
      await adminCounselingResultApi.verifyCounselingResult(verifyTarget.id, ctsvNote);
      showToast("Đã xác nhận tiếp nhận kết quả tư vấn thành công!", "success");
      setVerifyTarget(null);
      setCtsvNote("");
      reload();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể xác nhận tiếp nhận. Vui lòng thử lại.",
        "error"
      );
    } finally {
      setVerifying(false);
    }
  };

  return (
    <section
      className="w-full max-w-[1440px] mx-auto space-y-5"
      aria-labelledby="counseling-results-title"
    >
      {toast && (
        <Toast
          message={toast.message}
          type={toast.type}
          onClose={() => setToast(null)}
        />
      )}

      {/* PAGE HEADER */}
      <header className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1
            id="counseling-results-title"
            className="text-2xl font-bold text-slate-900 tracking-tight"
          >
            Tiếp nhận kết quả tư vấn
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Theo dõi ghi nhận của Chuyên gia tâm lý, phiếu đề xuất khám chuyên sâu và xác nhận tiếp nhận từ Phòng CTSV.
          </p>
        </div>

        <button
          type="button"
          onClick={reload}
          disabled={loading}
          className="h-10 self-start sm:self-auto inline-flex items-center gap-1.5 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-200/90 hover:bg-slate-50 rounded-xl shadow-xs transition-colors disabled:opacity-50"
        >
          <RefreshCw className={`w-4 h-4 ${loading ? "animate-spin text-blue-600" : ""}`} />
          <span>Làm mới</span>
        </button>
      </header>

      {/* FILTER BAR */}
      <div className="bg-white rounded-2xl border border-slate-200/90 p-4 shadow-card flex flex-wrap items-center justify-between gap-3">
        <div
          className="flex flex-wrap items-center gap-1.5"
          role="group"
          aria-label="Lọc trạng thái tiếp nhận"
        >
          {VERIFY_TABS.map((tab) => {
            const active = verifiedFilter === tab.value;
            return (
              <button
                key={tab.value}
                type="button"
                aria-pressed={active}
                onClick={() => handleVerifiedFilterChange(tab.value)}
                className={`h-9 px-3.5 rounded-xl text-xs font-semibold transition-all ${
                  active
                    ? "bg-blue-600 text-white shadow-sm"
                    : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                }`}
              >
                {tab.label}
              </button>
            );
          })}
        </div>

        <div className="flex items-center gap-2">
          <span className="text-xs font-semibold text-slate-500 whitespace-nowrap">
            Mức độ ưu tiên:
          </span>
          <div className="relative" ref={priorityMenuRef}>
            <button
              type="button"
              aria-haspopup="listbox"
              aria-expanded={priorityMenuOpen}
              aria-label="Lọc theo mức độ ưu tiên"
              onClick={() => setPriorityMenuOpen((open) => !open)}
              className={`h-9 min-w-[175px] px-3.5 text-sm bg-white/90 border rounded-xl text-slate-700 flex items-center justify-between gap-2 transition-all cursor-pointer ${
                priorityMenuOpen
                  ? "border-sky-500 ring-2 ring-sky-500/20"
                  : "border-slate-200/90 hover:border-sky-400"
              }`}
            >
              <span className="inline-flex items-center gap-2 truncate font-medium">
                <span
                  className={`w-2 h-2 rounded-full shrink-0 ${
                    (PRIORITY_OPTIONS.find((opt) => opt.value === priorityFilter) || PRIORITY_OPTIONS[0]).dotClass
                  }`}
                />
                <span>
                  {(PRIORITY_OPTIONS.find((opt) => opt.value === priorityFilter) || PRIORITY_OPTIONS[0]).label}
                </span>
              </span>
              <ChevronDown
                className={`w-4 h-4 text-slate-500 shrink-0 transition-transform duration-150 ${
                  priorityMenuOpen ? "rotate-180 text-sky-600" : ""
                }`}
              />
            </button>

            {priorityMenuOpen && (
              <ul
                role="listbox"
                aria-label="Chọn mức độ ưu tiên"
                className="absolute right-0 top-[calc(100%+6px)] z-40 min-w-[200px] p-1.5 rounded-2xl border border-slate-200/90 bg-white/95 backdrop-blur-xl shadow-xl shadow-sky-900/10 space-y-0.5"
              >
                {PRIORITY_OPTIONS.map((option) => {
                  const selected = priorityFilter === option.value;
                  return (
                    <li key={option.value} role="option" aria-selected={selected}>
                      <button
                        type="button"
                        onClick={() => {
                          handlePriorityFilterChange(option.value);
                          setPriorityMenuOpen(false);
                        }}
                        className={`w-full px-3 py-2 rounded-xl text-sm flex items-center justify-between gap-2 text-left transition-colors cursor-pointer ${
                          selected
                            ? "bg-sky-50 text-sky-800 font-semibold"
                            : "text-slate-700 hover:bg-slate-100/80 hover:text-slate-900"
                        }`}
                      >
                        <span className="inline-flex items-center gap-2">
                          <span className={`w-2 h-2 rounded-full shrink-0 ${option.dotClass}`} />
                          <span>{option.label}</span>
                        </span>
                        {selected && <Check className="w-4 h-4 shrink-0 text-sky-600" />}
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}
          </div>
        </div>
      </div>

      {/* BẢNG DANH SÁCH CA TƯ VẤN ĐÃ HOÀN TẤT */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
        {loading ? (
          <div className="p-6 space-y-3 animate-pulse" role="status">
            {[1, 2, 3, 4].map((i) => (
              <div key={i} className="h-16 rounded-xl bg-slate-100" />
            ))}
          </div>
        ) : error ? (
          <div className="p-12 text-center space-y-3">
            <AlertTriangle className="w-8 h-8 mx-auto text-amber-500" />
            <p role="alert" className="text-sm font-semibold text-slate-800 max-w-xl mx-auto">
              {error}
            </p>
            <button
              type="button"
              onClick={reload}
              className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl inline-flex items-center gap-1.5"
            >
              <RefreshCw className="w-4 h-4" />
              <span>Thử lại</span>
            </button>
          </div>
        ) : items.length === 0 ? (
          <div className="p-14 text-center space-y-2 text-slate-400">
            <ClipboardCheck className="w-9 h-9 mx-auto text-slate-300" />
            <p className="text-sm font-semibold text-slate-700">
              {verifiedFilter === "false"
                ? "Không có kết quả tư vấn nào đang chờ xác nhận"
                : "Chưa có dữ liệu kết quả tư vấn phù hợp bộ lọc"}
            </p>
            <p className="text-xs text-slate-500">
              Các buổi tư vấn sau khi Chuyên gia tâm lý hoàn tất sẽ tự động hiển thị tại đây.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-sm">
              <thead>
                <tr className="bg-[#F1F5F9] border-b border-slate-200 text-xs font-bold uppercase tracking-wider text-slate-500">
                  <th className="px-4 py-3.5 whitespace-nowrap">Mã lịch &amp; Thời gian</th>
                  <th className="px-4 py-3.5 whitespace-nowrap">Sinh viên</th>
                  <th className="px-4 py-3.5 whitespace-nowrap">Chuyên gia &amp; Ưu tiên</th>
                  <th className="px-4 py-3.5">Đề xuất hỗ trợ nhà trường</th>
                  <th className="px-4 py-3.5 whitespace-nowrap">Trạng thái CTSV</th>
                  <th className="px-4 py-3.5 text-right whitespace-nowrap">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {items.map((item) => {
                  const priority = getPriorityInfo(item?.priorityLevel);
                  const isVerified = Boolean(item?.ctsvVerified);
                  const appointmentCode = item?.appointmentCode || `#${item?.appointmentId || item?.id}`;
                  const studentName = item?.studentName || "Sinh viên";
                  const studentCode = item?.studentCode || "—";
                  const doctorName = item?.doctorName || "Chuyên gia tâm lý";
                  const completedAt = item?.completedAt || item?.updatedAt;
                  const suggestion = item?.schoolSupportSuggestion?.trim();
                  const hasTransfer = Boolean(item?.transferRecord || item?.hasTransferRecord);

                  return (
                    <tr key={item.id} className="hover:bg-slate-50/70 transition-colors align-top">
                      <td className="px-4 py-3.5 whitespace-nowrap">
                        <div className="font-mono text-xs font-semibold text-blue-600 tabular-nums">
                          {appointmentCode}
                        </div>
                        <div className="text-xs text-slate-500 tabular-nums mt-0.5">
                          {formatDateTime(completedAt)}
                        </div>
                      </td>
                      <td className="px-4 py-3.5">
                        <div className="text-sm font-semibold text-slate-900 whitespace-nowrap">
                          {studentName}
                        </div>
                        <div className="font-mono text-xs text-slate-500 tabular-nums mt-0.5">
                          {studentCode}
                        </div>
                      </td>
                      <td className="px-4 py-3.5 whitespace-nowrap">
                        <div className="text-sm font-medium text-slate-800">
                          {doctorName}
                        </div>
                        <div className="mt-1 flex flex-wrap items-center gap-1.5">
                          <span
                            className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold border ${priority.badgeClass}`}
                          >
                            <span className={`w-1.5 h-1.5 rounded-full ${priority.dotClass}`} />
                            <span>{priority.label}</span>
                          </span>
                          {hasTransfer && (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200">
                              <FileHeart className="w-3 h-3 shrink-0" />
                              <span>Phiếu khám chuyên sâu</span>
                            </span>
                          )}
                        </div>
                      </td>
                      <td className="px-4 py-3.5 max-w-xs text-sm text-slate-700 leading-relaxed">
                        {suggestion ? (
                          <p className="line-clamp-2" title={suggestion}>
                            {suggestion}
                          </p>
                        ) : (
                          <span className="text-xs text-slate-400 italic">
                            Không có đề xuất hỗ trợ đặc biệt
                          </span>
                        )}
                      </td>
                      <td className="px-4 py-3.5">
                        {isVerified ? (
                          <div className="space-y-1">
                            <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200 whitespace-nowrap">
                              <CheckCircle2 className="w-3.5 h-3.5" />
                              <span>Đã tiếp nhận</span>
                            </span>
                            {item?.ctsvNote && (
                              <p
                                className="text-xs text-slate-600 line-clamp-2 max-w-[190px]"
                                title={item.ctsvNote}
                              >
                                {item.ctsvNote}
                              </p>
                            )}
                          </div>
                        ) : (
                          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-amber-50 text-amber-700 border border-amber-200 whitespace-nowrap">
                            <Clock className="w-3.5 h-3.5" />
                            <span>Chờ xác nhận</span>
                          </span>
                        )}
                      </td>
                      <td className="px-4 py-3.5 text-right whitespace-nowrap">
                        <div className="inline-flex items-center justify-end gap-2">
                          <button
                            type="button"
                            onClick={() => setDetailTarget(item)}
                            className="h-9 inline-flex items-center gap-1.5 px-3 text-xs font-semibold text-slate-700 bg-white border border-slate-200/90 hover:bg-sky-50 hover:border-sky-300 hover:text-sky-800 rounded-xl shadow-xs transition-all whitespace-nowrap shrink-0 cursor-pointer"
                          >
                            <Eye className="w-3.5 h-3.5 shrink-0" />
                            <span>Xem chi tiết</span>
                          </button>
                          {!isVerified ? (
                            <button
                              type="button"
                              onClick={() => openVerifyModal(item)}
                              className="h-9 inline-flex items-center gap-1.5 px-3.5 text-xs font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-xs transition-all whitespace-nowrap shrink-0 cursor-pointer"
                            >
                              <ShieldCheck className="w-3.5 h-3.5 shrink-0" />
                              <span>Xác nhận</span>
                            </button>
                          ) : (
                            <span className="inline-flex items-center gap-1 px-1.5 text-xs font-medium text-emerald-700 whitespace-nowrap">
                              <UserCheck className="w-3.5 h-3.5 shrink-0" />
                              <span>Đã xử lý</span>
                            </span>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* MODAL XEM CHI TIẾT KẾT QUẢ TƯ VẤN & PHIẾU KHÁM CHUYÊN SÂU */}
      {detailTarget &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9998] flex items-center justify-center p-4 bg-slate-900/45 backdrop-blur-sm"
            role="dialog"
            aria-modal="true"
            aria-labelledby="detail-counseling-title"
            onClick={(e) => {
              if (e.target === e.currentTarget) {
                setDetailTarget(null);
              }
            }}
          >
            <div className="bg-white/95 backdrop-blur-xl rounded-2xl shadow-2xl border border-white/90 max-w-2xl w-full max-h-[88dvh] overflow-hidden flex flex-col">
              <div className="px-6 py-4 bg-gradient-to-r from-sky-50 via-blue-50/70 to-indigo-50/80 border-b border-sky-200/70 flex items-center justify-between gap-3 shrink-0">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-10 h-10 rounded-xl bg-white border border-sky-200/80 text-sky-600 shadow-xs flex items-center justify-center shrink-0">
                    <Stethoscope className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h3
                      id="detail-counseling-title"
                      className="text-base font-bold text-slate-900 truncate"
                    >
                      Chi tiết kết quả buổi tư vấn
                    </h3>
                    <p className="text-xs text-slate-600 mt-0.5 tabular-nums truncate">
                      Mã lịch: {detailTarget.appointmentCode || `#${detailTarget.appointmentId || detailTarget.id}`}
                      {detailTarget.checkupCode ? ` · Phiếu: ${detailTarget.checkupCode}` : ""}
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setDetailTarget(null)}
                  className="w-9 h-9 text-slate-500 hover:text-slate-800 hover:bg-white/70 rounded-xl flex items-center justify-center shrink-0 cursor-pointer"
                  aria-label="Đóng"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>

              <div className="p-6 space-y-5 overflow-y-auto">
                {/* Thông tin hành chính */}
                <div className="bg-slate-50/80 border border-slate-200/80 rounded-2xl p-4 space-y-3">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div className="space-y-0.5 min-w-0">
                      <span className="text-[11px] font-semibold uppercase tracking-wide text-slate-400 block">
                        Sinh viên
                      </span>
                      <div className="flex flex-wrap items-center gap-2">
                        <strong className="text-[15px] font-bold text-slate-900">
                          {detailTarget.studentName || "Sinh viên"}
                        </strong>
                        <span className="px-2 py-0.5 rounded-md bg-white border border-slate-200 font-mono text-xs text-slate-600 tabular-nums">
                          {detailTarget.studentCode || "—"}
                        </span>
                      </div>
                      {(detailTarget.className || detailTarget.facultyName) && (
                        <p className="text-xs text-slate-500">
                          {[detailTarget.className, detailTarget.facultyName].filter(Boolean).join(" · ")}
                        </p>
                      )}
                    </div>
                    <span
                      className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold border shrink-0 ${
                        getPriorityInfo(detailTarget.priorityLevel).badgeClass
                      }`}
                    >
                      <span
                        className={`w-1.5 h-1.5 rounded-full ${
                          getPriorityInfo(detailTarget.priorityLevel).dotClass
                        }`}
                      />
                      {getPriorityInfo(detailTarget.priorityLevel).label}
                    </span>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-3 border-t border-slate-200/70 text-xs">
                    <div>
                      <span className="text-slate-400 uppercase font-semibold tracking-wide block">Chuyên gia</span>
                      <span className="text-sm font-medium text-slate-800 mt-0.5 block">
                        {detailTarget.doctorName || "Chuyên gia tâm lý"}
                      </span>
                    </div>
                    <div>
                      <span className="text-slate-400 uppercase font-semibold tracking-wide block">Hoàn tất lúc</span>
                      <span className="text-sm font-medium text-slate-800 mt-0.5 block tabular-nums">
                        {formatDateTime(detailTarget.completedAt || detailTarget.updatedAt)}
                      </span>
                    </div>
                    <div>
                      <span className="text-slate-400 uppercase font-semibold tracking-wide block">Phòng / Ca trực</span>
                      <span className="text-sm font-medium text-slate-800 mt-0.5 block">
                        {detailTarget.room || "—"}
                      </span>
                    </div>
                  </div>
                </div>

                {/* Ghi nhận từ bác sĩ / chuyên gia */}
                <div className="space-y-3">
                  <h4 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                    <Stethoscope className="w-4 h-4 text-sky-600" />
                    <span>Ghi nhận của chuyên gia tâm lý</span>
                  </h4>
                  <div className="grid gap-3">
                    <div className="rounded-xl border border-slate-200/80 bg-white p-3.5 space-y-1">
                      <span className="text-[11px] font-semibold uppercase tracking-wide text-slate-400 block">
                        Triệu chứng / Biểu hiện ghi nhận
                      </span>
                      <p className="text-sm text-slate-800 whitespace-pre-wrap leading-relaxed">
                        {detailTarget.symptoms?.trim() || "Chưa có ghi nhận."}
                      </p>
                    </div>
                    <div className="rounded-xl border border-slate-200/80 bg-white p-3.5 space-y-1">
                      <span className="text-[11px] font-semibold uppercase tracking-wide text-slate-400 block">
                        Đánh giá / Ghi chú chuyên môn
                      </span>
                      <p className="text-sm text-slate-800 whitespace-pre-wrap leading-relaxed">
                        {detailTarget.diagnosisNotes?.trim() || "Chưa có ghi nhận."}
                      </p>
                    </div>
                    <div className="rounded-xl border border-slate-200/80 bg-white p-3.5 space-y-1">
                      <span className="text-[11px] font-semibold uppercase tracking-wide text-slate-400 block">
                        Hướng xử lý &amp; Khuyến nghị
                      </span>
                      <p className="text-sm text-slate-800 whitespace-pre-wrap leading-relaxed">
                        {detailTarget.treatmentSuggestions?.trim() || "Chưa có ghi nhận."}
                      </p>
                    </div>
                    <div className={`rounded-xl border p-3.5 space-y-1 ${getSuggestionBoxClass(detailTarget.priorityLevel)}`}>
                      <span className="text-[11px] font-semibold uppercase tracking-wide text-slate-500 block">
                        Đề xuất hỗ trợ từ nhà trường (CTSV)
                      </span>
                      <p className="text-sm text-slate-800 whitespace-pre-wrap leading-relaxed">
                        {detailTarget.schoolSupportSuggestion?.trim() || "Không có đề xuất hỗ trợ đặc biệt."}
                      </p>
                    </div>
                  </div>
                </div>

                {/* Phiếu đề xuất khám chuyên sâu */}
                <div className="space-y-2.5">
                  <h4 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                    <FileHeart className="w-4 h-4 text-rose-600" />
                    <span>Phiếu đề xuất khám chuyên sâu</span>
                  </h4>
                  {detailTarget.transferRecord ? (
                    <div className="rounded-2xl border border-rose-200 bg-rose-50/70 p-4 space-y-3">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div className="inline-flex items-center gap-2 text-sm font-bold text-rose-900">
                          <Building2 className="w-4 h-4 text-rose-600 shrink-0" />
                          <span>{detailTarget.transferRecord.targetHospital}</span>
                        </div>
                        <span className="px-2.5 py-0.5 rounded-md bg-white border border-rose-200 font-mono text-xs font-semibold text-rose-700">
                          {detailTarget.transferRecord.recordCode}
                        </span>
                      </div>
                      <div className="space-y-2 text-sm">
                        <div>
                          <span className="text-[11px] font-semibold uppercase tracking-wide text-rose-700/80 block">
                            Tình trạng hiện tại
                          </span>
                          <p className="text-slate-800 whitespace-pre-wrap leading-relaxed mt-0.5">
                            {detailTarget.transferRecord.currentCondition || "—"}
                          </p>
                        </div>
                        <div>
                          <span className="text-[11px] font-semibold uppercase tracking-wide text-rose-700/80 block">
                            Lý do đề xuất khám chuyên sâu
                          </span>
                          <p className="text-slate-800 whitespace-pre-wrap leading-relaxed mt-0.5">
                            {detailTarget.transferRecord.transferReason || "—"}
                          </p>
                        </div>
                        <div className="text-xs text-rose-700/90 tabular-nums pt-1 border-t border-rose-200/70">
                          Lập phiếu lúc: {formatDateTime(detailTarget.transferRecord.transferredAt)}
                        </div>
                      </div>
                    </div>
                  ) : (
                    <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50/70 px-4 py-3 text-xs text-slate-500 italic">
                      Chuyên gia không lập phiếu đề xuất khám chuyên sâu cho buổi tư vấn này.
                    </div>
                  )}
                </div>

                {/* Trạng thái tiếp nhận CTSV */}
                {detailTarget.ctsvVerified && (
                  <div className="rounded-xl border border-emerald-200 bg-emerald-50/70 p-4 space-y-1.5 text-sm">
                    <div className="flex flex-wrap items-center gap-2 text-emerald-800 font-semibold">
                      <CheckCircle2 className="w-4 h-4 shrink-0" />
                      <span>Đã tiếp nhận bởi {detailTarget.ctsvVerifiedByName || "Phòng CTSV"}</span>
                      <span className="text-xs font-normal text-emerald-700 tabular-nums">
                        ({formatDateTime(detailTarget.ctsvVerifiedAt)})
                      </span>
                    </div>
                    {detailTarget.ctsvNote && (
                      <p className="text-slate-700 whitespace-pre-wrap pl-6">
                        {detailTarget.ctsvNote}
                      </p>
                    )}
                  </div>
                )}
              </div>

              <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5 shrink-0">
                <button
                  type="button"
                  onClick={() => setDetailTarget(null)}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl cursor-pointer"
                >
                  Đóng
                </button>
                {!detailTarget.ctsvVerified && (
                  <button
                    type="button"
                    onClick={() => {
                      const target = detailTarget;
                      setDetailTarget(null);
                      openVerifyModal(target);
                    }}
                    className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta cursor-pointer"
                  >
                    <ShieldCheck className="w-4 h-4" />
                    <span>Xác nhận đã tiếp nhận</span>
                  </button>
                )}
              </div>
            </div>
          </div>,
          document.body
        )}

      {/* MODAL XÁC NHẬN ĐÃ TIẾP NHẬN (VERIFY) */}
      {verifyTarget &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            aria-labelledby="verify-counseling-title"
            onClick={(e) => {
              if (e.target === e.currentTarget && !verifying) {
                setVerifyTarget(null);
              }
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-lg w-full overflow-hidden flex flex-col">
              <div className="px-6 py-4 bg-gradient-to-r from-emerald-50 via-teal-50/80 to-green-50 border-b border-emerald-200/80 flex items-center justify-between gap-3">
                <div className="flex items-center gap-3">
                  <div className="w-9 h-9 rounded-xl bg-white border border-emerald-200/80 text-emerald-600 shadow-xs flex items-center justify-center shrink-0">
                    <ShieldCheck className="w-5 h-5" />
                  </div>
                  <div>
                    <h3
                      id="verify-counseling-title"
                      className="text-base font-bold text-emerald-950"
                    >
                      Xác nhận tiếp nhận kết quả tư vấn
                    </h3>
                    <p className="text-xs text-emerald-700 mt-0.5 tabular-nums">
                      Mã lịch: {verifyTarget.appointmentCode || `#${verifyTarget.appointmentId || verifyTarget.id}`}
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setVerifyTarget(null)}
                  disabled={verifying}
                  className="w-9 h-9 text-emerald-700 hover:text-emerald-900 hover:bg-emerald-100/70 rounded-lg flex items-center justify-center shrink-0"
                  aria-label="Đóng"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>

              <form onSubmit={handleConfirmVerify}>
                <div className="p-6 space-y-4">
                  {/* Tóm tắt hành chính & đề xuất hỗ trợ (không có triệu chứng/chẩn đoán) */}
                  <div className="bg-slate-50/80 border border-slate-200/80 rounded-2xl p-4 space-y-3.5">
                    <div className="flex flex-wrap items-start justify-between gap-2">
                      <div className="space-y-0.5 min-w-0">
                        <span className="text-[11px] uppercase tracking-wide text-slate-400 block">
                          Sinh viên
                        </span>
                        <div className="flex flex-wrap items-center gap-2">
                          <strong className="text-[15px] font-bold text-slate-900">
                            {verifyTarget.studentName || "Sinh viên"}
                          </strong>
                          <span className="px-2 py-0.5 rounded-md bg-white border border-slate-200 font-mono text-xs text-slate-500 tabular-nums">
                            {verifyTarget.studentCode || "—"}
                          </span>
                        </div>
                      </div>
                      <span
                        className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold border shrink-0 ${
                          getPriorityInfo(verifyTarget.priorityLevel).badgeClass
                        }`}
                      >
                        <span
                          className={`w-1.5 h-1.5 rounded-full ${
                            getPriorityInfo(verifyTarget.priorityLevel).dotClass
                          }`}
                        />
                        {getPriorityInfo(verifyTarget.priorityLevel).label}
                      </span>
                    </div>

                    <div className="grid grid-cols-2 gap-3 pt-3 border-t border-slate-200/70">
                      <div className="space-y-0.5 min-w-0">
                        <span className="text-[11px] uppercase tracking-wide text-slate-400 block">
                          Chuyên gia phụ trách
                        </span>
                        <span className="text-sm font-medium text-slate-800 block truncate">
                          {verifyTarget.doctorName || "Chuyên gia tâm lý"}
                        </span>
                      </div>
                      <div className="space-y-0.5 min-w-0">
                        <span className="text-[11px] uppercase tracking-wide text-slate-400 block">
                          Hoàn tất lúc
                        </span>
                        <span className="text-sm font-medium text-slate-800 block tabular-nums">
                          {formatDateTime(verifyTarget.completedAt || verifyTarget.updatedAt)}
                        </span>
                      </div>
                    </div>

                    <div className="pt-3 border-t border-slate-200/70 space-y-1.5">
                      <span className="text-[11px] uppercase tracking-wide text-slate-400 block">
                        Đề xuất hỗ trợ từ nhà trường
                      </span>
                      {verifyTarget.schoolSupportSuggestion?.trim() ? (
                        <div
                          className={`border rounded-xl p-3 text-sm text-slate-800 leading-relaxed ${getSuggestionBoxClass(
                            verifyTarget.priorityLevel
                          )}`}
                        >
                          {verifyTarget.schoolSupportSuggestion.trim()}
                        </div>
                      ) : (
                        <p className="text-sm italic text-slate-400">
                          Không có đề xuất hỗ trợ đặc biệt.
                        </p>
                      )}
                    </div>
                  </div>

                  {/* Ghi chú tiếp nhận của CTSV + Quick-fill chips */}
                  <div>
                    <label
                      htmlFor="ctsv-verify-note"
                      className="block text-sm font-semibold text-slate-800 mb-2"
                    >
                      Ghi chú tiếp nhận{" "}
                      <span className="font-normal text-slate-400">(tùy chọn)</span>
                    </label>
                    <div className="flex flex-wrap gap-1.5 mb-2">
                      {QUICK_NOTE_CHIPS.map((chip) => (
                        <button
                          key={chip}
                          type="button"
                          onClick={() => setCtsvNote(chip)}
                          className="px-2.5 py-1 rounded-full text-xs font-medium bg-slate-100 text-slate-600 hover:bg-blue-50 hover:text-blue-700 transition-colors"
                        >
                          {chip}
                        </button>
                      ))}
                    </div>
                    <textarea
                      id="ctsv-verify-note"
                      rows={3}
                      maxLength={500}
                      value={ctsvNote}
                      onChange={(e) => setCtsvNote(e.target.value)}
                      placeholder="VD: Đã liên hệ cố vấn học tập hỗ trợ gia hạn lịch thi, tiếp tục theo dõi..."
                      className="w-full p-3.5 text-sm border border-slate-200 rounded-xl leading-relaxed resize-none focus:outline-none focus:ring-2 focus:ring-blue-500/15 focus:border-blue-500"
                    />
                  </div>
                </div>

                <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5">
                  <button
                    type="button"
                    onClick={() => setVerifyTarget(null)}
                    disabled={verifying}
                    className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
                  >
                    Hủy
                  </button>
                  <button
                    type="submit"
                    disabled={verifying}
                    className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta disabled:opacity-50"
                  >
                    {verifying ? (
                      <>
                        <Loader2 className="w-4 h-4 animate-spin" />
                        <span>Đang xác nhận...</span>
                      </>
                    ) : (
                      <>
                        <CheckCircle2 className="w-4 h-4" />
                        <span>Xác nhận đã tiếp nhận</span>
                      </>
                    )}
                  </button>
                </div>
              </form>
            </div>
          </div>,
          document.body
        )}
    </section>
  );
}
