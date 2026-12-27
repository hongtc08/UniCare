import { ArrowUpRight, CalendarDays, UserRound } from "lucide-react";
import { checkupDate } from "./medicalHistoryDisplay";
import { canViewStudentResult } from "../../utils/studentResults";
import PendingResultNotice from "./PendingResultNotice";

export default function MedicalHistoryTimeline({ records, onSelect }) {
  return (
    <ol className="history-timeline" aria-label="Các buổi tư vấn đã hoàn tất">
      {records.map((record) => {
        return (
          <li key={record.id} className="history-entry">
            <div className="history-entry-date"><CalendarDays size={16} aria-hidden="true" /> {checkupDate(record)}</div>
            <article className="history-card">
              <div className="history-card-heading">
                <div>
                  <h2>Tư vấn tâm lý</h2>
                  {record.checkupCode && <p className="history-card-code">{record.checkupCode}</p>}
                </div>
              </div>
              <div className="history-card-summary">{canViewStudentResult(record)
                ? <><strong>Tóm tắt buổi tư vấn</strong><p>{record.diagnosisNotes?.trim() || "Chưa ghi nhận"}</p></>
                : <PendingResultNotice />}</div>
              <footer className="history-card-footer">
                <div className="history-card-doctor">
                  <UserRound size={17} aria-hidden="true" />
                  <span>{record.doctorName ? `Chuyên gia tâm lý phụ trách: ${record.doctorName.replace(/^(?:BS\.?|Bác sĩ)\s+/i, "")}` : "Chưa ghi nhận chuyên gia phụ trách"}</span>
                </div>
                {canViewStudentResult(record) && <button type="button" className="history-card-open" onClick={() => onSelect(record)}
                  aria-label={`Xem phiếu ${record.checkupCode || "tư vấn"}, ngày ${checkupDate(record)}`}>
                  Xem kết quả <ArrowUpRight size={16} aria-hidden="true" />
                </button>}
              </footer>
            </article>
          </li>
        );
      })}
    </ol>
  );
}
