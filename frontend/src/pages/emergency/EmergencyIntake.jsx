import { useCallback, useRef, useState } from "react";
import { Plus } from "lucide-react";
import { useNavigate } from "react-router-dom";
import Modal from "../../components/Modal";
import EmergencyIntakeModal from "../../components/emergency/EmergencyIntakeModal";
import { EmergencyCaseTable, EmergencyStats } from "../../components/emergency/EmergencyOverview";
import { useAuth } from "../../hooks/useAuth";
import { emergencyIntakeApi, emergencySteps } from "../../api/emergencyIntakeApi";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import { appointmentError } from "../../utils/appointments";
import "./EmergencyIntake.css";

function ProgressModal({ item, onClose, onSaved }) {
  const [step, setStep] = useState(item.currentStep || "TIEP_NHAN");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const saving = useRef(false);

  async function save(event) {
    event.preventDefault();
    if (saving.current) return;
    saving.current = true;
    setBusy(true);
    setError("");
    try {
      await emergencyIntakeApi.updateProgress(item.id, step);
      onSaved();
    } catch (cause) {
      setError(appointmentError(cause, "Không cập nhật được tiến độ ca cấp cứu."));
      saving.current = false;
      setBusy(false);
    }
  }

  return <Modal isOpen busy={busy} title="Cập nhật bước xử lý" onClose={onClose}>
    <form className="record-form" onSubmit={save}>
      <p>{[item.checkupCode, item.studentName].filter(Boolean).join(" · ")}</p>
      <label className="form-field"><span>Bước xử lý</span>
        <select value={step} disabled={busy} onChange={(event) => setStep(event.target.value)}>
          {Object.entries(emergencySteps).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select>
      </label>
      {step === "KET_THUC" && <p>Kết thúc ca sẽ hoàn tất phiếu khám. Hãy cập nhật nội dung phiếu trước khi kết thúc.</p>}
      {error && <p role="alert" className="emergency-error">{error}</p>}
      <div className="emergency-dialog-actions">
        <button type="button" className="emergency-button" disabled={busy} onClick={onClose}>Hủy</button>
        <button type="submit" className="emergency-button emergency-button-primary"
          disabled={busy || step === (item.currentStep || "TIEP_NHAN")}>{busy ? "Đang lưu…" : "Lưu bước xử lý"}</button>
      </div>
    </form>
  </Modal>;
}

export default function EmergencyIntake() {
  const [open, setOpen] = useState(false);
  const [progress, setProgress] = useState(null);
  const [filters, setFilters] = useState({});
  const [page, setPage] = useState(0);
  const [message, setMessage] = useState("");
  const navigate = useNavigate();
  const { user } = useAuth();
  const loadCases = useCallback((signal) => emergencyIntakeApi.list(filters, page, signal), [filters, page]);
  const cases = useAppointmentQuery(loadCases);
  const stats = useAppointmentQuery(emergencyIntakeApi.stats);

  function apply(event) {
    event.preventDefault();
    setFilters(Object.fromEntries([...new FormData(event.currentTarget)].map(([key, value]) => [key, value.trim()])));
    setPage(0);
  }

  return (
    <section className="emergency-page" aria-labelledby="emergency-title">
      <header className="emergency-page-heading">
        <div>
          <h1 id="emergency-title">Cấp cứu &amp; Chuyển viện</h1>
          <p>Tiếp nhận ca khẩn cấp, theo dõi tiến độ và mở phiếu khám.</p>
        </div>
        <button type="button" className="emergency-button emergency-button-primary" onClick={() => setOpen(true)}>
          <Plus size={18} aria-hidden="true" /> Tiếp nhận ca khẩn cấp
        </button>
      </header>
      <EmergencyStats query={stats} />
      <section className="data-panel emergency-cases" aria-labelledby="emergency-list-title">
        <h2 id="emergency-list-title">Danh sách ca cấp cứu</h2>
        <form className="emergency-filters" onSubmit={apply} onReset={() => { setFilters({}); setPage(0); }}>
          <label className="form-field"><span>Tìm ca cấp cứu</span>
            <input name="keyword" type="search" placeholder="Mã ca, MSSV hoặc họ tên" />
          </label>
          <label className="form-field"><span>Mức độ</span><input name="emergencyLevel" maxLength={20} /></label>
          <label className="form-field"><span>Loại cấp cứu</span><input name="emergencyType" maxLength={50} /></label>
          <label className="form-field"><span>Bước xử lý</span><select name="currentStep">
            <option value="">Tất cả</option>
            {Object.entries(emergencySteps).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select></label>
          <label className="form-field"><span>Trạng thái phiếu</span><select name="status">
            <option value="">Tất cả</option><option value="DRAFT">Nháp</option><option value="COMPLETED">Đã hoàn tất</option>
          </select></label>
          <label className="form-field"><span>Ngày tiếp nhận</span><input name="date" type="date" /></label>
          <div className="emergency-filter-actions">
            <button type="reset" className="emergency-button">Xóa lọc</button>
            <button type="submit" className="emergency-button emergency-button-primary">Lọc danh sách</button>
          </div>
        </form>
        {message && <p role="status">{message}</p>}
        <EmergencyCaseTable query={cases} page={page} onPageChange={setPage} onChangeProgress={setProgress} clinicianId={user?.userId ?? user?.id} />
      </section>
      {open && <EmergencyIntakeModal onClose={() => setOpen(false)}
        onCreated={(item) => navigate(`/doctor/checkups/${encodeURIComponent(item.id)}`)} />}
      {progress && <ProgressModal item={progress} onClose={() => setProgress(null)} onSaved={() => {
        setProgress(null);
        setMessage("Đã cập nhật bước xử lý.");
        setPage(0);
        cases.reload();
        stats.reload();
      }} />}
    </section>
  );
}
