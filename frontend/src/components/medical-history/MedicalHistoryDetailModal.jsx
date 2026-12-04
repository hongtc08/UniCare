import { LockKeyhole } from "lucide-react";
import Modal from "../Modal";
import { checkupDate, medicalDate } from "./medicalHistoryDisplay";

function RecordFields({ fields, stacked = false }) {
  return (
    <dl className={`history-fields${stacked ? " history-fields-stacked" : ""}`}>
      {fields.map(([label, value]) => (
        <div key={label}><dt>{label}</dt><dd>{value || "Chưa ghi nhận"}</dd></div>
      ))}
    </dl>
  );
}

function TransferDetails({ transfer }) {
  return (
    <section>
      <h3>Phiếu đề xuất khám chuyên sâu</h3>
      {transfer ? (<>
        <RecordFields stacked fields={[
          ["Mã phiếu đề xuất", transfer.recordCode],
          ["Cơ sở được đề xuất", transfer.targetHospital],
          ["Thời điểm đề xuất", medicalDate(transfer.transferredAt, true)],
          ["Lý do đề xuất", transfer.transferReason],
          ["Tình trạng tâm lý", transfer.currentCondition],
        ]} />
      </>) : <p className="history-muted">Buổi tư vấn chưa có phiếu đề xuất khám chuyên sâu.</p>}
    </section>
  );
}

export default function MedicalHistoryDetailModal({ record, onClose }) {


  return (
    <Modal isOpen closeOnBackdrop title="Chi tiết phiếu tư vấn tâm lý" onClose={onClose} className="history-dialog">
      <div className="history-detail">
        <div className="history-detail-meta">
          <div>
            <p className="history-muted">{record.checkupCode || "Phiếu tư vấn đã hoàn tất"}</p>
            <h3>Tư vấn tâm lý</h3>
          </div>
          <span><LockKeyhole size={14} aria-hidden="true" /> Chỉ đọc</span>
        </div>
        <section>
          <h3>Thông tin buổi tư vấn</h3>
          <RecordFields fields={[
            ["Ngày tư vấn", checkupDate(record)],
            ["Chuyên gia tâm lý phụ trách", record.doctorName?.replace(/^(?:BS\.?|Bác sĩ)\s+/i, "")],
          ]} />
        </section>
        <section className="history-clinical">
          <h3>Nội dung tư vấn tâm lý</h3>
          <RecordFields stacked fields={[
            ["Tình trạng tâm lý", record.symptoms],
            ["Tóm tắt buổi tư vấn", record.diagnosisNotes],
            ["Đề xuất hướng giải tỏa / hỗ trợ", record.treatmentSuggestions],
          ]} />
        </section>
        <TransferDetails transfer={record.transferRecord} />
      </div>
    </Modal>
  );
}
