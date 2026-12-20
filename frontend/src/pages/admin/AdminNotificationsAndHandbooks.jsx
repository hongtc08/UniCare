import { useState, useEffect, useCallback } from "react";
import { createPortal } from "react-dom";
import {
  Bell,
  Send,
  Save,
  Edit3,
  Users,
  RefreshCw,
  Loader2,
} from "lucide-react";
import { notificationApi } from "../../api/notificationApi";
import Toast from "../../components/common/Toast";

const BROADCAST_TOPIC_LABEL_MAP = {
  BLOOD_DONATION: "Hiến máu nhân đạo",
  EPIDEMIC_ALERT: "Cảnh báo dịch bệnh",
  CAMPUS_CHECKUP: "Khám sức khỏe định kỳ",
  HEALTH_CHECKUP: "Khám sức khỏe định kỳ",
  MENTAL_HEALTH: "Sức khỏe tinh thần",
  HEALTH_INSURANCE: "Bảo hiểm y tế",
  VACCINATION: "Tiêm chủng phòng ngừa",
  COUNSELING: "Tư vấn tâm lý",
  GENERAL: "Thông báo chung",
  SYSTEM: "Thông báo hệ thống",
};

function formatBroadcastTopic(rawTopic) {
  if (!rawTopic) return "";
  const normalized = String(rawTopic).trim().toUpperCase();
  return BROADCAST_TOPIC_LABEL_MAP[normalized] || rawTopic;
}

const EMPTY_BROADCAST_FORM = {
  id: null,
  topic: "",
  title: "",
  content: "",
};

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

/**
 * Trang Trung tâm Thông báo toàn trường (/admin/notifications - UC-12.A).
 */
