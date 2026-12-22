import { useCallback, useEffect, useState } from "react";
import { createPortal } from "react-dom";
import { useNavigate } from "react-router-dom";
import { Bell, CheckCheck, Clock, ArrowRight, X } from "lucide-react";
import { notificationApi } from "../../api/notificationApi";
import { useAuth } from "../../hooks/useAuth";
import {
  formatVietnamDateTime,
  formatVietnamRelativeTime,
} from "../../utils/dateTime";
import {
  getNotificationQuickAction,
  getNotificationVisual,
  NOTIFICATIONS_UPDATED_EVENT,
} from "../../utils/notificationVisual";

const POLL_INTERVAL_MS = 45000;

/**
 * Dropdown Chuông thông báo trên Header (UC-02).
 * Bấm vào thông báo sẽ đánh dấu đã đọc và mở Modal chi tiết thông báo tại chỗ.
 */
export default function NotificationBellDropdown({ isOpen, onToggle, onClose }) {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [items, setItems] = useState([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [markingAll, setMarkingAll] = useState(false);
  const [selectedNotification, setSelectedNotification] = useState(null);

  const fetchNotifications = useCallback(() => {
    if (!user) return Promise.resolve();
    return notificationApi
      .getNotifications({ unreadOnly: false })
      .then((res) => {
        setItems(res.items || []);
        setUnreadCount(Number(res.unreadCount ?? 0));
      })
      .catch(() => {
        // Giữ nguyên trạng thái hiện tại nếu lỗi mạng tạm thời khi polling
      });
  }, [user]);

  useEffect(() => {
    if (!user) return undefined;
    let active = true;

    notificationApi
      .getNotifications({ unreadOnly: false })
      .then((res) => {
        if (!active) return;
        setItems(res.items || []);
        setUnreadCount(Number(res.unreadCount ?? 0));
      })
      .catch(() => {
        if (!active) return;
        setItems([]);
        setUnreadCount(0);
      });

    return () => {
      active = false;
    };
  }, [isOpen, user]);

  // Polling tự động mỗi 45 giây & lắng nghe sự kiện đồng bộ từ trang /notifications (Vấn đề 16)
  useEffect(() => {
    if (!user) return undefined;

    const timerId = window.setInterval(() => {
      void fetchNotifications();
    }, POLL_INTERVAL_MS);

    const handleSync = () => {
      void fetchNotifications();
    };

    window.addEventListener(NOTIFICATIONS_UPDATED_EVENT, handleSync);
    return () => {
      window.clearInterval(timerId);
      window.removeEventListener(NOTIFICATIONS_UPDATED_EVENT, handleSync);
    };
  }, [user, fetchNotifications]);

  const handleMarkAsRead = async (item) => {
    if (!item || item.isRead) return;
    setItems((prev) =>
      prev.map((n) => (n.id === item.id ? { ...n, isRead: true } : n))
    );
    setUnreadCount((prev) => Math.max(0, prev - 1));
    try {
      await notificationApi.markAsRead(item.id);
    } catch {
      // Bỏ qua êm nếu API chưa sẵn sàng
    }
  };

  const handleMarkAllAsRead = async () => {
    if (markingAll || unreadCount === 0) return;
    setMarkingAll(true);
    setItems((prev) => prev.map((n) => ({ ...n, isRead: true })));
    setUnreadCount(0);
    try {
      await notificationApi.markAllAsRead();
    } catch {
      // Bỏ qua êm nếu API chưa sẵn sàng
    } finally {
      setMarkingAll(false);
    }
  };

  const handleViewAll = () => {
    onClose?.();
    navigate("/notifications");
  };

  const handleOpenNotification = (item) => {
    handleMarkAsRead(item);
    setSelectedNotification({ ...item, isRead: true });
    onClose?.();
  };

  const selectedVisual = selectedNotification
    ? getNotificationVisual(selectedNotification)
    : null;
  const SelectedIcon = selectedVisual?.Icon || Bell;
  const quickAction = selectedNotification
    ? getNotificationQuickAction(selectedNotification, user?.role)
    : null;
  const QuickActionIcon = quickAction?.Icon || ArrowRight;

  return (
    <div className="relative">
      <button
        type="button"
        className={`w-10 h-10 rounded-xl border border-transparent transition-colors flex items-center justify-center relative ${
          isOpen
            ? "bg-blue-50 text-blue-600"
            : "bg-transparent text-slate-600 hover:bg-slate-100/80 hover:text-blue-600"
        }`}
        aria-label="Thông báo"
        aria-expanded={isOpen}
        onClick={onToggle}
      >
        <Bell size={20} />
        {unreadCount > 0 && (
          <span
            className="absolute -top-0.5 -right-0.5 min-w-[18px] h-[18px] px-1 rounded-full bg-rose-600 text-white text-[10px] font-bold flex items-center justify-center leading-none shadow-xs"
            aria-label={`${unreadCount} thông báo chưa đọc`}
          >
            {unreadCount > 99 ? "99+" : unreadCount}
          </span>
        )}
      </button>

      {isOpen && (
        <section
          className="absolute right-0 top-full mt-2 z-50 w-[380px] sm:w-[400px] max-w-[calc(100vw-24px)] rounded-2xl bg-white border border-slate-200 shadow-xl overflow-hidden p-0 text-left"
          aria-label="Danh sách thông báo"
        >
          {/* Header popover */}
          <div className="px-4 py-3.5 border-b border-slate-100 bg-slate-50/70 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2 shrink-0">
              <h2 className="text-sm font-bold text-slate-900 m-0 whitespace-nowrap">
                Thông báo
              </h2>
              {unreadCount > 0 && (
                <span className="px-2 py-0.5 rounded-full text-xs font-semibold bg-rose-50 text-rose-600 border border-rose-200/80 whitespace-nowrap shrink-0 tabular-nums">
                  {unreadCount} mới
                </span>
              )}
            </div>
            {unreadCount > 0 && (
              <button
                type="button"
                onClick={handleMarkAllAsRead}
                disabled={markingAll}
                className="inline-flex items-center gap-1 text-xs font-medium text-blue-600 hover:text-blue-700 hover:underline disabled:opacity-50 whitespace-nowrap shrink-0"
              >
                <CheckCheck className="w-3.5 h-3.5 shrink-0" />
                <span>Đánh dấu tất cả đã đọc</span>
              </button>
            )}
          </div>

          {/* Body danh sách */}
          <div className="max-h-80 overflow-y-auto divide-y divide-slate-100">
            {items.length === 0 ? (
              <div className="py-10 px-4 text-center space-y-1.5">
                <Bell className="w-7 h-7 mx-auto text-slate-300" />
                <p className="text-xs font-semibold text-slate-600 m-0!">
                  Chưa có thông báo mới.
                </p>
                <p className="text-[11px] text-slate-400 m-0!">
                  Nhắc lịch tư vấn và thông báo từ Phòng CTSV sẽ hiển thị tại đây.
                </p>
              </div>
            ) : (
              items.slice(0, 10).map((item) => {
                const visual = getNotificationVisual(item);
                const ItemIcon = visual.Icon;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => handleOpenNotification(item)}
                    className={`w-full text-left px-4 py-3.5 transition-colors flex items-start gap-3 ${
                      item.isRead
                        ? "bg-white hover:bg-slate-50"
                        : "bg-blue-50/55 hover:bg-blue-50"
                    }`}
                  >
                    <span
                      className={`w-9 h-9 rounded-xl border flex items-center justify-center shrink-0 mt-0.5 ${visual.boxClass}`}
                    >
                      <ItemIcon className="w-4 h-4" aria-hidden="true" />
                    </span>
                    <div className="min-w-0 flex-1 space-y-1">
                      <div className="flex items-start justify-between gap-2">
                        <p
                          className={`text-sm line-clamp-1 ${
                            item.isRead
                              ? "font-medium text-slate-700"
                              : "font-bold text-slate-900"
                          }`}
                        >
                          {item.title}
                        </p>
                        {!item.isRead && (
                          <span
                            className="w-2 h-2 rounded-full bg-blue-600 mt-1.5 shrink-0"
                            aria-label="Chưa đọc"
                          />
                        )}
                      </div>
                      <p className="text-xs text-slate-600 line-clamp-2 leading-relaxed">
                        {item.content}
                      </p>
                      {item.createdAt && (
                        <p className="text-xs text-slate-400 flex items-center gap-1 pt-0.5 tabular-nums">
                          <Clock className="w-3.5 h-3.5" />
                          <span>{formatVietnamRelativeTime(item.createdAt)}</span>
                        </p>
                      )}
                    </div>
                  </button>
                );
              })
            )}
          </div>

          {/* Footer xem tất cả */}
          <div className="px-4 py-2.5 border-t border-slate-100 bg-slate-50/60">
            <button
              type="button"
              onClick={handleViewAll}
              className="w-full inline-flex items-center justify-center gap-1.5 text-xs font-semibold text-blue-600 hover:text-blue-700 py-1"
            >
              <span>Xem tất cả thông báo</span>
              <ArrowRight className="w-3.5 h-3.5" />
            </button>
          </div>
        </section>
      )}

      {/* MODAL CHI TIẾT THÔNG BÁO (UC-02) */}
      {selectedNotification &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            aria-labelledby="notification-detail-title"
            onClick={(e) => {
              if (e.target === e.currentTarget) setSelectedNotification(null);
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-lg w-full overflow-hidden flex flex-col">
              {/* Header Modal */}
              <div className="px-6 py-4 bg-gradient-to-r from-sky-50 via-blue-50/90 to-indigo-50/80 border-b border-blue-200/80 flex items-start justify-between gap-3">
                <div className="flex items-start gap-3 min-w-0">
                  <div
                    className={`w-9 h-9 rounded-xl border shadow-xs flex items-center justify-center shrink-0 mt-0.5 ${
                      selectedVisual?.boxClass || "bg-white text-blue-600 border-blue-100"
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
                      id="notification-detail-title"
                      className="text-base font-bold text-slate-900 leading-snug"
                    >
                      {selectedNotification.title || "Chi tiết thông báo"}
                    </h3>
                    {selectedNotification.createdAt && (
                      <p className="text-xs text-slate-500 flex items-center gap-1.5 tabular-nums">
                        <Clock className="w-3.5 h-3.5 text-slate-400" />
                        <span>{formatVietnamDateTime(selectedNotification.createdAt, "")}</span>
                      </p>
                    )}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setSelectedNotification(null)}
                  className="w-9 h-9 text-slate-500 hover:text-slate-800 hover:bg-blue-100/70 rounded-lg flex items-center justify-center transition-colors shrink-0"
                  aria-label="Đóng"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>

              {/* Body Modal */}
              <div className="p-6 max-h-[60vh] overflow-y-auto">
                <p className="text-sm text-slate-700 leading-relaxed whitespace-pre-line">
                  {selectedNotification.content || "Không có nội dung chi tiết."}
                </p>
              </div>

              {/* Footer Modal */}
              <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={() => setSelectedNotification(null)}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors"
                >
                  Đóng
                </button>
                {quickAction && (
                  <button
                    type="button"
                    onClick={() => {
                      setSelectedNotification(null);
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
    </div>
  );
}
