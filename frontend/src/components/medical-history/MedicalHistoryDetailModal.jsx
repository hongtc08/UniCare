import { useState } from "react";
import { LockKeyhole } from "lucide-react";
import Modal from "../Modal";
import TransferReferralPrintModal from "../checkup/TransferReferralPrintModal";
import PrescriptionDetails from "./PrescriptionDetails";
import { checkupDate, checkupType, medicalDate, periodicResult } from "./medicalHistoryDisplay";

function RecordFields({ fields, stacked = false }) {
  return (
    <dl className={`history-fields${stacked ? " history-fields-stacked" : ""}`}>
      {fields.map(([label, value]) => (
        <div key={label}><dt>{label}</dt><dd>{value || "Chưa ghi nhận"}</dd></div>
      ))}
    </dl>
  );
}

const transferReasons = {
  QUA_TAI: "Quá tải",
  THIEU_THIET_BI: "Thiếu thiết bị / thuốc chuyên khoa",
  CAP_CUU_NANG: "Cấp cứu nặng",
};

function TransferDetails({ transfer, onPrint }) {
  return (
    <section>
      <h3>Giấy chuyển viện</h3>
      {transfer ? (<>
        <RecordFields stacked fields={[
          ["Mã giấy chuyển viện", transfer.recordCode],
          ["Nơi chuyển đến", transfer.targetHospital],
          ["Thời gian chuyển viện", medicalDate(transfer.transferredAt, true)],
          ["Nhóm lý do", transferReasons[transfer.reasonCategory] || transfer.reasonCategory],
          ["Lý do chuyển viện", transfer.transferReason],
          ["Tình trạng lúc chuyển", transfer.currentCondition],
          ["Biện pháp sơ cứu", transfer.firstAidNotes],
          ...(transfer.refusalNotes ? [["Ghi chú từ chối chuyển viện", transfer.refusalNotes]] : []),
        ]} />
        {onPrint && <button className="history-action" type="button" onClick={onPrint}>Xem / In giấy chuyển viện</button>}
      </>) : <p className="history-muted">Phiếu khám này không có giấy chuyển viện.</p>}
    </section>
  );
}

export default function MedicalHistoryDetailModal({ record, onClose }) {
  const type = checkupType(record);
  const psychological = type === "Tư vấn tâm lý";
  const [printing, setPrinting] = useState(false);

  if (printing) {
    return <TransferReferralPrintModal isOpen checkupId={record.id} onClose={() => setPrinting(false)} />;
  }

  return (
    <Modal isOpen closeOnBackdrop title="Chi tiết phiếu khám" onClose={onClose} className="history-dialog">
      <div className="history-detail">
        <div className="history-detail-meta">
          <div>
            <p className="history-muted">{record.checkupCode || "Phiếu khám đã hoàn tất"}</p>
            <h3>{type}</h3>
          </div>
          <span><LockKeyhole size={14} aria-hidden="true" /> Chỉ đọc</span>
        </div>
        <section>
          <h3>Thông tin lần khám</h3>
          <RecordFields fields={[
            ["Ngày khám", checkupDate(record)],
            ["Bác sĩ", record.doctorName],
            ...(type === "Khám định kỳ" ? [["Kết quả định kỳ", periodicResult(record)]] : []),
          ]} />
        </section>
        <section className="history-clinical">
          <h3>{psychological ? "Nội dung tư vấn tâm lý" : "Kết quả khám và điều trị"}</h3>
          <RecordFields stacked fields={[
            [psychological ? "Biểu hiện" : "Triệu chứng", record.symptoms],
            [psychological ? "Tóm tắt buổi tư vấn" : "Kết luận chẩn đoán", record.diagnosisNotes],
            [psychological ? "Đề xuất giải tỏa" : "Xử trí / đề xuất điều trị", record.treatmentSuggestions],
          ]} />
        </section>
        {!psychological && <PrescriptionDetails medicines={record.prescribedMedicines} />}
        <TransferDetails transfer={record.transferRecord} onPrint={record.id != null ? () => setPrinting(true) : undefined} />
      </div>
    </Modal>
  );
}
