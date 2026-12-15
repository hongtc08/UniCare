import { Activity, ShieldCheck, Brain } from "lucide-react";

/**
 * Form Phiếu tư vấn tâm lý (v2.2).
 * Tương thích với CreateMedicalCheckupRequest & UpdateMedicalCheckupRequest của Spring Boot.
 *
 * @param {Object} props
 * @param {Object} props.formData
 * @param {Function} props.onChange - (fieldName, value) => void
 * @param {boolean} [props.isReadOnly=false] - Trạng thái khóa cứng khi phiếu đã COMPLETED
 * @param {Object} [props.errors={}] - Đối tượng chứa lỗi validation
 */
export default function GeneralCheckupForm({
  formData = {},
  onChange,
  isReadOnly = false,
  errors = {},
}) {
  const handleChange = (field, value) => {
    if (isReadOnly || !onChange) return;
    onChange(field, value);
  };

  const headerStyle = {
    backgroundColor: "var(--service-psy-bg)",
    borderColor: "var(--service-psy-border)",
  };

  const iconBoxStyle = {
    backgroundColor: "#ffffff",
    color: "var(--service-psy-text)",
    border: "1px solid var(--service-psy-border)",
  };

  const psyBadgeStyle = {
    backgroundColor: "var(--service-psy-bg)",
    color: "var(--service-psy-text)",
    borderColor: "var(--service-psy-border)",
  };

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
      {/* HEADER PHIẾU TƯ VẤN TÂM LÝ — Tím pastel chuẩn */}
      <div className="px-6 py-4 border-b border-purple-100 bg-purple-50/70 rounded-t-2xl flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-xl bg-white border border-purple-100 text-purple-600 shadow-xs flex items-center justify-center shrink-0">
            <Brain className="w-5 h-5" />
          </div>
          <h2 className="text-[15px] font-bold text-purple-950">
            Nội dung Phiếu tư vấn tâm lý
          </h2>
        </div>

        {!isReadOnly && (
          <span className="text-xs text-amber-700 bg-amber-50 border border-amber-200/80 px-2.5 py-1 rounded-md font-medium">
            * Bắt buộc khi Hoàn tất buổi tư vấn
          </span>
        )}
      </div>

      <div className="p-5 space-y-5">
        {/* TRƯỜNG 1: TÌNH TRẠNG / BIỂU HIỆN TÂM LÝ */}
        <div>
          <label
            htmlFor="symptoms"
            className="block text-xs font-bold text-slate-700 uppercase tracking-wider mb-1.5"
          >
            Tình trạng / Biểu hiện tâm lý{" "}
            {!isReadOnly && <span className="text-red-500">*</span>}
          </label>
          <textarea
            id="symptoms"
            name="symptoms"
            rows={3}
            value={formData.symptoms || ""}
            onChange={(e) => handleChange("symptoms", e.target.value)}
            disabled={isReadOnly}
            placeholder={
              isReadOnly
                ? "Không ghi nhận biểu hiện tâm lý"
                : "Ghi nhận trạng thái cảm xúc, hành vi, giấc ngủ, áp lực học tập/gia đình..."
            }
            className={`w-full px-3.5 py-2.5 text-sm rounded-xl border transition-all focus:outline-none focus:ring-2 focus:ring-blue-500/20 ${
              isReadOnly
                ? "bg-slate-100 text-slate-700 border-slate-200 cursor-not-allowed resize-none"
                : errors.symptoms
                ? "border-red-400 bg-red-50/30 text-red-900 focus:border-red-500 focus:ring-red-500/20"
                : "border-slate-300 bg-white text-slate-800 hover:border-slate-400 focus:border-blue-600"
            }`}
          />
          {errors.symptoms && (
            <p className="mt-1 text-xs text-red-600 font-medium flex items-center gap-1">
              <Activity className="w-3.5 h-3.5" />
              {errors.symptoms}
            </p>
          )}
        </div>

        {/* TRƯỜNG 2: TÓM TẮT NỘI DUNG BUỔI TƯ VẤN */}
        <div>
          <label
            htmlFor="diagnosisNotes"
            className="block text-xs font-bold text-slate-700 uppercase tracking-wider mb-1.5"
          >
            Tóm tắt nội dung buổi tư vấn{" "}
            {!isReadOnly && <span className="text-red-500">*</span>}
          </label>
          <textarea
            id="diagnosisNotes"
            name="diagnosisNotes"
            rows={3}
            value={formData.diagnosisNotes || ""}
            onChange={(e) => handleChange("diagnosisNotes", e.target.value)}
            disabled={isReadOnly}
            placeholder={
              isReadOnly
                ? "Không có tóm tắt buổi tư vấn"
                : "Tóm tắt nội dung trao đổi, đánh giá mức độ căng thẳng và nhận định chuyên môn..."
            }
            className={`w-full px-3.5 py-2.5 text-sm rounded-xl border transition-all focus:outline-none focus:ring-2 focus:ring-blue-500/20 ${
              isReadOnly
                ? "bg-slate-100 text-slate-700 border-slate-200 cursor-not-allowed resize-none"
                : errors.diagnosisNotes
                ? "border-red-400 bg-red-50/30 text-red-900 focus:border-red-500 focus:ring-red-500/20"
                : "border-slate-300 bg-white text-slate-800 hover:border-slate-400 focus:border-blue-600"
            }`}
          />
          {errors.diagnosisNotes && (
            <p className="mt-1 text-xs text-red-600 font-medium flex items-center gap-1">
              <Activity className="w-3.5 h-3.5" />
              {errors.diagnosisNotes}
            </p>
          )}
        </div>

        {/* TRƯỜNG 3: ĐỀ XUẤT HƯỚNG GIẢI TỎA / HỖ TRỢ */}
        <div>
          <label
            htmlFor="treatmentSuggestions"
            className="block text-xs font-bold text-slate-700 uppercase tracking-wider mb-1.5"
          >
            Đề xuất hướng giải tỏa cảm xúc / hỗ trợ{" "}
            {!isReadOnly && <span className="text-red-500">*</span>}
          </label>
          <textarea
            id="treatmentSuggestions"
            name="treatmentSuggestions"
            rows={3}
            value={formData.treatmentSuggestions || ""}
            onChange={(e) => handleChange("treatmentSuggestions", e.target.value)}
            disabled={isReadOnly}
            placeholder={
              isReadOnly
                ? "Không ghi nhận đề xuất hướng giải tỏa"
                : "Các phương pháp thư giãn, bài tập hít thở, lịch sinh hoạt, hẹn tái tư vấn..."
            }
            className={`w-full px-3.5 py-2.5 text-sm rounded-xl border transition-all focus:outline-none focus:ring-2 focus:ring-blue-500/20 ${
              isReadOnly
                ? "bg-slate-100 text-slate-700 border-slate-200 cursor-not-allowed resize-none"
                : errors.treatmentSuggestions
                ? "border-red-400 bg-red-50/30 text-red-900 focus:border-red-500 focus:ring-red-500/20"
                : "border-slate-300 bg-white text-slate-800 hover:border-slate-400 focus:border-blue-600"
            }`}
          />
          {errors.treatmentSuggestions && (
            <p className="mt-1 text-xs text-red-600 font-medium flex items-center gap-1">
              <Activity className="w-3.5 h-3.5" />
              {errors.treatmentSuggestions}
            </p>
          )}
        </div>
      </div>
    </div>
  );
}
