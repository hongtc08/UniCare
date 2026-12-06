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
    <div className="bg-white rounded-xl border border-slate-200/90 shadow-xs overflow-hidden">
      {/* HEADER PHIẾU TƯ VẤN TÂM LÝ */}
      <div
        className="px-5 py-4 border-b flex flex-wrap items-center justify-between gap-3"
        style={headerStyle}
      >
        <div className="flex items-center gap-2.5">
          <div className="p-2 rounded-lg" style={iconBoxStyle}>
            <Brain className="w-5 h-5" />
          </div>
          <div>
            <h2
              className="text-sm font-bold text-slate-800"
              style={{ color: "var(--service-psy-text)" }}
            >
              Nội dung Phiếu tư vấn tâm lý
            </h2>
            <p className="text-[11px] text-slate-500">
              Ghi nhận biểu hiện tâm lý, tóm tắt buổi tư vấn và đề xuất hướng giải tỏa cho sinh viên
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200">
            <ShieldCheck className="w-3.5 h-3.5 text-blue-600" />
            THEO LỊCH HẸN
          </span>
          <span
            className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md text-xs font-semibold border"
            style={psyBadgeStyle}
          >
            <Brain className="w-3.5 h-3.5" />
            Tư vấn tâm lý
          </span>
        </div>
      </div>

      <div className="p-5 space-y-5">
        {/* TRƯỜNG 1: TÌNH TRẠNG / BIỂU HIỆN TÂM LÝ */}
        <div>
          <div className="flex items-center justify-between mb-1.5">
            <label
              htmlFor="symptoms"
              className="block text-xs font-bold text-slate-700 uppercase tracking-wider"
            >
              Tình trạng / Biểu hiện tâm lý{" "}
              {!isReadOnly && <span className="text-red-500">*</span>}
            </label>
            {!isReadOnly && (
              <span className="text-[11px] text-amber-600 font-medium">
                * Bắt buộc khi Hoàn tất buổi tư vấn
              </span>
            )}
          </div>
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
            className={`w-full px-3 py-2 text-sm rounded-lg border transition-colors focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 ${
              isReadOnly
                ? "bg-slate-100 text-slate-700 border-slate-200 cursor-not-allowed resize-none"
                : errors.symptoms
                ? "border-red-400 bg-red-50/30 text-red-900 focus:border-red-500"
                : "border-slate-300 bg-white text-slate-800 hover:border-slate-400 focus:border-blue-500"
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
          <div className="flex items-center justify-between mb-1.5">
            <label
              htmlFor="diagnosisNotes"
              className="block text-xs font-bold text-slate-700 uppercase tracking-wider"
            >
              Tóm tắt nội dung buổi tư vấn{" "}
              {!isReadOnly && <span className="text-red-500">*</span>}
            </label>
            {!isReadOnly && (
              <span className="text-[11px] text-amber-600 font-medium">
                * Bắt buộc khi Hoàn tất buổi tư vấn
              </span>
            )}
          </div>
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
            className={`w-full px-3 py-2 text-sm rounded-lg border transition-colors focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 ${
              isReadOnly
                ? "bg-slate-100 text-slate-700 border-slate-200 cursor-not-allowed resize-none"
                : errors.diagnosisNotes
                ? "border-red-400 bg-red-50/30 text-red-900 focus:border-red-500"
                : "border-slate-300 bg-white text-slate-800 hover:border-slate-400 focus:border-blue-500"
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
          <div className="flex items-center justify-between mb-1.5">
            <label
              htmlFor="treatmentSuggestions"
              className="block text-xs font-bold text-slate-700 uppercase tracking-wider"
            >
              Đề xuất hướng giải tỏa cảm xúc / hỗ trợ{" "}
              {!isReadOnly && <span className="text-red-500">*</span>}
            </label>
            {!isReadOnly && (
              <span className="text-[11px] text-amber-600 font-medium">
                * Bắt buộc khi Hoàn tất buổi tư vấn
              </span>
            )}
          </div>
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
            className={`w-full px-3 py-2 text-sm rounded-lg border transition-colors focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 ${
              isReadOnly
                ? "bg-slate-100 text-slate-700 border-slate-200 cursor-not-allowed resize-none"
                : errors.treatmentSuggestions
                ? "border-red-400 bg-red-50/30 text-red-900 focus:border-red-500"
                : "border-slate-300 bg-white text-slate-800 hover:border-slate-400 focus:border-blue-500"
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
