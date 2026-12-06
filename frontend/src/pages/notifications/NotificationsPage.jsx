import { useCallback, useRef, useState } from "react";
import { ArrowRight, Bell, CalendarDays, Check, CheckCheck, ChevronRight, Megaphone } from "lucide-react";
import { Link } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { notificationApi } from "../../api/notificationApi";
import Modal from "../../components/Modal";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import { appointmentError } from "../../utils/appointments";
import "./NotificationsPage.css";

const types = { APPOINTMENT_REMINDER: "Nhắc lịch hẹn", MEDICAL_NOTICE: "Thông báo từ nhà trường" };
const icons = { APPOINTMENT_REMINDER: CalendarDays, MEDICAL_NOTICE: Megaphone };
const timeZone = "Asia/Ho_Chi_Minh";
const day = new Intl.DateTimeFormat("vi-VN", { day: "2-digit", month: "2-digit", year: "numeric", timeZone });
const clock = new Intl.DateTimeFormat("vi-VN", { hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone });

function notificationTime(value) {
  const time = Date.parse(value);
  if (!Number.isFinite(time)) return null;
  const date = day.format(time);
  const hour = clock.format(time);
  const full = `${hour} · ${date}`;
  return { full, label: date === day.format(Date.now()) ? `Hôm nay, ${hour}` : full };
}

export default function NotificationsPage() {
  const { user } = useAuth();
  const [status, setStatus] = useState("ALL");
  const [type, setType] = useState("");
  const [selected, setSelected] = useState(null);
  const [actionError, setActionError] = useState("");
  const [busy, setBusy] = useState(false);
  const saving = useRef(false);
  const request = useCallback((signal) => notificationApi.getNotifications({ type }, signal), [type]);
  const { data, loading, error, reload } = useAppointmentQuery(request);
  const allItems = data.items || [];
  const unread = allItems.filter((item) => !item.isRead);
  const read = allItems.filter((item) => item.isRead);
  const filters = [["ALL", "Tất cả", allItems], ["UNREAD", "Chưa đọc", unread], ["READ", "Đã đọc", read]];
  const items = filters.find(([value]) => value === status)[2];

  async function mark(item) {
    if (saving.current || item?.isRead) return;
    saving.current = true;
    setBusy(true);
    setActionError("");
    try {
      if (item) await notificationApi.markAsRead(item.id);
      else await notificationApi.markAllAsRead();
      reload();
    } catch (cause) {
      setActionError(appointmentError(cause, "Không cập nhật được trạng thái thông báo."));
    } finally {
      saving.current = false;
      setBusy(false);
    }
  }

  return <section className="notice-page" aria-labelledby="notice-title">
    <header className="notice-heading">
      <div><h1 id="notice-title">Tất cả thông báo</h1>
        {!loading && !error && <p>{data.unreadCount ?? 0} thông báo chưa đọc</p>}
      </div>
      <button className="button secondary notice-mark-all" type="button" disabled={busy || loading || !data.unreadCount}
        onClick={() => mark()}><CheckCheck size={17} aria-hidden="true" />Đánh dấu đọc tất cả</button>
    </header>
    <div className="notice-filters">
      <div className="notice-segments" role="group" aria-label="Trạng thái">
        {filters.map(([value, label, entries]) => <button key={value} type="button"
          aria-pressed={status === value} onClick={() => setStatus(value)}>
          {label}{!loading && !error && <span> ({entries.length})</span>}
        </button>)}
      </div>
      <select className="notice-type" aria-label="Loại thông báo" value={type} onChange={(e) => setType(e.target.value)}>
        <option value="">Loại thông báo: Tất cả</option>
        {Object.entries(types).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
    </div>
    {!selected && actionError && <p className="feedback feedback-error" role="alert">{actionError}</p>}
    {loading ? <p role="status">Đang tải thông báo…</p> : error ? <div className="notice-state">
      <p role="alert">{error}</p><button className="button secondary" type="button" onClick={reload}>Thử lại</button>
    </div> : items.length ? <ul className="notice-list">
      {items.map((item) => {
        const Icon = icons[item.type] || Bell;
        const timestamp = notificationTime(item.createdAt);
        const showAppointments = item.type === "APPOINTMENT_REMINDER" && user?.role === "SINH_VIEN";
        return <li key={item.id} className="notice-item" data-unread={!item.isRead}>
          <button type="button" className="notice-row" disabled={busy}
            onClick={() => { setActionError(""); setSelected(item); void mark(item); }}>
            <span className="notice-icon" data-type={item.type}><Icon size={20} aria-hidden="true" /></span>
            <span className="notice-row-copy">
              <span className="notice-row-title">
                <strong>{item.title}</strong>
                <span className="notice-badge" data-type={item.type}>{types[item.type] || item.topic || "Thông báo"}</span>
              </span>
              {item.content && <span className="notice-preview">{item.content}</span>}
            </span>
            <span className="notice-row-meta">
              {!item.isRead && <span className="notice-unread" aria-label="Chưa đọc" role="img" />}
              {timestamp && <time dateTime={item.createdAt} title={timestamp.full}>{timestamp.label}</time>}
              <ChevronRight className="notice-chevron" size={16} aria-hidden="true" />
            </span>
          </button>
          {!item.isRead && <button type="button" className="notice-quick" disabled={busy}
            aria-label="Đánh dấu đã đọc" title="Đánh dấu đã đọc" onClick={() => void mark(item)}>
            <Check size={18} aria-hidden="true" />
          </button>}
          {showAppointments && <Link className="notice-quick" to="/lich-hen-cua-toi"
            aria-label="Lịch hẹn của tôi" title="Lịch hẹn của tôi"><ArrowRight size={18} aria-hidden="true" /></Link>}
        </li>;
      })}
    </ul> : <div role="status" className="notice-state notice-empty">
      <span className="notice-icon"><Bell size={20} aria-hidden="true" /></span>
      <p>Bạn không có thông báo nào trong mục này</p>
    </div>}
    {selected && <Modal isOpen title={selected.title} onClose={() => setSelected(null)} description={notificationTime(selected.createdAt)?.full}>
      <p className="notice-content">{selected.content}</p>
      {actionError && <p role="alert" className="feedback feedback-error">{actionError}</p>}
      {actionError && <button className="button secondary" type="button" disabled={busy} onClick={() => mark(selected)}>Thử đánh dấu lại</button>}
    </Modal>}
  </section>;
}
