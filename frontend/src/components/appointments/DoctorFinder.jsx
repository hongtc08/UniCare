import { Check } from "lucide-react";
import "./DoctorFinder.css";


export default function DoctorFinder({ onlyAvailable, onAvailabilityChange, doctors, doctorId, onDoctorChange, showDoctors = true, loading = false, error = false }) {
  return <aside className="booking-panel booking-filters doctor-finder">
    <h3>Tìm chuyên gia tâm lý</h3>
    <div className="doctor-finder-filters">
      <label className="available-only"><input type="checkbox" checked={onlyAvailable} onChange={(event) => onAvailabilityChange(event.target.checked)} /><span>Chỉ hiển thị lịch còn trống</span></label>
    </div>
    {showDoctors ? <div className="doctor-finder-results">
      <h4>{onlyAvailable ? "Chuyên gia tâm lý còn lịch" : "Chuyên gia tâm lý trong ngày"}</h4>
      {loading ? <p role="status" className="appointment-muted">Đang tìm chuyên gia tâm lý…</p> : error ? <p className="appointment-muted">Chưa tải được danh sách. Hãy thử lại ở phần lịch tư vấn.</p> : !doctors.length ? <p role="status" className="appointment-muted">Không có chuyên gia tâm lý phù hợp. Hãy đổi ngày hoặc bỏ lọc lịch còn trống.</p> : <div className="doctor-options" aria-label="Chọn chuyên gia tâm lý">{doctors.map((doctor) => <button type="button" key={doctor.id} className={`doctor-option${doctorId === doctor.id ? " is-selected" : ""}`} aria-pressed={doctorId === doctor.id} onClick={() => onDoctorChange(doctor.id)}>
        <span className="doctor-avatar" aria-hidden="true">{doctor.name.replace(/^(BS\.|CV\.)\s*/i, "").split(/\s+/).filter(Boolean).slice(-2).map((part) => part[0]).join("")}</span>
        <span><strong>{doctor.name}</strong><small>Chuyên gia tâm lý</small><small>{doctor.count ? `${doctor.count} ca còn chỗ` : "Không còn ca khả dụng"}</small></span>
        {doctorId === doctor.id && <Check className="doctor-selection-check" size={18} aria-hidden="true" />}
      </button>)}</div>}
    </div> : <p className="doctor-finder-hint">Chọn ngày trên lịch rồi bấm “Tiếp tục” để xem chuyên gia tâm lý và khung giờ.</p>}
  </aside>;
}
