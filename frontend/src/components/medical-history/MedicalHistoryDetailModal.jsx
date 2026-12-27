import { useState } from "react";
import { BadgeCheck, CalendarDays, CheckCircle2, ChevronDown, FileText, Printer } from "lucide-react";
import Modal from "../Modal";
import { checkupDate, medicalDate } from "./medicalHistoryDisplay";
import { canViewStudentResult } from "../../utils/studentResults";
import PendingResultNotice from "./PendingResultNotice";
import TransferReferralPrintModal from "../checkup/TransferReferralPrintModal";
import { consultationSuggestions, consultationDoctor } from "../../utils/consultationResult";
import "./MedicalHistoryDetailModal.css";

function NoteText({ value, fallback = "Chưa có nội dung được ghi nhận." }) {
  const text = typeof value === "string" ? value.trim() : "";
  if (!text) return <p className="consultation-empty">{fallback}</p>;
  return <div className="consultation-prose">{text.split(/\n\s*\n/).map((paragraph, index) => <p key={index}>{paragraph}</p>)}</div>;
}

function Suggestions({ value }) {
  const items = consultationSuggestions(value);
  if (!items.length) return <p className="consultation-empty">Chuyên gia chưa ghi nhận đề xuất tự chăm sóc.</p>;
  return <ul className="consultation-suggestions">{items.map((item, index) => <li key={index}><CheckCircle2 size={16} aria-hidden="true" /><span>{item}</span></li>)}</ul>;
}

function Referral({ transfer, onPrint }) {
  if (!transfer) return null;
  return <details className="consultation-referral">
    <summary>
      <FileText size={21} strokeWidth={1.5} aria-hidden="true" />
      <span className="consultation-referral-heading"><span className="consultation-referral-title"><strong>Phiếu đề xuất khám chuyên sâu</strong><span className="consultation-referral-badge">Có đề xuất</span></span><span>{transfer.targetHospital || "Chưa ghi nhận cơ sở được đề xuất"}</span>{transfer.recordCode && <small>{transfer.recordCode}</small>}</span>
      <span className="consultation-referral-toggle"><span>Xem phiếu</span><ChevronDown size={17} aria-hidden="true" /></span>
    </summary>
    <div className="consultation-referral-body">
      <dl>
        <div><dt>Thời điểm đề xuất</dt><dd>{medicalDate(transfer.transferredAt, true)}</dd></div>
        <div><dt>Cơ sở được đề xuất</dt><dd>{transfer.targetHospital || "Chưa ghi nhận"}</dd></div>
        <div><dt>Tình trạng tâm lý</dt><dd><NoteText value={transfer.currentCondition} /></dd></div>
        <div><dt>Lý do đề xuất</dt><dd><NoteText value={transfer.transferReason} /></dd></div>
      </dl>
      {onPrint && <div className="consultation-print-action"><button type="button" onClick={onPrint}><Printer size={16} aria-hidden="true" />In phiếu / Lưu PDF</button><p>Xem trước bản in và chọn lưu thành PDF trong cửa sổ in.</p></div>}
    </div>
  </details>;
}

export default function MedicalHistoryDetailModal({ record, onClose }) {
  const [showPrint, setShowPrint] = useState(false);
  if (!canViewStudentResult(record)) {
    return <Modal isOpen title="Kết quả tư vấn" onClose={onClose}><PendingResultNotice /></Modal>;
  }
  const doctor = record.doctorName?.trim();
  const doctorDisplay = consultationDoctor(record);
  const initials = doctor ? doctor.split(/\s+/).slice(-2).map((name) => name[0]).join("") : "CG";

  return <><Modal isOpen closeOnBackdrop title="Kết quả buổi tư vấn"
    description={record.checkupCode ? `Mã phiếu ${record.checkupCode}` : undefined}
    onClose={onClose} className="consultation-result">
    <div className="consultation-sheet">
      <div className="consultation-byline">
        <div className="consultation-expert">
          <span className="consultation-avatar" aria-hidden="true">{initials}</span>
          <div><span>Chuyên gia tâm lý phụ trách</span><strong>{doctorDisplay}</strong></div>
        </div>
        <div className="consultation-date"><span><CalendarDays size={14} aria-hidden="true" />Ngày tư vấn</span><strong>{checkupDate(record)}</strong></div>
      </div>

      <div className="consultation-columns">
        <section className="consultation-review" aria-labelledby="consultation-review-heading">
          <div className="consultation-context"><p className="consultation-context-label">Tình trạng được trao đổi</p><NoteText value={record.symptoms} /></div>
          <h3 id="consultation-review-heading">Nhận xét của chuyên gia</h3>
          <NoteText value={record.diagnosisNotes} fallback="Chưa có nhận xét được ghi lại cho buổi tư vấn này." />
        </section>

        <section className="consultation-next" aria-labelledby="consultation-next-heading">
          <h3 id="consultation-next-heading">Đề xuất dành cho bạn</h3>
          <Suggestions value={record.treatmentSuggestions} />
          {record.followUpRecommendation?.trim() && <div className="consultation-followup"><h4>Gợi ý tái tư vấn</h4><NoteText value={record.followUpRecommendation} /></div>}
          <div className="consultation-school"><h4>Đề xuất hỗ trợ từ nhà trường</h4><NoteText value={record.schoolSupportSuggestion} fallback="Chưa ghi nhận đề xuất hỗ trợ từ nhà trường." /></div>
        </section>
      </div>

      <Referral transfer={record.transferRecord} onPrint={record.id != null ? () => setShowPrint(true) : undefined} />
      <footer className="consultation-footer"><span><BadgeCheck size={17} aria-hidden="true" />Đã được Phòng CTSV xác nhận</span><button type="button" onClick={onClose}>Đóng</button></footer>
    </div>
  </Modal>{showPrint && <TransferReferralPrintModal nativeDialog isOpen checkupId={record.id} onClose={() => setShowPrint(false)} />}</>;
}
