import { useNavigate } from "react-router-dom";
import {
  Sparkles,
  TrendingUp,
  HeartHandshake,
  AlertTriangle,
  RefreshCw,
  CalendarPlus,
  Info,
} from "lucide-react";

const RECOMMENDATION_BADGES = {
  OPTIONAL: {
    label: "Mức độ nhẹ · Tự theo dõi",
    className: "bg-emerald-50 text-emerald-700 border-emerald-200",
  },
  RECOMMENDED: {
    label: "Khuyến nghị đặt lịch tư vấn",
    className: "bg-amber-50 text-amber-800 border-amber-200",
  },
  URGENT: {
    label: "Ưu tiên đặt lịch tư vấn sớm",
    className: "bg-rose-50 text-rose-700 border-rose-200",
  },
};

/**
 * Thẻ hiển thị kết quả Phân tích AI cho bài test DASS-21 (Contract A - dùng chung FE1 & FE2).
 *
 * @param {Object} props
 * @param {Object|null} props.analysis
 * @param {Function} [props.onReanalyze]
 * @param {boolean} [props.loading=false]
 * @param {boolean} [props.showBookingButton=true]
 */
export default function AiAnalysisCard({
  analysis,
  onReanalyze,
  loading = false,
  showBookingButton = true,
}) {
  const navigate = useNavigate();

  if (!analysis) return null;

  const levelKey = String(analysis.recommendationLevel || "OPTIONAL").toUpperCase();
  const badge = RECOMMENDATION_BADGES[levelKey] || RECOMMENDATION_BADGES.OPTIONAL;
  const shouldSuggestBooking =
    showBookingButton && (levelKey === "RECOMMENDED" || levelKey === "URGENT");

  return (
    <section
      className="bg-white rounded-xl border border-indigo-200/80 shadow-xs overflow-hidden"
      aria-label="Phân tích AI DASS-21"
    >
      {/* Header */}
      <div className="px-4 py-3 border-b border-indigo-100 bg-indigo-50/50 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <div className="p-1.5 rounded-lg bg-indigo-100 text-indigo-700">
            <Sparkles className="w-4 h-4" />
          </div>
          <div>
            <h3 className="text-xs font-bold text-indigo-950">Phân tích sàng lọc AI</h3>
            {analysis.analyzedAt && (
              <p className="text-[11px] text-slate-500">
                Cập nhật: {new Date(analysis.analyzedAt).toLocaleString("vi-VN")}
              </p>
            )}
          </div>
        </div>

        <span
          className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold border ${badge.className}`}
        >
          {badge.label}
        </span>
      </div>

      {/* Fallback Banner */}
      {analysis.isFallback && (
        <div className="px-4 py-2.5 bg-amber-50 border-b border-amber-200/80 flex flex-wrap items-center justify-between gap-2 text-xs text-amber-900">
          <span className="inline-flex items-center gap-1.5 font-medium">
            <AlertTriangle className="w-3.5 h-3.5 text-amber-600 shrink-0" />
            Nhận xét dự phòng (Hệ thống AI tạm bận)
          </span>
          {onReanalyze && (
            <button
              type="button"
              onClick={onReanalyze}
              disabled={loading}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md text-[11px] font-semibold bg-white border border-amber-300 text-amber-800 hover:bg-amber-100/70 disabled:opacity-50 transition-colors"
            >
              <RefreshCw className={`w-3 h-3 ${loading ? "animate-spin" : ""}`} />
              <span>{loading ? "Đang phân tích..." : "Thử phân tích lại bằng AI"}</span>
            </button>
          )}
        </div>
      )}

      {/* 3 Khối nội dung */}
      <div className="p-4 space-y-3 text-xs text-slate-700">
        <div className="p-3 rounded-lg bg-slate-50 border border-slate-100 space-y-1">
          <p className="font-bold text-slate-800 flex items-center gap-1.5 text-[11px] uppercase tracking-wider">
            <Sparkles className="w-3.5 h-3.5 text-indigo-600" />
            Nhận xét tổng quan
          </p>
          <p className="leading-relaxed text-slate-700">{analysis.overview || "—"}</p>
        </div>

        <div className="p-3 rounded-lg bg-slate-50 border border-slate-100 space-y-1">
          <p className="font-bold text-slate-800 flex items-center gap-1.5 text-[11px] uppercase tracking-wider">
            <TrendingUp className="w-3.5 h-3.5 text-blue-600" />
            Xu hướng cảm xúc
          </p>
          <p className="leading-relaxed text-slate-700">{analysis.emotionalTrend || "—"}</p>
        </div>

        <div className="p-3 rounded-lg bg-slate-50 border border-slate-100 space-y-1">
          <p className="font-bold text-slate-800 flex items-center gap-1.5 text-[11px] uppercase tracking-wider">
            <HeartHandshake className="w-3.5 h-3.5 text-emerald-600" />
            Gợi ý tự chăm sóc
          </p>
          <p className="leading-relaxed text-slate-700">{analysis.selfCareAdvice || "—"}</p>
        </div>

        {/* Nút đặt lịch nếu cần */}
        {shouldSuggestBooking && (
          <div className="pt-1">
            <button
              type="button"
              onClick={() => navigate("/lich-kham")}
              className="w-full inline-flex items-center justify-center gap-2 px-4 py-2 rounded-lg text-xs font-bold text-white bg-indigo-600 hover:bg-indigo-700 transition-colors shadow-xs"
            >
              <CalendarPlus className="w-4 h-4" />
              <span>Đặt lịch tư vấn tâm lý ngay</span>
            </button>
          </div>
        )}

        {/* Khuyến cáo */}
        <p className="pt-1 flex items-start gap-1.5 text-[11px] text-slate-500 italic">
          <Info className="w-3.5 h-3.5 shrink-0 mt-0.5 text-slate-400" />
          <span>
            {analysis.disclaimer ||
              "Chỉ mang tính sàng lọc tham khảo, không thay thế chẩn đoán y khoa."}
          </span>
        </p>
      </div>
    </section>
  );
}
