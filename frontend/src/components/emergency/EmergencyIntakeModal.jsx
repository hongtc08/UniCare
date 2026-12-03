import { useId, useRef, useState } from "react";
import Modal from "../Modal";
import PatientOverviewPanel from "../doctor/PatientOverviewPanel";
import StudentSearch from "./StudentSearch";
import { appointmentError } from "../../utils/appointments";
import { emergencyIntakeApi } from "../../api/emergencyIntakeApi";

export default function EmergencyIntakeModal({ onClose, onCreated }) {
  const saving = useRef(false);
  const fieldId = useId();
  const [student, setStudent] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function submit(event) {
    event.preventDefault();
    if (!student || saving.current) return;

    const { emergencyLevel, emergencyType, reporterContact } = Object.fromEntries(new FormData(event.currentTarget));
    saving.current = true;
    setBusy(true);
    setError("");
    try {
      const checkup = await emergencyIntakeApi.create({ studentId: student.studentId, emergencyLevel, emergencyType, reporterContact });
      onCreated(checkup);
    } catch (cause) {
      setError(appointmentError(cause, "Chưa xác nhận được phiếu khám. Vui lòng thử lại."));
      saving.current = false;
      setBusy(false);
    }
  }

  return (
    <Modal isOpen onClose={onClose} title="Tiếp nhận ca khẩn cấp" busy={busy} className="emergency-dialog">
      <StudentSearch selected={student} onSelect={(nextStudent) => {
        setStudent(nextStudent);
        setError("");
      }} disabled={busy} />
      {student && (
        <div className="emergency-overview">
          <PatientOverviewPanel key={student.studentId} studentId={student.studentId} />
        </div>
      )}
      <form className="emergency-intake-form" onSubmit={submit} aria-label="Thông tin tiếp nhận">
        <div className="emergency-intake-fields">
          <label className="form-field" htmlFor={`${fieldId}-level`}><span>Mức độ khẩn cấp</span>
            <input id={`${fieldId}-level`} name="emergencyLevel" maxLength={20} disabled={busy} />
          </label>
          <label className="form-field" htmlFor={`${fieldId}-type`}><span>Loại cấp cứu</span>
            <input id={`${fieldId}-type`} name="emergencyType" maxLength={50} disabled={busy} />
          </label>
          <label className="form-field emergency-contact" htmlFor={`${fieldId}-contact`}><span>Người báo cáo / liên hệ</span>
            <input id={`${fieldId}-contact`} name="reporterContact" maxLength={150} disabled={busy} />
          </label>
        </div>
        {error && <p className="emergency-error" role="alert">{error}</p>}
        <div className="emergency-dialog-actions">
          <button type="button" className="emergency-button" onClick={onClose} disabled={busy}>Hủy</button>
          <button type="submit" className="emergency-button emergency-button-danger" disabled={busy || !student}>
            {busy ? "Đang tạo phiếu…" : "Tạo phiếu khám cấp cứu"}
          </button>
        </div>
      </form>
    </Modal>
  );
}
