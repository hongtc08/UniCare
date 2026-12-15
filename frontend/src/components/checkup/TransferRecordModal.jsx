import { useState } from "react";
import { createPortal } from "react-dom";
import {
  FilePlus2,
  AlertTriangle,
  X,
  Building2,
  Clock,
  Send,
  Heart,
} from "lucide-react";
import { validateTransferForm } from "../../utils/checkupValidation";

function toLocalDateTimeInputValue(date = new Date()) {
  const pad = (n) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(
    date.getHours()
  )}:${pad(date.getMinutes())}`;
}

function formatDateVN(dateStr) {
  if (!dateStr) return "—";
  const datePart = String(dateStr).slice(0, 10);
  const parts = datePart.split("-");
  if (parts.length === 3) {
    return `${parts[2]}/${parts[1]}/${parts[0]}`;
  }
  return datePart;
}

function getTodayISODate() {
  const now = new Date();
  const pad = (n) => String(n).padStart(2, "0");
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

/**
 * Modal Lập Phiếu Đề xuất Khám chuyên sâu Tâm lý / Tâm thần (POST /api/medical-records/{id}/transfer).
 */
export default function TransferRecordModal(props) {
  if (!props.isOpen) return null;
  return <TransferRecordModalContent {...props} />;
}

function TransferRecordModalContent({
  onClose,
  onSubmit,
  submitting = false,
  apiError = null,
  initialValues = {},
  studentInfo = {},
  healthInsurance = null,
}) {
  const [form, setForm] = useState(() => ({
    targetHospital: "",
    transferReason: "",
    currentCondition: initialValues.currentCondition || "",
    transferredAt: toLocalDateTimeInputValue(),
  }));
  const [errors, setErrors] = useState({});

  const hasCard = Boolean(
    healthInsurance?.cardNumber && String(healthInsurance.cardNumber).trim()
  );
  const expDateStr = healthInsurance?.expirationDate
    ? String(healthInsurance.expirationDate).slice(0, 10)
    : "";
  const isExpired =
    hasCard &&
    (String(healthInsurance?.status || "").toUpperCase() === "EXPIRED" ||
      (Boolean(expDateStr) && expDateStr < getTodayISODate()));
  const isExpiringSoon =
    hasCard &&
    !isExpired &&
    String(healthInsurance?.status || "").toUpperCase() === "EXPIRING_SOON";
  const needsBhytWarning = !hasCard || isExpired;

  const bhytStatusText = !hasCard
    ? "Chưa có thẻ"
    : isExpired
    ? healthInsurance?.statusDescription || "Đã hết hạn"
    : isExpiringSoon
    ? healthInsurance?.statusDescription || "Sắp hết hạn"
    : healthInsurance?.statusDescription || "Còn hiệu lực";

  const bhytBadgeClass = !hasCard || isExpired
    ? "bg-rose-50 text-rose-700 border-rose-200"
    : isExpiringSoon
    ? "bg-amber-50 text-amber-700 border-amber-200"
    : "bg-emerald-50 text-emerald-700 border-emerald-200";

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (errors[field]) {
      setErrors((prev) => {
        const next = { ...prev };
        delete next[field];
        return next;
      });
    }
  };

  const handleFormSubmit = (e) => {
    e.preventDefault();
    if (submitting) return;

    const validation = validateTransferForm(form);
    if (!validation.isValid) {
      setErrors(validation.errors);
      return;
    }

    const transferredAtIso = form.transferredAt
      ? new Date(form.transferredAt).toISOString()
      : new Date().toISOString();

    onSubmit({
      targetHospital: form.targetHospital.trim(),
      transferReason: form.transferReason.trim(),
      currentCondition: form.currentCondition.trim(),
      transferredAt: transferredAtIso,
    });
  };

  return createPortal(
    <div
      className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="transfer-modal-title"
    >
      <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-2xl w-full max-h-[90vh] flex flex-col overflow-hidden">
        {/* HEADER — Gradient Xanh dương Pastel nhạt */}
        <div className="px-6 py-4 bg-gradient-to-r from-sky-50 via-blue-50/90 to-indigo-50/80 border-b border-blue-200/80 flex items-center justify-between gap-3 shrink-0">
          <div className="flex items-center gap-3.5">
            <div className="w-10 h-10 rounded-xl bg-white border border-blue-200/80 text-blue-600 shadow-xs flex items-center justify-center shrink-0">
              <FilePlus2 className="w-5 h-5" />
            </div>
            <div>
              <h3 id="transfer-modal-title" className="text-base font-bold text-slate-900">
                Lập Phiếu đề xuất khám chuyên sâu Tâm lý / Tâm thần
              </h3>
              <p className="text-xs text-blue-700 mt-0.5 tabular-nums">
                {studentInfo.studentName
                  ? `Sinh viên: ${studentInfo.studentName}${
                      studentInfo.studentCode ? ` (${studentInfo.studentCode})` : ""
                    }${studentInfo.facultyName ? ` · ${studentInfo.facultyName}` : ""}`
                  : "Ghi nhận thông tin đề xuất khám chuyên sâu và xuất bản in"}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="w-9 h-9 text-blue-700 hover:bg-blue-100/80 rounded-lg flex items-center justify-center transition-colors disabled:opacity-50"
            title="Đóng"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* BODY */}
        <form onSubmit={handleFormSubmit} className="flex flex-col flex-1 min-h-0 overflow-hidden">
          <div className="p-6 space-y-4 overflow-y-auto flex-1 min-h-0">
            {/* CẢNH BÁO NGHIỆP VỤ — 1 icon duy nhất + border-l-4 */}
            <div className="p-3.5 rounded-xl bg-amber-50/80 border border-amber-200/90 border-l-4 border-l-amber-500 flex items-start gap-3">
              <AlertTriangle className="w-5 h-5 text-amber-600 shrink-0 mt-0.5" />
              <div className="space-y-0.5 text-[13px]">
                <p className="font-bold text-amber-900">
                  Lưu ý khi xác nhận đề xuất khám chuyên sâu
                </p>
                <p className="text-amber-800 leading-relaxed">
                  Sau khi xác nhận, phiếu đề xuất sẽ được lưu trữ khóa chỉ đọc và buổi tư vấn tại trường sẽ tự động hoàn tất.
                </p>
              </div>
            </div>

            {/* THÔNG TIN THẺ BHYT CỦA SINH VIÊN */}
            <div className="p-4 rounded-xl bg-slate-50/90 border border-slate-200/80 space-y-3">
              <div className="flex items-center justify-between gap-2">
                <span className="font-bold text-slate-700 uppercase tracking-wider text-xs flex items-center gap-1.5">
                  <Heart className="w-4 h-4 text-rose-500" />
                  Thông tin Thẻ BHYT của sinh viên
                </span>
                <span
                  className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border ${bhytBadgeClass}`}
                >
                  {bhytStatusText}
                </span>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-12 gap-3">
                <div className="sm:col-span-4">
                  <span className="text-xs font-medium text-slate-500 block mb-0.5">Số thẻ BHYT</span>
                  <span className="font-mono text-sm font-semibold text-slate-900 tabular-nums">
                    {hasCard ? healthInsurance.cardNumber : "Chưa cập nhật"}
                  </span>
                </div>
                <div className="sm:col-span-5">
                  <span className="text-xs font-medium text-slate-500 block mb-0.5">Nơi ĐK KCB ban đầu</span>
                  <span className="text-sm font-semibold text-slate-900 block leading-snug">
                    {healthInsurance?.initialHospital || "Chưa cập nhật"}
                  </span>
                </div>
                <div className="sm:col-span-3">
                  <span className="text-xs font-medium text-slate-500 block mb-0.5">Hạn sử dụng</span>
                  <span className="text-sm font-semibold text-slate-900 tabular-nums">
                    {formatDateVN(healthInsurance?.expirationDate)}
                  </span>
                </div>
              </div>
            </div>

            {/* CẢNH BÁO VÀNG KHI CHƯA CÓ HOẶC HẾT HẠN BHYT (KHÔNG CHẶN LẬP & IN) */}
            {needsBhytWarning && (
              <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-300 flex items-start gap-3 text-xs text-amber-900">
                <AlertTriangle className="w-5 h-5 text-amber-600 shrink-0 mt-0.5" />
                <div className="space-y-0.5">
                  <p className="font-bold">
                    {!hasCard
                      ? "Cảnh báo: Sinh viên chưa có thông tin thẻ BHYT"
                      : "Cảnh báo: Thẻ BHYT của sinh viên đã hết hạn"}
                  </p>
                  <p className="text-[11px] text-amber-800 leading-relaxed">
                    {!hasCard
                      ? "Sinh viên chưa cập nhật thẻ BHYT trên hệ thống. Chuyên gia tâm lý vẫn có thể lập và in phiếu đề xuất, đồng thời nhắc sinh viên bổ sung thông tin thẻ khi đi khám chuyên khoa."
                      : "Thẻ BHYT đã hết hạn sử dụng. Chuyên gia tâm lý vẫn có thể lập và in phiếu đề xuất, đồng thời lưu ý sinh viên gia hạn thẻ hoặc chuẩn bị chi phí tự túc khi khám chuyên khoa."}
                  </p>
                </div>
              </div>
            )}

            {/* LỖI TỪ BE NẾU CÓ */}
            {apiError && (
              <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-xs text-red-700 font-medium">
                {apiError}
              </div>
            )}

            {/* CƠ SỞ CHUYÊN KHOA GỢI Ý & THỜI GIAN */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label
                  htmlFor="targetHospital"
                  className="block text-xs font-bold text-slate-700 uppercase tracking-wider mb-1.5"
                >
                  Cơ sở / Bệnh viện chuyên khoa gợi ý <span className="text-red-500">*</span>
                </label>
                <div className="relative">
                  <Building2 className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    id="targetHospital"
                    type="text"
                    maxLength={150}
                    value={form.targetHospital}
                    onChange={(e) => handleChange("targetHospital", e.target.value)}
                    disabled={submitting}
                    placeholder="VD: BV Tâm thần TP.HCM..."
                    className={`w-full h-11 pl-10 pr-3.5 text-sm rounded-xl border transition-all focus:outline-none focus:ring-2 focus:ring-blue-500/20 ${
                      errors.targetHospital
                        ? "border-red-400 bg-red-50/30 text-red-900 focus:border-red-500 focus:ring-red-500/20"
                        : "border-slate-300 bg-white text-slate-800 focus:border-blue-600"
                    }`}
                  />
                </div>
                {errors.targetHospital && (
                  <p className="mt-1 text-xs text-red-600 font-medium">{errors.targetHospital}</p>
                )}
              </div>

              <div>
                <label
                  htmlFor="transferredAt"
                  className="block text-xs font-bold text-slate-700 uppercase tracking-wider mb-1.5"
                >
                  Thời gian lập phiếu đề xuất
                </label>
                <div className="relative">
                  <Clock className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    id="transferredAt"
                    type="datetime-local"
                    value={form.transferredAt}
                    onChange={(e) => handleChange("transferredAt", e.target.value)}
                    disabled={submitting}
                    className="w-full h-11 pl-10 pr-3.5 text-sm rounded-xl border border-slate-300 bg-white text-slate-800 tabular-nums focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                  />
                </div>
              </div>
            </div>

            {/* TÌNH TRẠNG TÂM LÝ HIỆN TẠI */}
            <div>
              <label
                htmlFor="currentCondition"
                className="block text-xs font-bold text-slate-700 uppercase tracking-wider mb-1.5"
              >
                Tình trạng tâm lý hiện tại của sinh viên <span className="text-red-500">*</span>
              </label>
              <textarea
                id="currentCondition"
                rows={3}
                value={form.currentCondition}
                onChange={(e) => handleChange("currentCondition", e.target.value)}
                disabled={submitting}
                placeholder="Mô tả biểu hiện tâm lý, cảm xúc, giấc ngủ, mức độ lo âu/trầm cảm ghi nhận được..."
                className={`w-full px-3 py-2 text-sm rounded-lg border transition-colors focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 ${
                  errors.currentCondition
                    ? "border-red-400 bg-red-50/30 text-red-900"
                    : "border-slate-300 bg-white text-slate-800 focus:border-blue-500"
                }`}
              />
              {errors.currentCondition && (
                <p className="mt-1 text-xs text-red-600 font-medium">{errors.currentCondition}</p>
              )}
            </div>

            {/* LÝ DO ĐỀ XUẤT KHÁM CHUYÊN SÂU */}
            <div>
              <label
                htmlFor="transferReason"
                className="block text-xs font-bold text-slate-700 uppercase tracking-wider mb-1.5"
              >
                Lý do đề xuất khám chuyên sâu <span className="text-red-500">*</span>
              </label>
              <textarea
                id="transferReason"
                rows={3}
                value={form.transferReason}
                onChange={(e) => handleChange("transferReason", e.target.value)}
                disabled={submitting}
                placeholder="Nêu rõ lý do chuyên môn cần thăm khám chuyên khoa Tâm lý / Tâm thần..."
                className={`w-full px-3 py-2 text-sm rounded-lg border transition-colors focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 ${
                  errors.transferReason
                    ? "border-red-400 bg-red-50/30 text-red-900"
                    : "border-slate-300 bg-white text-slate-800 focus:border-blue-500"
                }`}
              />
              {errors.transferReason && (
                <p className="mt-1 text-xs text-red-600 font-medium">{errors.transferReason}</p>
              )}
            </div>
          </div>

          {/* FOOTER */}
          <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5 shrink-0">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-all duration-200 disabled:opacity-50"
            >
              Hủy bỏ
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] disabled:opacity-50 rounded-xl transition-all duration-200 shadow-cta"
            >
              {submitting ? (
                <>
                  <div className="w-3.5 h-3.5 border-2 border-white border-t-transparent rounded-full animate-spin" />
                  <span>Đang xác nhận...</span>
                </>
              ) : (
                <>
                  <Send className="w-4 h-4" />
                  <span>Xác nhận lập phiếu đề xuất</span>
                </>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>,
    document.body
  );
}
