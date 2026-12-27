import { useState, useEffect, useCallback, useRef } from "react";
import { createPortal } from "react-dom";
import { Printer, X, AlertCircle, RefreshCw, FileText } from "lucide-react";
import { medicalRecordApi } from "../../api/medicalRecordApi";
import Modal from "../Modal";
import { medicalDate } from "../medical-history/medicalHistoryDisplay";
import "./TransferReferralPrintModal.css";

function formatDate(value) {
  return value ? medicalDate(value) : "—";
}

function formatDateTime(value) {
  return value ? medicalDate(value, true) : "—";
}

/**
 * Modal Xem trước & In Phiếu Đề xuất Khám chuyên sâu Tâm lý / Tâm thần (GET /api/medical-records/{id}/transfer/print).
 */
export default function TransferReferralPrintModal({ isOpen, onClose, checkupId, nativeDialog = false }) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [reloadKey, setReloadKey] = useState(0);
  const originalTitleRef = useRef(null);

  const restoreDocumentTitle = useCallback(() => {
    if (originalTitleRef.current !== null) {
      document.title = originalTitleRef.current;
      originalTitleRef.current = null;
    }
  }, []);

  useEffect(() => {
    if (!isOpen) {
      restoreDocumentTitle();
    }
    return () => {
      restoreDocumentTitle();
    };
  }, [isOpen, restoreDocumentTitle]);

  useEffect(() => {
    if (!isOpen || !checkupId) return;
    let active = true;

    Promise.resolve()
      .then(() => {
        if (!active) return null;
        setLoading(true);
        setData(null);
        setError(null);
        return medicalRecordApi.getTransferReferralPrint(checkupId);
      })
      .then((res) => {
        if (active && res) {
          setData(res);
        }
      })
      .catch((err) => {
        if (active) {
          setError(
            err?.response?.data?.message ||
              err?.message ||
              "Không thể tải dữ liệu Phiếu đề xuất khám chuyên sâu."
          );
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [isOpen, checkupId, reloadKey]);

  const fetchPrintData = () => {
    setReloadKey((prev) => prev + 1);
  };

  if (!isOpen) return null;

  const handlePrint = () => {
    if (originalTitleRef.current === null) {
      originalTitleRef.current = document.title;
    }

    const recordCode = (data?.recordCode || "").trim();
    const studentCode = (data?.studentCode || "").trim();
    const titleParts = ["Phieu_De_Xuat_Kham_Chuyen_Sau", recordCode, studentCode].filter(Boolean);
    document.title = titleParts.join("_");

    const handleAfterPrint = () => {
      restoreDocumentTitle();
      window.removeEventListener("afterprint", handleAfterPrint);
    };

    window.addEventListener("afterprint", handleAfterPrint);
    window.print();
  };

  const transferDate = formatDate(data?.transferredAt);
  const [day, month, year] = transferDate.split("/");
  const signatureDate = /^\d{2}\/\d{2}\/\d{4}$/.test(transferDate) ? `Ngày ${day} tháng ${month} năm ${year}` : "Chưa ghi nhận ngày lập phiếu";

  const content = (
    <div
      className={nativeDialog ? "referral-print-native" : "fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-3 sm:p-4 bg-slate-900/50 backdrop-blur-[2px]"}
      role={nativeDialog ? undefined : "dialog"}
      aria-modal={nativeDialog ? undefined : "true"}
      aria-labelledby={nativeDialog ? undefined : "transfer-print-modal-title"}
    >
      <div className={nativeDialog ? "referral-print-panel" : "bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-4xl w-full max-h-[92vh] flex flex-col overflow-hidden"}>
        {/* HEADER MODAL (ẨN KHI IN) */}
        {!nativeDialog && <div className="px-6 py-4 border-b border-slate-200 bg-slate-50 flex items-center justify-between gap-3 shrink-0 no-print">
          <div className="flex items-center gap-3">
            <div className="w-9 h-9 rounded-xl bg-white border border-blue-200/80 text-blue-600 shadow-xs flex items-center justify-center shrink-0">
              <FileText className="w-5 h-5" />
            </div>
            <div>
              <h3 id="transfer-print-modal-title" className="text-[15px] font-bold text-slate-900">
                Phiếu đề xuất khám chuyên sâu Tâm lý / Tâm thần
              </h3>
              <p className="text-xs text-slate-500 mt-0.5 tabular-nums">
                {data?.recordCode
                  ? `Mã phiếu đề xuất: ${data.recordCode} · Chỉ đọc`
                  : "Xem trước và in mẫu phiếu đề xuất khám chuyên sâu"}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            className="w-9 h-9 text-slate-500 hover:text-slate-800 hover:bg-slate-200/60 rounded-lg flex items-center justify-center transition-colors"
            title="Đóng"
          >
            <X className="w-5 h-5" />
          </button>
        </div>}

        {/* BODY MODAL */}
        <div className="referral-print-content p-4 sm:p-6 overflow-y-auto flex-1 bg-slate-100/70">
          {loading ? (
            <div role="status" className="py-20 flex flex-col items-center justify-center gap-3 text-slate-500 text-sm">
              <div className="w-8 h-8 border-4 border-blue-600 border-t-transparent rounded-full animate-spin" />
              <span>Đang tải dữ liệu phiếu đề xuất khám chuyên sâu...</span>
            </div>
          ) : error ? (
            <div role="alert" className="p-5 bg-red-50 border border-red-200 rounded-xl flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 text-red-700 text-sm">
              <div className="flex items-start gap-3">
                <AlertCircle className="w-5 h-5 shrink-0 mt-0.5 text-red-600" />
                <div>
                  <p className="font-bold">Không thể tải bản in</p>
                  <p className="text-xs mt-0.5">{error}</p>
                </div>
              </div>
              <button
                type="button"
                onClick={fetchPrintData}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold bg-white border border-red-300 text-red-700 rounded-lg hover:bg-red-50 shrink-0"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                Thử lại
              </button>
            </div>
          ) : data ? (
            /* TỜ PHIẾU ĐỀ XUẤT KHÁM CHUYÊN SÂU (VÙNG IN) */
            <div
              id="transfer-referral-print-sheet"
              className="transfer-print-area bg-white border border-slate-200 shadow-sm rounded-xl p-5 sm:p-8 text-slate-900 space-y-5 text-xs sm:text-[13px] leading-relaxed"
            >
              {/* QUỐC HIỆU & ĐƠN VỊ GIỚI THIỆU */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pb-4 border-b border-slate-300">
                <div className="text-center sm:text-left">
                  <p className="font-bold uppercase text-slate-800">
                    {data.referringUnitName || "PHÒNG TƯ VẤN TÂM LÝ HỌC ĐƯỜNG - UNICARE"}
                  </p>
                  <p className="text-[11px] text-slate-600 mt-0.5">
                    Mã phiếu đề xuất: <span className="font-bold">{data.recordCode || "—"}</span>
                  </p>
                  <p className="text-[11px] text-slate-600">
                    Mã phiếu tư vấn: <span className="font-semibold">{data.checkupCode || "—"}</span>
                  </p>
                </div>
                <div className="text-center">
                  <p className="font-bold uppercase text-slate-900">
                    CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM
                  </p>
                  <p className="font-semibold text-slate-700 underline underline-offset-4">
                    Độc lập - Tự do - Hạnh phúc
                  </p>
                </div>
              </div>

              {/* TIÊU ĐỀ */}
              <div className="text-center space-y-1">
                <h1 className="text-lg sm:text-xl font-bold uppercase tracking-wide text-slate-900">
                  PHIẾU ĐỀ XUẤT KHÁM CHUYÊN SÂU TÂM LÝ / TÂM THẦN
                </h1>
                <p className="text-xs text-slate-600">
                  Cơ sở chuyên khoa gợi ý:{" "}
                  <span className="font-bold text-slate-900 uppercase">
                    {data.targetHospital || "—"}
                  </span>
                </p>
              </div>

              {/* I. THÔNG TIN SINH VIÊN */}
              <section className="space-y-2">
                <h2 className="text-xs font-bold uppercase text-slate-800 border-b border-slate-200 pb-1">
                  I. Thông tin hành chính Sinh viên
                </h2>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-1.5">
                  <p>
                    <span className="text-slate-500">Họ và tên:</span>{" "}
                    <span className="font-bold uppercase">{data.studentName || "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">MSSV:</span>{" "}
                    <span className="font-semibold">{data.studentCode || "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Ngày sinh:</span>{" "}
                    <span>{formatDate(data.dateOfBirth)}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Giới tính:</span>{" "}
                    <span>{data.gender || "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Lớp / Khoa:</span>{" "}
                    <span>
                      {[data.className || data.classCode, data.facultyName]
                        .filter(Boolean)
                        .join(" - ") || "—"}
                    </span>
                  </p>
                  <p>
                    <span className="text-slate-500">Số điện thoại:</span>{" "}
                    <span>{data.studentPhone || "—"}</span>
                  </p>
                </div>
              </section>

              {/* II. THÔNG TIN BHYT */}
              <section className="space-y-2">
                <h2 className="text-xs font-bold uppercase text-slate-800 border-b border-slate-200 pb-1">
                  II. Thông tin Bảo hiểm Y tế (BHYT)
                </h2>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-1.5">
                  <p>
                    <span className="text-slate-500">Số thẻ BHYT:</span>{" "}
                    <span className="font-semibold">{data.insuranceCardNumber || "Không có"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Nơi ĐK KCB ban đầu:</span>{" "}
                    <span>{data.insuranceInitialHospital || "—"}</span>
                  </p>
                  <p className="sm:col-span-2">
                    <span className="text-slate-500">Thời hạn thẻ:</span>{" "}
                    <span>
                      {data.insuranceEffectiveDate || data.insuranceExpirationDate
                        ? `${formatDate(data.insuranceEffectiveDate)} đến ${formatDate(
                            data.insuranceExpirationDate
                          )}`
                        : "—"}
                    </span>
                  </p>
                </div>
              </section>

              {/* III. CHỈ SỐ THỂ CHẤT & TIỀN SỬ THAM CHIẾU */}
              <section className="space-y-2">
                <h2 className="text-xs font-bold uppercase text-slate-800 border-b border-slate-200 pb-1">
                  III. Chỉ số Thể chất & Tiền sử tham chiếu
                </h2>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                  <p>
                    <span className="text-slate-500">Chiều cao:</span>{" "}
                    <span>{data.height != null ? `${data.height} cm` : "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Cân nặng:</span>{" "}
                    <span>{data.weight != null ? `${data.weight} kg` : "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">BMI:</span>{" "}
                    <span>{data.bmi != null ? data.bmi : "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Nhóm máu:</span>{" "}
                    <span>{data.bloodType || "—"}</span>
                  </p>
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-1.5">
                  <p>
                    <span className="text-slate-500">Tiền sử dị ứng:</span>{" "}
                    <span>{data.allergies || "Không ghi nhận"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Bệnh lý nền:</span>{" "}
                    <span>{data.underlyingDiseases || "Không ghi nhận"}</span>
                  </p>
                </div>
              </section>

              {/* IV. TÓM TẮT BUỔI TƯ VẤN TÂM LÝ */}
              <section className="space-y-2">
                <h2 className="text-xs font-bold uppercase text-slate-800 border-b border-slate-200 pb-1">
                  IV. Tóm tắt Buổi Tư vấn Tâm lý tại trường
                </h2>
                <div className="space-y-1.5">
                  <p>
                    <span className="text-slate-500">Tình trạng / Biểu hiện tâm lý:</span>{" "}
                    <span>{data.symptoms || "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Tóm tắt nội dung buổi tư vấn:</span>{" "}
                    <span className="font-semibold">{data.diagnosisNotes || "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Đề xuất hướng giải tỏa / hỗ trợ:</span>{" "}
                    <span>{data.treatmentSuggestions || "—"}</span>
                  </p>
                </div>
              </section>

              {/* V. NỘI DUNG ĐỀ XUẤT KHÁM CHUYÊN SÂU */}
              <section className="space-y-2">
                <h2 className="text-xs font-bold uppercase text-slate-800 border-b border-slate-200 pb-1">
                  V. Thông tin Đề xuất Khám chuyên sâu
                </h2>
                <div className="space-y-1.5">
                  <p>
                    <span className="text-slate-500">Cơ sở / Bệnh viện chuyên khoa gợi ý:</span>{" "}
                    <span className="font-bold">{data.targetHospital || "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Tình trạng tâm lý hiện tại:</span>{" "}
                    <span>{data.currentCondition || "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Lý do đề xuất khám chuyên sâu:</span>{" "}
                    <span>{data.transferReason || "—"}</span>
                  </p>
                  <p>
                    <span className="text-slate-500">Thời gian lập phiếu đề xuất:</span>{" "}
                    <span className="font-semibold">{formatDateTime(data.transferredAt)}</span>
                  </p>
                </div>
              </section>

              {/* CHỮ KÝ CHUYÊN GIA TÂM LÝ */}
              <div className="transfer-print-signature pt-4 grid grid-cols-1 sm:grid-cols-2 gap-6">
                <div className="text-center text-[11px] text-slate-500 hidden sm:block" />
                <div className="text-center space-y-1">
                  <p className="italic text-slate-600">
                    {signatureDate}
                  </p>
                  <p className="font-bold uppercase text-slate-800">Chuyên gia tâm lý</p>
                  <p className="text-[11px] text-slate-500 italic">(Ký và ghi rõ họ tên)</p>
                  <div className="h-14" />
                  <p className="font-bold text-slate-900">{data.doctorName || "—"}</p>
                  {data.staffCode && (
                    <p className="text-[11px] text-slate-600">
                      Chuyên gia tâm lý · Mã NV: {data.staffCode}
                    </p>
                  )}
                </div>
              </div>
            </div>
          ) : null}
        </div>

        {/* FOOTER MODAL (ẨN KHI IN) */}
        <div className="px-6 py-4 bg-slate-50 border-t border-slate-200 flex items-center justify-end gap-2.5 shrink-0 no-print">
          <button
            type="button"
            onClick={onClose}
            className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors"
          >
            Đóng
          </button>
          {data && !loading && !error && (
            <button
              type="button"
              onClick={handlePrint}
              className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl transition-all duration-200 shadow-cta"
            >
              <Printer className="w-4 h-4" />
              <span>{nativeDialog ? "In / Lưu PDF" : "In phiếu đề xuất"}</span>
            </button>
          )}
        </div>
      </div>
    </div>
  );
  return createPortal(nativeDialog ? <Modal isOpen title="Bản in phiếu đề xuất khám chuyên sâu" description={data?.recordCode ? `Mã phiếu ${data.recordCode}` : undefined} onClose={onClose} className="referral-print-dialog">{content}</Modal> : content, document.body);
}
