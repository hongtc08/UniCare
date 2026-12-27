import { useState } from "react";
import { ClipboardList, Loader2 } from "lucide-react";
import { getStudentMedicalHistory } from "../../api/studentMedicalHistoryApi";
import MedicalHistoryDetailModal from "../../components/medical-history/MedicalHistoryDetailModal";
import MedicalHistoryDateFilter from "../../components/medical-history/MedicalHistoryDateFilter";
import MedicalHistoryTimeline from "../../components/medical-history/MedicalHistoryTimeline";
import { isPsychologicalCheckup, checkupDateKey } from "../../components/medical-history/medicalHistoryDisplay";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import "./StudentMedicalHistory.css";
import { canViewStudentResult } from "../../utils/studentResults";

export default function StudentMedicalHistory() {
  const { data, error, loading, reload } = useAppointmentQuery(getStudentMedicalHistory);
  const [selected, setSelected] = useState(null);
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");

  const consultations = data.filter(isPsychologicalCheckup);
  let content;
  if (loading) {
    content = <p className="history-state" role="status"><Loader2 size={17} className="animate-spin" aria-hidden="true" />Đang tải lịch sử tư vấn…</p>;
  } else if (error) {
    content = (
      <div className="history-state">
        <p role="alert">{error}</p>
        <button type="button" className="history-action" onClick={reload}>Thử lại</button>
      </div>
    );
  } else if (consultations.length === 0) {
    content = <div className="history-state"><ClipboardList size={21} aria-hidden="true" /><p>Bạn chưa có buổi tư vấn đã hoàn tất.</p></div>;
  } else {
    const visibleRecords = consultations.filter((record) => {
      if (!from && !to) return true;
      const date = checkupDateKey(record);
      return date && (!from || date >= from) && (!to || date <= to);
    });
    content = (
      <div className="history-layout">
        <aside className="history-sidebar" aria-label="Bộ lọc lịch sử tư vấn">
          <MedicalHistoryDateFilter from={from} to={to} onFromChange={setFrom} onToChange={setTo} />
        </aside>
        <div className="history-results" aria-live="polite">
          {visibleRecords.length ? (
            <MedicalHistoryTimeline records={visibleRecords} onSelect={(record) => { if (canViewStudentResult(record)) setSelected(record); }} />
          ) : (
            <div className="history-state">
              <p>Không có buổi tư vấn phù hợp với bộ lọc.</p>
              <button type="button" className="history-action" onClick={() => {
                setFrom("");
                setTo("");
              }}>Xem tất cả buổi tư vấn</button>
            </div>
          )}
        </div>
      </div>
    );
  }

  return (
    <div className="history-page">
      <header className="history-heading">
        <h1>Lịch sử tư vấn tâm lý</h1>
        <p>Xem các buổi tư vấn đã hoàn tất và phiếu đề xuất khám chuyên sâu.</p>
      </header>
      {content}
      {selected && <MedicalHistoryDetailModal record={selected} onClose={() => setSelected(null)} />}
    </div>
  );
}
