import { useCallback, useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { ArrowRight, CalendarDays, Check, CheckCircle2, ShieldCheck } from "lucide-react";
import { mentalHealthApi } from "../../api/mentalHealthApi";
import { appointmentApi } from "../../api/appointmentApi";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import BookingCalendar from "../../components/appointments/BookingCalendar";
import BookingSummary from "../../components/appointments/BookingSummary";
import SlotPicker from "../../components/appointments/SlotPicker";
import DoctorFinder from "../../components/appointments/DoctorFinder";
import { appointmentError, filterBookingShifts, formatDay, monthRange, shouldSuggestDass21, slotUnavailableReason, timeLabel, todayInVietnam } from "../../utils/appointments";
import "./StudentAppointments.css";

const STEPS = ["Chọn ngày", "Chuyên gia & khung giờ", "Xác nhận lịch hẹn"];

export default function StudentBooking() {
  const [step, setStep] = useState(0);
  const [date, setDate] = useState(todayInVietnam);
  const [month, setMonth] = useState(() => todayInVietnam().slice(0, 7));
  const [doctorId, setDoctorId] = useState("");
  const [onlyAvailable, setOnlyAvailable] = useState(true);
  const [slotId, setSlotId] = useState(null);
  const [symptoms, setSymptoms] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [created, setCreated] = useState(null);
  const [now, setNow] = useState(() => new Date());
  const title = useRef(null);
  const submitting = useRef(false);
  const loadShifts = useCallback((signal) => appointmentApi.shifts({ ...monthRange(month), serviceType: "TU_VAN_TAM_LY" }, signal), [month]);
  const shifts = useAppointmentQuery(loadShifts);
  const appointments = useAppointmentQuery(appointmentApi.mine);
  const assessments = useAppointmentQuery(mentalHealthApi.dassHistory);
  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 30000);
    return () => clearInterval(timer);
  }, []);
  const filteredShifts = filterBookingShifts(shifts.data, { onlyAvailable }, appointments.data, now);
  const dayShifts = filteredShifts.filter((slot) => slot.shiftDate === date);
  const doctors = [...new Map(dayShifts.map((slot) => [String(slot.doctorId), { id: String(slot.doctorId), name: slot.doctorName?.replace(/^(?:BS\.?|Bác sĩ)\s+/i, "") || "Chuyên gia tâm lý", count: dayShifts.filter((item) => String(item.doctorId) === String(slot.doctorId) && !slotUnavailableReason(item, appointments.data, { now })).length }])).values()];
  const doctorSlots = shifts.data.filter((slot) => slot.shiftDate === date && String(slot.doctorId) === doctorId).sort((a, b) => a.startTime.localeCompare(b.startTime));
  const selected = doctorSlots.find((slot) => String(slot.id) === String(slotId));
  const unavailable = selected ? slotUnavailableReason(selected, appointments.data, { now }) : "Chưa chọn khung giờ";
  const dataReady = !shifts.loading && !shifts.error && !appointments.loading && !appointments.error;

  function changeDate(value) { setDate(value); setDoctorId(""); setSlotId(null); setError(""); }
  function goToStep(value) { setStep(value); setError(""); requestAnimationFrame(() => title.current?.focus()); }

  async function confirm(event) {
    event.preventDefault();
    if (submitting.current) return;
    if (!selected || unavailable || !dataReady) { setError("Khung giờ không còn khả dụng. Hãy quay lại bước 2 để chọn lại."); return; }
    submitting.current = true;
    setBusy(true); setError("");
    try {
      const result = await appointmentApi.create(selected.id, symptoms);
      setCreated(result);
    } catch (cause) {
      setError(appointmentError(cause, "Không đặt được lịch hẹn. Vui lòng thử lại."));
      shifts.reload(); appointments.reload();
    } finally { submitting.current = false; setBusy(false); }
  }

  if (created) return <div className="appointments-page"><section className="booking-success" role="status">
    <CheckCircle2 size={48} aria-hidden="true" /><h1>Đã đặt lịch hẹn</h1><p>Lịch tư vấn của bạn đã được xác nhận.</p>
    <strong className="confirmation-code">{created.appointmentCode || `#${created.id}`}</strong>
    <p>{formatDay(created.shiftDate || date)} · {timeLabel(created.startTime || selected?.startTime)} · {created.doctorName || selected?.doctorName}</p>
    <Link className="button primary" to="/lich-hen-cua-toi">Xem lịch hẹn của tôi <ArrowRight size={16} /></Link>
  </section></div>;

  return <div className="appointments-page">
    <header className="appointment-heading"><div><h1>Đặt lịch tư vấn</h1><p>Chọn khung giờ tư vấn 1–1 với chuyên gia tâm lý.</p></div><Link className="button secondary" to="/lich-hen-cua-toi"><CalendarDays size={16} />Lịch hẹn của tôi</Link></header>
    {!assessments.loading && !assessments.error && shouldSuggestDass21(assessments.data, now.getTime()) && <aside className="booking-assessment">
      <p>Bạn chưa làm sàng lọc DASS-21 gần đây. Làm bài đánh giá giúp chuyên gia tâm lý hiểu rõ hơn tình trạng của bạn.</p>
      <Link className="button secondary" to="/mental-health">Làm bài DASS-21</Link>
    </aside>}
    <ol className="booking-steps" aria-label="Tiến trình đặt lịch">
      {STEPS.map((label, index) => <li key={label} className={index === step ? "is-current" : index < step ? "is-complete" : ""} aria-current={step === index ? "step" : undefined}>
        <span className="step-number">{index < step ? <Check size={16} aria-hidden="true" /> : index + 1}</span><span>{label}</span>
      </li>)}
    </ol>
    <h2 className="booking-step-title" ref={title} tabIndex={-1}>{STEPS[step]}</h2>
    {error && <p role="alert" className="feedback feedback-error">{error}</p>}
    {appointments.error && <div role="alert" className="appointment-feedback"><p>{appointments.error}</p><button className="button secondary" onClick={appointments.reload}>Tải lại lịch hẹn</button></div>}
    <div className={`booking-layout booking-stage-${step}${step === 2 ? " is-review" : ""}`}>
      {step === 1 && <DoctorFinder
        onlyAvailable={onlyAvailable} onAvailabilityChange={(value) => { setOnlyAvailable(value); setDoctorId(""); setSlotId(null); setError(""); }}
        doctors={doctors} doctorId={doctorId} onDoctorChange={(value) => { setDoctorId(value); setSlotId(null); setError(""); }}
        loading={shifts.loading || appointments.loading} error={Boolean(shifts.error || appointments.error)}
      />}
      {step === 0 ? <div className="booking-panel calendar-panel">
        {shifts.loading && <p role="status" className="calendar-loading">Đang tải ca tư vấn…</p>}
        {shifts.error && <div role="alert" className="appointment-feedback"><p>{shifts.error}</p><button className="button secondary" onClick={shifts.reload}>Thử lại</button></div>}
        <BookingCalendar month={month} onMonthChange={(value) => { setMonth(value); changeDate(""); }} value={date} onChange={changeDate} shifts={filteredShifts} appointments={appointments.data} />
        {!shifts.loading && !shifts.error && date && !dayShifts.length && <p className="calendar-empty" role="status">Không có ca tư vấn phù hợp ngày {formatDay(date)}. Hãy đổi ngày hoặc bộ lọc.</p>}
      </div> : step === 1 ? <section className="booking-panel booking-slot-panel"><h3>Khung giờ tư vấn · {formatDay(date)}</h3><p className="appointment-muted">Mỗi buổi tư vấn kéo dài 30 phút.</p>{shifts.error && <div role="alert"><p>{shifts.error}</p><button className="button secondary" onClick={shifts.reload}>Thử lại</button></div>}{doctorId ? <SlotPicker slots={doctorSlots} value={slotId} onChange={(slot) => { setSlotId(slot?.id ?? null); setError(""); }} appointments={appointments.data} disabled={!dataReady || busy} now={now} grid /> : <p role="status">Chọn chuyên gia tâm lý để xem khung giờ.</p>}</section> : <form className="booking-panel booking-review" id="confirm-booking" onSubmit={confirm}>
        <h3>Thông tin trước buổi tư vấn</h3><p className="appointment-muted">Mô tả ngắn để chuyên gia tâm lý chuẩn bị cho buổi tư vấn của bạn.</p>
        <label className="form-field"><span>Lý do tư vấn (không bắt buộc)</span><textarea rows={6} maxLength={1000} disabled={busy} value={symptoms} onChange={(event) => setSymptoms(event.target.value)} placeholder="Bạn gặp vấn đề gì và bắt đầu từ khi nào?" aria-describedby="symptom-hint" /></label>
        <p id="symptom-hint" className="appointment-muted">{symptoms.length}/1000 ký tự.</p>
        <div className="booking-help"><ShieldCheck size={20} aria-hidden="true" /><p>Thông tin này được gửi cho chuyên gia tâm lý phục vụ lịch hẹn của bạn.</p></div>
      </form>}
      <BookingSummary
        step={step} date={date}
        doctor={doctors.find((doctor) => doctor.id === doctorId)} selected={selected}
        ready={dataReady} busy={busy} unavailable={unavailable}
        canContinue={dataReady && (step === 0 ? Boolean(date && dayShifts.length) : Boolean(selected && !unavailable))}
        onNext={() => goToStep(step + 1)} onBack={() => goToStep(step - 1)}
      />
    </div>
  </div>;
}
