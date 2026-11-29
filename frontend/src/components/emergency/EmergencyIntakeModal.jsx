import { useRef, useState } from "react";
import Modal from "../Modal";
import PatientOverviewPanel from "../doctor/PatientOverviewPanel";
import StudentSearch from "./StudentSearch";
import { emergencyIntakeApi } from "../../api/emergencyIntakeApi";

export default function EmergencyIntakeModal({ onClose, onCreated }) {
  const saving = useRef(false);
  const [student, setStudent] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function submit(event) {
    event.preventDefault();
    if (!student || saving.current) return;

    saving.current = true;
    setBusy(true);
    setError("");
    try {
      const checkup = await emergencyIntakeApi.create(student.studentId);
      onCreated(checkup);
    } catch (cause) {
      setError(cause.response?.data?.message || "Chưa xác nhận được phiếu khám. Vui lòng kiểm tra trước khi gửi lại.");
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