export default function AdminNotificationsAndHandbooks() {
  const [toast, setToast] = useState(null);

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 4000);
  }, []);

  const [broadcasts, setBroadcasts] = useState([]);
  const [broadcastLoading, setBroadcastLoading] = useState(true);
  const [broadcastSubmitting, setBroadcastSubmitting] = useState(false);
  const [broadcastForm, setBroadcastForm] = useState(EMPTY_BROADCAST_FORM);
  const [broadcastErrors, setBroadcastErrors] = useState({});
  const [confirmSendOpen, setConfirmSendOpen] = useState(false);
  const [broadcastRevision, setBroadcastRevision] = useState(0);

  const loadBroadcastData = useCallback(() => {
    setBroadcastLoading(true);
    setBroadcastRevision((prev) => prev + 1);
  }, []);

  useEffect(() => {
    let active = true;

    notificationApi
      .getBroadcastNotifications()
      .then((list) => {
        if (!active) return;
        setBroadcasts(Array.isArray(list) ? list : []);
      })
      .catch((err) => {
        if (!active) return;
        showToast(
          err?.response?.data?.message ||
            err?.message ||
            "Không thể tải dữ liệu thông báo diện rộng.",
          "error"
        );
      })
      .finally(() => {
        if (active) setBroadcastLoading(false);
      });

    return () => {
      active = false;
    };
  }, [broadcastRevision, showToast]);

  const validateBroadcast = () => {
    const errs = {};
    if (!broadcastForm.title.trim()) {
      errs.title = "Vui lòng nhập tiêu đề thông báo";
    } else if (broadcastForm.title.trim().length > 200) {
      errs.title = "Tiêu đề không được vượt quá 200 ký tự";
    }
    if (!broadcastForm.content.trim()) {
      errs.content = "Vui lòng nhập nội dung thông báo";
    }
    setBroadcastErrors(errs);
    return Object.keys(errs).length === 0;
  };

  const handleRequestSendBroadcast = () => {
    if (broadcastSubmitting || !validateBroadcast()) return;
    setConfirmSendOpen(true);
  };

  const handleSaveBroadcast = async (targetStatus) => {
    if (broadcastSubmitting || !validateBroadcast()) return;

    const payload = {
      topic: broadcastForm.topic.trim() || null,
      title: broadcastForm.title.trim(),
      content: broadcastForm.content.trim(),
      targetScope: "ALL",
      facultyIds: [],
      status: targetStatus,
    };

    try {
      setBroadcastSubmitting(true);
      if (broadcastForm.id) {
        await notificationApi.updateBroadcastNotification(broadcastForm.id, payload);
      } else {
        await notificationApi.createBroadcastNotification(payload);
      }
      setConfirmSendOpen(false);
      showToast(
        targetStatus === "SENT"
          ? "Đã phát thông báo tới toàn trường thành công!"
          : "Đã lưu bản nháp thông báo.",
        "success"
      );
      setBroadcastForm(EMPTY_BROADCAST_FORM);
      setBroadcastErrors({});
      loadBroadcastData();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể lưu thông báo.",
        "error"
      );
    } finally {
      setBroadcastSubmitting(false);
    }
  };

  const handleEditDraft = (item) => {
    setBroadcastForm({
      id: item.id,
      topic: item.topic || "",
      title: item.title || "",
      content: item.content || "",
    });
    setBroadcastErrors({});
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  return (
    <div className="w-full max-w-[1440px] mx-auto space-y-5">
      <Toast toast={toast} onClose={() => setToast(null)} />

      {/* HEADER */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 tracking-tight">
            Trung tâm Thông báo toàn trường
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Soạn thảo, phát thông báo diện rộng và theo dõi lịch sử gửi tới sinh viên.
          </p>
        </div>

        <button
          type="button"
          onClick={loadBroadcastData}
          disabled={broadcastLoading}
          className="h-10 self-start sm:self-auto inline-flex items-center gap-1.5 px-3.5 text-xs font-semibold text-slate-700 bg-white hover:bg-slate-50 rounded-xl border border-slate-200/90 shadow-xs transition-colors disabled:opacity-50"
        >
          <RefreshCw
            className={`w-3.5 h-3.5 ${broadcastLoading ? "animate-spin text-blue-600" : ""}`}
          />
          <span>Làm mới</span>
        </button>
      </div>

      {/* PHÁT THÔNG BÁO TOÀN TRƯỜNG */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        {/* CỘT TRÁI (5 cols): FORM SOẠN THÔNG BÁO */}
        <div className="lg:col-span-5 bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
          <div className="px-6 py-4 border-b border-blue-100 bg-gradient-to-r from-sky-50 via-blue-50/90 to-indigo-50/80 flex items-center justify-between gap-2">
            <div className="flex items-center gap-3">
              <div className="w-9 h-9 rounded-xl bg-white border border-blue-200/80 text-blue-600 shadow-xs flex items-center justify-center shrink-0">
                <Send className="w-4 h-4" />
              </div>
              <div>
                <h2 className="text-[15px] font-bold text-slate-900">
                  {broadcastForm.id ? "Chỉnh sửa bản nháp" : "Soạn thông báo mới"}
                </h2>
                <p className="text-xs text-blue-700 mt-0.5">
                  Phạm vi gửi: Toàn bộ sinh viên đang hoạt động
                </p>
              </div>
            </div>
            {broadcastForm.id && (
              <button
                type="button"
                onClick={() => {
                  setBroadcastForm(EMPTY_BROADCAST_FORM);
                  setBroadcastErrors({});
                }}
                className="text-xs font-semibold text-slate-600 hover:text-slate-900 px-2.5 py-1 rounded-lg hover:bg-white/70"
              >
                Hủy sửa
              </button>
            )}
          </div>

          <div className="p-6 space-y-4">
            {/* Phạm vi gửi cố định Toàn trường */}
            <div className="p-3.5 rounded-xl bg-blue-50/70 border border-blue-200/70 flex items-center gap-2.5 text-sm text-blue-900">
              <Users className="w-4 h-4 text-blue-600 shrink-0" />
              <span>
                Đối tượng nhận: <strong>Toàn trường</strong> (Tất cả sinh viên)
              </span>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1.5">
                Chủ đề (tùy chọn)
              </label>
              <input
                type="text"
                maxLength={100}
                value={broadcastForm.topic}
                onChange={(e) =>
                  setBroadcastForm((prev) => ({ ...prev, topic: e.target.value }))
                }
                placeholder="VD: Sức khỏe học đường, Khảo sát DASS-21..."
                className="w-full h-11 px-3.5 text-sm border border-slate-300 rounded-xl bg-white text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1.5">
                Tiêu đề thông báo <span className="text-red-500">*</span>
              </label>
              <input
                type="text"
                maxLength={200}
                value={broadcastForm.title}
                onChange={(e) => {
                  setBroadcastForm((prev) => ({ ...prev, title: e.target.value }));
                  if (broadcastErrors.title) {
                    setBroadcastErrors((prev) => ({ ...prev, title: undefined }));
                  }
                }}
                placeholder="Nhập tiêu đề ngắn gọn, rõ ràng..."
                className={`w-full h-11 px-3.5 text-sm border rounded-xl bg-white text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20 ${
                  broadcastErrors.title
                    ? "border-red-400 focus:border-red-500"
                    : "border-slate-300 focus:border-blue-600"
                }`}
              />
              {broadcastErrors.title && (
                <p className="mt-1 text-xs text-red-600 font-medium">
                  {broadcastErrors.title}
                </p>
              )}
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1.5">
                Nội dung thông báo <span className="text-red-500">*</span>
              </label>
              <textarea
                rows={5}
                value={broadcastForm.content}
                onChange={(e) => {
                  setBroadcastForm((prev) => ({ ...prev, content: e.target.value }));
                  if (broadcastErrors.content) {
                    setBroadcastErrors((prev) => ({ ...prev, content: undefined }));
                  }
                }}
                placeholder="Nhập nội dung chi tiết thông báo gửi tới sinh viên..."
                className={`w-full p-3.5 text-sm border rounded-xl bg-white text-slate-900 leading-relaxed focus:outline-none focus:ring-2 focus:ring-blue-500/20 ${
                  broadcastErrors.content
                    ? "border-red-400 focus:border-red-500"
                    : "border-slate-300 focus:border-blue-600"
                }`}
              />
              {broadcastErrors.content && (
                <p className="mt-1 text-xs text-red-600 font-medium">
                  {broadcastErrors.content}
                </p>
              )}
            </div>

            <div className="pt-3 border-t border-slate-100 flex flex-wrap items-center justify-end gap-2.5">
              <button
                type="button"
                onClick={() => handleSaveBroadcast("DRAFT")}
                disabled={broadcastSubmitting}
                className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors disabled:opacity-50"
              >
                <Save className="w-4 h-4 text-slate-500" />
                <span>Lưu nháp</span>
              </button>
              <button
                type="button"
                onClick={handleRequestSendBroadcast}
                disabled={broadcastSubmitting}
                className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta transition-all disabled:opacity-50"
              >
                <Send className="w-4 h-4" />
                <span>Phát thông báo</span>
              </button>
            </div>
          </div>
        </div>

        {/* CỘT PHẢI (7 cols): LỊCH SỬ THÔNG BÁO ĐÃ PHÁT & BẢN NHÁP */}
        <div className="lg:col-span-7 bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
          <div className="px-6 py-4 border-b border-slate-200/80 bg-[#F1F5F9] flex items-center justify-between">
            <h2 className="text-[15px] font-bold text-slate-900">
              Lịch sử thông báo diện rộng
            </h2>
            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200 tabular-nums">
              {broadcasts.length} thông báo
            </span>
          </div>

          {broadcastLoading ? (
            <div className="p-6 space-y-3 animate-pulse">
              {[1, 2, 3].map((i) => (
                <div key={i} className="h-20 rounded-xl bg-slate-100" />
              ))}
            </div>
          ) : broadcasts.length === 0 ? (
            <div className="p-14 text-center space-y-2 text-slate-400">
              <Bell className="w-9 h-9 mx-auto text-slate-300" />
              <p className="text-sm font-semibold text-slate-700">
                Chưa có thông báo nào được tạo
              </p>
              <p className="text-xs text-slate-500">
                Soạn thông báo ở khung bên trái để gửi tới toàn thể sinh viên.
              </p>
            </div>
          ) : (
            <div className="divide-y divide-slate-100">
              {broadcasts.map((item) => {
                const isSent = item.status === "SENT";
                return (
                  <div
                    key={item.id}
                    className="p-5 hover:bg-slate-50/70 transition-colors flex flex-col sm:flex-row sm:items-start justify-between gap-4"
                  >
                    <div className="space-y-1.5 min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span
                          className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
                            isSent
                              ? "bg-emerald-50 text-emerald-700 border-emerald-200"
                              : "bg-amber-50 text-amber-700 border-amber-200"
                          }`}
                        >
                          {isSent ? "Đã phát" : "Bản nháp"}
                        </span>
                        <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-blue-50 text-blue-700 border border-blue-200/80">
                          <Users className="w-3.5 h-3.5" />
                          Toàn trường
                        </span>
                        {item.topic && (
                          <span className="px-2.5 py-0.5 rounded-full text-xs font-medium bg-slate-100 text-slate-700">
                            {formatBroadcastTopic(item.topic)}
                          </span>
                        )}
                      </div>
                      <h3 className="text-[15px] font-bold text-slate-900">
                        {item.title}
                      </h3>
                      <p className="text-sm text-slate-600 leading-relaxed line-clamp-2">
                        {item.content}
                      </p>
                      <p className="text-xs text-slate-500 tabular-nums">
                        {isSent ? "Phát lúc: " : "Cập nhật: "}
                        {formatDateTime(item.sentAt || item.createdAt)}
                      </p>
                    </div>

                    {!isSent && (
                      <button
                        type="button"
                        onClick={() => handleEditDraft(item)}
                        className="h-9 inline-flex items-center gap-1.5 px-3.5 text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 rounded-xl shrink-0"
                      >
                        <Edit3 className="w-3.5 h-3.5" />
                        <span>Sửa nháp</span>
                      </button>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>

      {/* MODAL XÁC NHẬN PHÁT THÔNG BÁO TOÀN TRƯỜNG */}
      {confirmSendOpen &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            onClick={(e) => {
              if (e.target === e.currentTarget && !broadcastSubmitting) {
                setConfirmSendOpen(false);
              }
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-md w-full overflow-hidden">
              <div className="p-6 flex items-start gap-4">
                <div className="w-11 h-11 rounded-xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center shrink-0">
                  <Send className="w-5 h-5" />
                </div>
                <div className="space-y-1.5">
                  <h3 className="text-base font-bold text-slate-900">
                    Xác nhận phát thông báo toàn trường
                  </h3>
                  <p className="text-sm text-slate-600 leading-relaxed">
                    Thông báo{" "}
                    <strong className="text-slate-900">“{broadcastForm.title.trim()}”</strong>{" "}
                    sẽ được gửi ngay lập tức tới <strong>toàn bộ sinh viên</strong>. Bạn có chắc muốn tiếp tục?
                  </p>
                </div>
              </div>
              <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={() => setConfirmSendOpen(false)}
                  disabled={broadcastSubmitting}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
                >
                  Hủy
                </button>
                <button
                  type="button"
                  onClick={() => handleSaveBroadcast("SENT")}
                  disabled={broadcastSubmitting}
                  className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta disabled:opacity-50"
                >
                  {broadcastSubmitting ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin" />
                      <span>Đang phát...</span>
                    </>
                  ) : (
                    <span>Xác nhận phát ngay</span>
                  )}
                </button>
              </div>
            </div>
          </div>,
          document.body
        )}
    </div>
  );
}
