import { useCallback, useRef, useState } from "react";
import { createPortal } from "react-dom";
import {
  ArrowRight,
  Bell,
  Check,
  CheckCheck,
  ChevronRight,
  Clock,
  X,
} from "lucide-react";
import { Link, useNavigate } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { notificationApi } from "../../api/notificationApi";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import { appointmentError } from "../../utils/appointments";
import { formatVietnamNotificationTime } from "../../utils/dateTime";
import {
  emitNotificationsUpdated,
  getNotificationQuickAction,
  getNotificationVisual,
  NOTIFICATION_FILTER_TYPES,
} from "../../utils/notificationVisual";

const BROADCAST_TYPES = new Set([
  "BROADCAST",
  "MEDICAL_NOTICE",
  "BLOOD_DONATION",
  "EPIDEMIC_ALERT",
  "CAMPUS_CHECKUP",
  "HEALTH_CHECKUP",
  "VACCINATION",
  "HEALTH_INSURANCE",
  "GENERAL",
  "SYSTEM",
]);

function getAllowedFilterKeys(role) {
  if (role === "SINH_VIEN") {
    return ["APPOINTMENT_REMINDER", "BROADCAST", "COUNSELING_RESULT"];
  }
  if (role === "NHAN_VIEN_Y_TE") {
    return ["APPOINTMENT_REMINDER", "BROADCAST", "HANDBOOK_REVIEW"];
  }
  return ["APPOINTMENT_REMINDER", "BROADCAST", "COUNSELING_RESULT", "HANDBOOK_REVIEW"];
}

function matchesNotificationTypeFilter(item, selectedType) {
  if (!selectedType) return true;
  const rawType = String(item?.type || "").trim().toUpperCase();
  const rawTopic = String(item?.topic || "").trim().toUpperCase();
  const visual = getNotificationVisual(item);

  if (selectedType === "BROADCAST") {
    return (
      BROADCAST_TYPES.has(rawType) ||
      BROADCAST_TYPES.has(rawTopic) ||
      visual.category === "BROADCAST"
    );
  }
  return rawType === selectedType || visual.category === selectedType;
}

