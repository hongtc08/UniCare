import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Bell, CheckCheck, Clock, ArrowRight } from "lucide-react";
import { notificationApi } from "../../api/notificationApi";

function formatRelativeTime(dateStr) {
  if (!dateStr) return "";
  const d = new Date(dateStr);
  if (Number.isNaN(d.getTime())) return "";
  const diffMin = Math.floor((Date.now() - d.getTime()) / 60000);
  if (diffMin < 1) return "Vừa xong";
  if (diffMin < 60) return `${diffMin} phút trước`;
  const diffHours = Math.floor(diffMin / 60);
  if (diffHours < 24) return `${diffHours} giờ trước`;
  return d.toLocaleDateString("vi-VN");
}

/**
 * Dropdown Chuông thông báo trên Header (UC-02.A).
 * Xử lý êm khi API /notifications chưa sẵn sàng trên BE.
 */
export default function NotificationBellDropdown({ isOpen, onToggle, onClose }) {
  const navigate = useNavigate();
  const [items, setItems] = useState([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [markingAll, setMarkingAll] = useState(false);

  useEffect(() => {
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
  }, [isOpen]);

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

  return (
    <div className="relative">
      <button
        type="button"
        className="icon-button relative"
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
          className="header-popover notification-popover w-80 sm:w-96 p-0! text-left! overflow-hidden"
          aria-label="Danh sách thông báo"
        >
          {/* Header popover */}
          <div className="px-4 py-3 border-b border-slate-100 bg-slate-50/70 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <h2 className="text-sm font-bold text-slate-800 m-0!">Thông báo</h2>
              {unreadCount > 0 && (
                <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-rose-100 text-rose-700">
                  {unreadCount} mới
                </span>
              )}
            </div>
            {unreadCount > 0 && (
              <button
                type="button"
                onClick={handleMarkAllAsRead}
                disabled={markingAll}
                className="inline-flex items-center gap-1 text-[11px] font-semibold text-blue-600 hover:text-blue-700 disabled:opacity-50"
              >
                <CheckCheck className="w-3.5 h-3.5" />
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
              items.slice(0, 10).map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => handleMarkAsRead(item)}
                  className={`w-full text-left px-4 py-3 transition-colors flex items-start gap-2.5 ${
                    item.isRead
                      ? "bg-white hover:bg-slate-50"
                      : "bg-blue-50/50 hover:bg-blue-50"
                  }`}
                >
                  <span
                    className={`w-2 h-2 rounded-full mt-1.5 shrink-0 ${
                      item.isRead ? "bg-slate-200" : "bg-blue-600"
                    }`}
                  />
                  <div className="min-w-0 flex-1 space-y-0.5">
                    <p
                      className={`text-xs line-clamp-1 ${
                        item.isRead
                          ? "font-medium text-slate-700"
                          : "font-bold text-slate-900"
                      }`}
                    >
                      {item.title}
                    </p>
                    <p className="text-[11px] text-slate-500 line-clamp-2 leading-relaxed">
                      {item.content}
                    </p>
                    {item.createdAt && (
                      <p className="text-[10px] text-slate-400 flex items-center gap-1 pt-0.5">
                        <Clock className="w-3 h-3" />
                        <span>{formatRelativeTime(item.createdAt)}</span>
                      </p>
                    )}
                  </div>
                </button>
              ))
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
    </div>
  );
}
