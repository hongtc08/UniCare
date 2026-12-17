import { ArrowLeft, ArrowRight, CalendarDays, ShieldCheck } from "lucide-react";
import { formatDay, timeLabel } from "../../utils/appointments";
import "./BookingSummary.css";

export default function BookingSummary({ step, date, doctor, selected, ready, busy, unavailable, canContinue, onNext, onBack }) {
  const name = (selected?.doctorName || doctor?.name)?.replace(/^(?:BS\.?|Bác sĩ)\s+/i, "");
  const initials = name?.replace(/^(BS\.|CV\.)\s*/i, "").split(/\s+/).filter(Boolean).slice(-2).map((part) => part[0]).join("");
  return <aside className="booking-panel booking-summary">
    <header className="booking-summary-heading"><h3>Chi tiết lịch tư vấn</h3><p>{formatDay(date, { weekday: "long" })}</p></header>
    {name ? <div className="summary-doctor"><span className="summary-doctor-avatar" aria-hidden="true">{initials}</span><div><strong>{name}</strong><small>Chuyên gia tâm lý</small></div></div> : step > 0 ? <p className="summary-doctor-placeholder">Chọn chuyên gia tâm lý để xem chi tiết lịch tư vấn.</p> : null}
    {selected && <p className="summary-selected-slot" role="status">{timeLabel(selected.startTime)} – {timeLabel(selected.endTime)} · {selected.room || "Trạm y tế"}</p>}
    {step === 2 && <div className="summary-final-details"><span>Dịch vụ: Tư vấn tâm lý</span>{unavailable && <p role="alert" className="feedback feedback-error">{unavailable}. Hãy quay lại để chọn ca tư vấn.</p>}</div>}
    <div className="booking-summary-actions">
      {step < 2 ? <button key="next-step" type="button" className="button primary" disabled={!canContinue} onClick={(event) => { event.preventDefault(); onNext(); }}>Tiếp tục <ArrowRight size={16} /></button> : <button key="confirm-booking" type="submit" form="confirm-booking" className="button primary" disabled={busy || !ready || Boolean(unavailable)}><CalendarDays size={18} />{busy ? "Đang đặt lịch…" : "Xác nhận lịch tư vấn"}</button>}
      {step > 0 && <button type="button" className="button secondary" disabled={busy} onClick={onBack}><ArrowLeft size={15} />Quay lại</button>}
    </div>
    <p className="booking-privacy"><ShieldCheck size={17} aria-hidden="true" />Thông tin sức khỏe của bạn được bảo mật an toàn.</p>
  </aside>;
}