export default function NotificationsPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const isStudent = user?.role === "SINH_VIEN";

  const [status, setStatus] = useState("ALL");
  const [type, setType] = useState("");
  const [selected, setSelected] = useState(null);
  const [actionError, setActionError] = useState("");
  const [busy, setBusy] = useState(false);
  const saving = useRef(false);

  const request = useCallback(
    (signal) => notificationApi.getNotifications({}, signal),
    []
  );
  const { data, loading, error, reload } = useAppointmentQuery(request);
  const allowedFilterKeys = getAllowedFilterKeys(user?.role);
  const allItems = (data.items || []).filter((item) =>
    matchesNotificationTypeFilter(item, type)
  );
  const unread = allItems.filter((item) => !item.isRead);
  const read = allItems.filter((item) => item.isRead);
  const filters = [
    ["ALL", "Tất cả", allItems],
    ["UNREAD", "Chưa đọc", unread],
    ["READ", "Đã đọc", read],
  ];
  const items = filters.find(([value]) => value === status)[2];

  async function mark(item) {
    if (saving.current || item?.isRead) return;
    saving.current = true;
    setBusy(true);
    setActionError("");
    try {
      if (item) await notificationApi.markAsRead(item.id);
      else await notificationApi.markAllAsRead();
      emitNotificationsUpdated();
      reload();
    } catch (cause) {
      setActionError(
        appointmentError(cause, "Không cập nhật được trạng thái thông báo.")
      );
    } finally {
      saving.current = false;
      setBusy(false);
    }
  }

  const selectedVisual = selected ? getNotificationVisual(selected) : null;
  const SelectedIcon = selectedVisual?.Icon || Bell;
  const quickAction = selected
    ? getNotificationQuickAction(selected, user?.role)
    : null;
  const QuickActionIcon = quickAction?.Icon || ArrowRight;

  return (
    <section
      className="w-full max-w-[1440px] mx-auto space-y-5"
      aria-labelledby="notice-title"
    >
      {/* PAGE HEADER */}
      <header className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1
            id="notice-title"
            className="text-2xl font-bold text-slate-900 tracking-tight"
          >
            Tất cả thông báo
          </h1>
          {!loading && !error && (
            <p className="text-xs sm:text-sm text-slate-500 mt-0.5 tabular-nums">
              {data.unreadCount ?? 0} thông báo chưa đọc
            </p>
          )}
        </div>

        <button
          type="button"
          disabled={busy || loading || !data.unreadCount}
          onClick={() => mark()}
          className="h-10 self-start sm:self-auto inline-flex items-center gap-1.5 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-200/90 hover:bg-slate-50 rounded-xl shadow-xs transition-colors disabled:opacity-45"
        >
          <CheckCheck className="w-4 h-4 text-blue-600" aria-hidden="true" />
          <span>Đánh dấu đọc tất cả</span>
        </button>
      </header>

      {/* FILTER BAR */}
      <div className="bg-white rounded-2xl border border-slate-200/90 p-4 shadow-card flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Trạng thái">
          {filters.map(([value, label, entries]) => {
            const active = status === value;
            return (
              <button
                key={value}
                type="button"
                aria-pressed={active}
                onClick={() => setStatus(value)}
                className={`h-9 px-3.5 rounded-xl text-xs font-semibold transition-all inline-flex items-center gap-1.5 ${
                  active
                    ? "bg-blue-600 text-white shadow-sm"
                    : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                }`}
              >
                <span>{label}</span>
                {!loading && !error && (
                  <span
                    className={`px-1.5 py-0.2 rounded-md text-xs tabular-nums ${
                      active ? "bg-white/20 text-white" : "bg-slate-200/70 text-slate-600"
                    }`}
                  >
                    {entries.length}
                  </span>
                )}
              </button>
            );
          })}
        </div>

        <select
          aria-label="Loại thông báo"
          value={type}
          onChange={(e) => setType(e.target.value)}
          className="h-9 px-3 text-sm bg-white border border-slate-200 rounded-xl text-slate-700 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
        >
          <option value="">Loại thông báo: Tất cả</option>
          {allowedFilterKeys.map((key) => (
            <option key={key} value={key}>
              {NOTIFICATION_FILTER_TYPES[key]}
            </option>
          ))}
        </select>
      </div>

      {!selected && actionError && (
        <div
          role="alert"
          className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-sm text-rose-700 font-medium"
        >
          {actionError}
        </div>
      )}

      {/* LIST CARD */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
        {loading ? (
          <div className="p-6 space-y-3 animate-pulse" role="status">
            {[1, 2, 3, 4].map((i) => (
              <div key={i} className="h-18 rounded-xl bg-slate-100" />
            ))}
          </div>
        ) : error ? (
          <div className="p-12 text-center space-y-3">
            <p role="alert" className="text-sm font-semibold text-rose-700">
              {error}
            </p>
            <button
              type="button"
              onClick={reload}
              className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
            >
              Thử lại
            </button>
          </div>
        ) : items.length ? (
          <ul className="divide-y divide-slate-100">
            {items.map((item) => {
              const visual = getNotificationVisual(item);
              const Icon = visual.Icon;
              const timestamp = formatVietnamNotificationTime(item.createdAt);
              const showAppointments = visual.isAppointment && isStudent;

              return (
                <li
                  key={item.id}
                  className={`flex items-center gap-2 transition-colors ${
                    item.isRead
                      ? "bg-white hover:bg-slate-50/90"
                      : "bg-blue-50/45 hover:bg-blue-50/75"
                  }`}
                >
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => {
                      setActionError("");
                      setSelected({ ...item, isRead: true });
                      void mark(item);
                    }}
                    className="flex-1 min-w-0 px-5 py-4 text-left flex items-start gap-3.5"
                  >
                    <span
                      className={`w-9 h-9 rounded-xl border flex items-center justify-center shrink-0 mt-0.5 ${visual.boxClass}`}
                    >
                      <Icon className="w-4 h-4" aria-hidden="true" />
                    </span>

                    <div className="min-w-0 flex-1 space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span
                          className={`text-[15px] leading-snug ${
                            item.isRead
                              ? "font-semibold text-slate-800"
                              : "font-bold text-slate-900"
                          }`}
                        >
                          {item.title}
                        </span>
                        <span
                          className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border whitespace-nowrap ${visual.badgeClass}`}
                        >
                          {visual.label}
                        </span>
                      </div>

                      {item.content && (
                        <p className="text-sm text-slate-600 line-clamp-2 leading-relaxed">
                          {item.content}
                        </p>
                      )}
                    </div>

                    <div className="flex items-center gap-2.5 shrink-0 self-center">
                      {!item.isRead && (
                        <span
                          className="w-2.5 h-2.5 rounded-full bg-blue-600 shrink-0"
                          aria-label="Chưa đọc"
                        />
                      )}
                      {timestamp && (
                        <time
                          dateTime={item.createdAt}
                          title={timestamp.full}
                          className="text-xs font-medium text-slate-500 tabular-nums whitespace-nowrap hidden sm:inline"
                        >
                          {timestamp.label}
                        </time>
                      )}
                      <ChevronRight
                        className="w-4 h-4 text-slate-400 shrink-0"
                        aria-hidden="true"
                      />
                    </div>
                  </button>

                  <div className="pr-4 flex items-center gap-1.5 shrink-0">
                    {!item.isRead && (
                      <button
                        type="button"
                        disabled={busy}
                        aria-label="Đánh dấu đã đọc"
                        title="Đánh dấu đã đọc"
                        onClick={() => void mark(item)}
                        className="w-9 h-9 rounded-xl border border-slate-200 bg-white hover:bg-blue-50 hover:border-blue-300 text-slate-600 hover:text-blue-600 flex items-center justify-center transition-colors"
                      >
                        <Check className="w-4 h-4" aria-hidden="true" />
                      </button>
                    )}
                    {showAppointments && (
                      <Link
                        to="/lich-hen-cua-toi"
                        aria-label="Lịch hẹn của tôi"
                        title="Lịch hẹn của tôi"
                        className="w-9 h-9 rounded-xl border border-blue-200 bg-blue-50 hover:bg-blue-100 text-blue-600 flex items-center justify-center transition-colors"
                      >
                        <ArrowRight className="w-4 h-4" aria-hidden="true" />
                      </Link>
                    )}
                  </div>
                </li>
              );
            })}
          </ul>
        ) : (
          <div role="status" className="p-14 text-center space-y-2 text-slate-400">
            <Bell className="w-9 h-9 mx-auto text-slate-300" aria-hidden="true" />
            <p className="text-sm font-semibold text-slate-700">
              Bạn không có thông báo nào trong mục này
            </p>
          </div>
        )}
      </div>

      {/* MODAL CHI TIẾT THÔNG BÁO (Đồng bộ 100% với NotificationBellDropdown) */}
      {selected &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            aria-labelledby="notice-detail-modal-title"
            onClick={(e) => {
              if (e.target === e.currentTarget) setSelected(null);
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-lg w-full overflow-hidden flex flex-col">
              {/* Header Modal */}
              <div className="px-6 py-4 bg-gradient-to-r from-sky-50 via-blue-50/90 to-indigo-50/80 border-b border-blue-200/80 flex items-start justify-between gap-3">
                <div className="flex items-start gap-3 min-w-0">
                  <div
                    className={`w-9 h-9 rounded-xl border shadow-xs flex items-center justify-center shrink-0 mt-0.5 ${
                      selectedVisual?.boxClass || "bg-white text-blue-600 border-blue-200/80"
                    }`}
                  >
                    <SelectedIcon className="w-4 h-4" aria-hidden="true" />
                  </div>
                  <div className="space-y-1.5 min-w-0">
                    {selectedVisual && (
                      <span
                        className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border ${selectedVisual.badgeClass}`}
                      >
                        {selectedVisual.label}
                      </span>
                    )}
                    <h3
                      id="notice-detail-modal-title"
                      className="text-base font-bold text-slate-900 leading-snug"
                    >
                      {selected.title || "Chi tiết thông báo"}
                    </h3>
                    {selected.createdAt && (
                      <p className="text-xs text-slate-500 flex items-center gap-1.5 tabular-nums">
                        <Clock className="w-3.5 h-3.5 text-slate-400" />
                        <span>{formatVietnamNotificationTime(selected.createdAt)?.full}</span>
                      </p>
                    )}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setSelected(null)}
                  className="w-9 h-9 text-slate-500 hover:text-slate-800 hover:bg-blue-100/70 rounded-lg flex items-center justify-center transition-colors shrink-0"
                  aria-label="Đóng"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>

              {/* Body Modal */}
              <div className="p-6 max-h-[60vh] overflow-y-auto space-y-3">
                <p className="text-sm text-slate-700 leading-relaxed whitespace-pre-line">
                  {selected.content || "Không có nội dung chi tiết."}
                </p>
                {actionError && (
                  <div
                    role="alert"
                    className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-center justify-between gap-2"
                  >
                    <span>{actionError}</span>
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() => mark(selected)}
                      className="px-2.5 py-1 rounded-lg bg-white border border-rose-200 font-semibold hover:bg-rose-100 shrink-0"
                    >
                      Thử lại
                    </button>
                  </div>
                )}
              </div>

              {/* Footer Modal */}
              <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={() => setSelected(null)}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors"
                >
                  Đóng
                </button>
                {quickAction && (
                  <button
                    type="button"
                    onClick={() => {
                      setSelected(null);
                      navigate(quickAction.to);
                    }}
                    className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl transition-all duration-200 shadow-cta"
                  >
                    <QuickActionIcon className="w-4 h-4" />
                    <span>{quickAction.label}</span>
                  </button>
                )}
              </div>
            </div>
          </div>,
          document.body
        )}
    </section>
  );
}
