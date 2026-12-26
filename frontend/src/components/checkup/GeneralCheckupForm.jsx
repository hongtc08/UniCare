import { Activity, Brain, ShieldAlert } from "lucide-react";

const PRIORITY_OPTIONS = [
  {
    value: "LOW",
    label: "Thấp",
    desc: "Ổn định, tự theo dõi",
    dotClass: "bg-emerald-500",
    activeClass: "border-emerald-400 bg-emerald-50/90 text-emerald-900 ring-2 ring-emerald-400/25",
  },
  {
    value: "MEDIUM",
    label: "Trung bình",
    desc: "Cần theo dõi định kỳ",
    dotClass: "bg-amber-500",
    activeClass: "border-amber-400 bg-amber-50/90 text-amber-900 ring-2 ring-amber-400/25",
  },
  {
    value: "HIGH",
    label: "Ưu tiên cao",
    desc: "Cần CTSV phối hợp hỗ trợ",
    dotClass: "bg-orange-500",
    activeClass: "border-orange-400 bg-orange-50/90 text-orange-900 ring-2 ring-orange-400/25",
  },
  {
    value: "CRITICAL",
    label: "Khẩn cấp",
    desc: "Cần can thiệp ngay lập tức",
    dotClass: "bg-rose-500",
    activeClass: "border-rose-400 bg-rose-50/90 text-rose-900 ring-2 ring-rose-400/25",
  },
];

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

        {/* TRƯỜNG 4: MỨC ĐỘ ƯU TIÊN HỖ TRỢ */}
        <div>
          <span className="block text-xs font-bold text-slate-700 uppercase tracking-wider mb-2">
            Mức độ ưu tiên hỗ trợ{" "}
            {!isReadOnly && <span className="text-red-500">*</span>}
          </span>
          <div
            className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-2.5"
            role="radiogroup"
            aria-label="Mức độ ưu tiên hỗ trợ"
          >
            {PRIORITY_OPTIONS.map((option) => {
              const selected = String(formData.priorityLevel || "").toUpperCase() === option.value;
              return (
                <button
                  key={option.value}
                  type="button"
                  role="radio"
                  aria-checked={selected}
                  disabled={isReadOnly}
                  onClick={() => handleChange("priorityLevel", option.value)}
                  className={`p-3 rounded-xl border text-left transition-all flex flex-col gap-1 ${
                    selected
                      ? option.activeClass
                      : isReadOnly
                      ? "border-slate-200 bg-slate-50 text-slate-400 cursor-not-allowed opacity-70"
                      : errors.priorityLevel
                      ? "border-red-300 bg-red-50/20 text-slate-700 hover:border-red-400 cursor-pointer"
                      : "border-slate-200/90 bg-white text-slate-700 hover:border-sky-300 hover:bg-sky-50/40 cursor-pointer"
                  }`}
                >
                  <span className="inline-flex items-center gap-2 text-sm font-bold">
                    <span className={`w-2.5 h-2.5 rounded-full shrink-0 ${option.dotClass}`} />
                    <span>{option.label}</span>
                  </span>
                  <span className="text-[11px] opacity-80 leading-snug">{option.desc}</span>
                </button>
              );
            })}
          </div>
          {errors.priorityLevel && (
            <p className="mt-1.5 text-xs text-red-600 font-medium flex items-center gap-1">
              <ShieldAlert className="w-3.5 h-3.5 shrink-0" />
              {errors.priorityLevel}
            </p>
          )}
        </div>

        {/* TRƯỜNG 5: ĐỀ XUẤT HỖ TRỢ TỪ NHÀ TRƯỜNG / PHÒNG CTSV */}
        <div>
          <label
            htmlFor="schoolSupportSuggestion"
            className="block text-xs font-bold text-slate-700 uppercase tracking-wider mb-1.5"
          >
            Đề xuất hỗ trợ từ nhà trường / Phòng CTSV{" "}
            <span className="font-normal normal-case text-slate-400">(tùy chọn)</span>
          </label>
          <textarea
            id="schoolSupportSuggestion"
            name="schoolSupportSuggestion"
            rows={2}
            value={formData.schoolSupportSuggestion || ""}
            onChange={(e) => handleChange("schoolSupportSuggestion", e.target.value)}
            disabled={isReadOnly}
            placeholder={
              isReadOnly
                ? "Không có đề xuất hỗ trợ đặc biệt từ nhà trường"
                : "Ví dụ: Nhờ cố vấn học tập hỗ trợ theo dõi chuyên cần, cân nhắc gia hạn lịch nộp đồ án..."
            }
            className={`w-full px-3.5 py-2.5 text-sm rounded-xl border transition-all focus:outline-none focus:ring-2 focus:ring-blue-500/20 ${
              isReadOnly
                ? "bg-slate-100 text-slate-700 border-slate-200 cursor-not-allowed resize-none"
                : "border-slate-300 bg-white text-slate-800 hover:border-slate-400 focus:border-blue-600"
            }`}
          />
          <p className="mt-1 text-[11px] text-slate-500">
            Nội dung này sẽ được chuyển tới Phòng CTSV để phối hợp hỗ trợ sinh viên sau khi hoàn tất phiếu.
          </p>
        </div>
      </div>
    </div>
  );
}
