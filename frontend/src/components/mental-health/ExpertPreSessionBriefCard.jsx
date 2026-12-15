import {
  AlertTriangle,
  Brain,
  ClipboardList,
  HelpCircle,
  MessageSquareQuote,
  Sparkles,
} from "lucide-react";

const RECOMMENDATION_STYLES = {
  URGENT: {
    label: "Ưu tiên theo dõi",
    className: "bg-rose-100 text-rose-800 border border-rose-200",
  },
  RECOMMENDED: {
    label: "Cần lưu ý",
    className: "bg-amber-100 text-amber-800 border border-amber-200",
  },
  OPTIONAL: {
    label: "Theo dõi định kỳ",
    className: "bg-emerald-100 text-emerald-800 border border-emerald-200",
  },
};

const DEFAULT_DISCLAIMER =
  "Chỉ mang tính sàng lọc tham khảo, không thay thế chẩn đoán y khoa.";

const normalizeStringList = (value) => {
  if (!Array.isArray(value)) return [];
  return value
    .map((item) => (typeof item === "string" ? item.trim() : ""))
    .filter(Boolean);
};

/**
 * Thẻ AI Pre-session Brief dành riêng cho Chuyên gia tâm lý (UC-08) & Phòng CTSV (UC-13.C).
 * Viết theo hướng null-safe: tự động fallback sang overview khi dữ liệu cũ chưa có expertBrief.
 */
const ExpertPreSessionBriefCard = ({
  analysis = null,
  appointmentReason = null,
  loading = false,
}) => {
  const recommendationKey =
    typeof analysis?.recommendationLevel === "string"
      ? analysis.recommendationLevel.toUpperCase()
      : null;
  const recommendationMeta = recommendationKey
    ? RECOMMENDATION_STYLES[recommendationKey] || null
    : null;

  const riskFlags = normalizeStringList(analysis?.riskFlags);
  const expertBrief = normalizeStringList(analysis?.expertBrief);
  const suggestedQuestions = normalizeStringList(analysis?.suggestedQuestions);
  const trimmedReason =
    typeof appointmentReason === "string" ? appointmentReason.trim() : "";
  const disclaimer =
    typeof analysis?.disclaimer === "string" && analysis.disclaimer.trim()
      ? analysis.disclaimer.trim()
      : DEFAULT_DISCLAIMER;

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
      {/* Header pastel chuẩn Phương án B */}
      <div className="bg-gradient-to-r from-indigo-50/80 via-purple-50/50 to-white border-b border-indigo-100 rounded-t-2xl px-5 py-3.5 flex flex-wrap items-center justify-between gap-2.5">
        <div className="flex items-center gap-3 min-w-0">
          <div className="w-9 h-9 rounded-xl bg-white border border-indigo-100 text-indigo-600 shadow-xs flex items-center justify-center shrink-0">
            <Sparkles className="w-4 h-4" />
          </div>
          <div className="min-w-0">
            <h3 className="text-[15px] font-bold text-indigo-950 leading-snug">
              AI Pre-session Brief — Tóm tắt trước buổi tư vấn
            </h3>
            <p className="text-xs text-slate-500 mt-0.5">
              Hỗ trợ Chuyên gia tâm lý nắm trọng tâm phiên 30 phút
            </p>
          </div>
        </div>

        {!loading && analysis && (
          <div className="flex items-center gap-2 flex-wrap">
            {recommendationMeta && (
              <span
                className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold ${recommendationMeta.className}`}
              >
                {recommendationMeta.label}
              </span>
            )}
            {analysis?.isFallback === true && (
              <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium bg-slate-100 text-slate-600 border border-slate-200">
                Dự phòng
              </span>
            )}
          </div>
        )}
      </div>

      {/* Body */}
      <div className="p-5 space-y-4">
        {loading ? (
          <div className="space-y-3 animate-pulse" aria-busy="true">
            <div className="h-4 bg-slate-200/80 rounded-lg w-2/3" />
            <div className="h-16 bg-slate-100 rounded-xl w-full" />
            <div className="space-y-2">
              <div className="h-3.5 bg-slate-200/70 rounded w-full" />
              <div className="h-3.5 bg-slate-200/70 rounded w-5/6" />
              <div className="h-3.5 bg-slate-200/70 rounded w-4/6" />
            </div>
          </div>
        ) : !analysis ? (
          <div className="space-y-3">
            {trimmedReason && (
              <div className="bg-slate-50 border border-slate-200/80 rounded-xl px-3.5 py-2.5 flex items-start gap-2.5">
                <MessageSquareQuote className="w-4 h-4 text-slate-500 shrink-0 mt-0.5" />
                <div className="text-sm text-slate-700 leading-relaxed">
                  <span className="text-xs font-semibold text-slate-500 uppercase tracking-wide mr-1.5">
                    Lý do đặt hẹn:
                  </span>
                  {trimmedReason}
                </div>
              </div>
            )}
            <div className="rounded-xl bg-slate-50/80 border border-dashed border-slate-200 px-4 py-4 text-center text-sm text-slate-500">
              Sinh viên chưa có bài test DASS-21 / phân tích AI gần đây.
            </div>
          </div>
        ) : (
          <>
            {/* Khối 1: Cờ cảnh báo rủi ro */}
            {riskFlags.length > 0 && (
              <div className="bg-rose-50 border border-rose-200 border-l-4 border-l-rose-500 rounded-xl p-3.5 text-rose-800 space-y-2">
                <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wide text-rose-700">
                  <AlertTriangle className="w-4 h-4 shrink-0 text-rose-600" />
                  <span>Cờ cảnh báo rủi ro ({riskFlags.length})</span>
                </div>
                <ul className="list-disc pl-5 space-y-1 text-sm leading-relaxed text-rose-900">
                  {riskFlags.map((flag, idx) => (
                    <li key={`risk-${idx}`}>{flag}</li>
                  ))}
                </ul>
              </div>
            )}

            {/* Khối 2: Lý do đặt hẹn hiện tại */}
            {trimmedReason && (
              <div className="bg-slate-50 border border-slate-200/80 rounded-xl px-3.5 py-2.5 flex items-start gap-2.5">
                <MessageSquareQuote className="w-4 h-4 text-indigo-500 shrink-0 mt-0.5" />
                <div className="text-sm text-slate-800 leading-relaxed">
                  <span className="text-xs font-semibold text-slate-500 uppercase tracking-wide mr-1.5">
                    Lý do đặt hẹn:
                  </span>
                  {trimmedReason}
                </div>
              </div>
            )}

            {/* Khối 3: Tóm tắt cụm triệu chứng nổi bật (fallback sang overview nếu dữ liệu cũ) */}
            <div className="space-y-2">
              <div className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wide text-slate-500">
                <ClipboardList className="w-3.5 h-3.5 text-indigo-500" />
                <span>Tóm tắt cụm triệu chứng nổi bật</span>
              </div>
              {expertBrief.length > 0 ? (
                <ul className="list-disc pl-5 space-y-1.5 text-sm text-slate-800 leading-relaxed">
                  {expertBrief.map((bullet, idx) => (
                    <li key={`brief-${idx}`}>{bullet}</li>
                  ))}
                </ul>
              ) : (
                <div className="space-y-1.5 text-sm text-slate-800 leading-relaxed">
                  {analysis?.overview && <p>{analysis.overview}</p>}
                  {analysis?.emotionalTrend && (
                    <p className="text-slate-600">{analysis.emotionalTrend}</p>
                  )}
                </div>
              )}
            </div>

            {/* Khối 4: Câu hỏi gợi mở cho phiên 30 phút */}
            {suggestedQuestions.length > 0 && (
              <div className="space-y-2 pt-1">
                <div className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wide text-slate-500">
                  <HelpCircle className="w-3.5 h-3.5 text-purple-500" />
                  <span>Câu hỏi gợi mở cho phiên 30 phút</span>
                </div>
                <ol className="space-y-2">
                  {suggestedQuestions.map((question, idx) => (
                    <li
                      key={`q-${idx}`}
                      className="flex items-start gap-2.5 text-sm text-slate-800 leading-relaxed bg-indigo-50/40 border border-indigo-100/80 rounded-xl px-3.5 py-2.5"
                    >
                      <span className="inline-flex items-center justify-center w-5 h-5 rounded-full bg-indigo-100 text-indigo-700 text-xs font-bold shrink-0 mt-0.5 tabular-nums">
                        {idx + 1}
                      </span>
                      <span>{question}</span>
                    </li>
                  ))}
                </ol>
              </div>
            )}
          </>
        )}

        {/* Footer khuyến cáo bắt buộc */}
        <div className="flex items-center gap-1.5 text-xs text-slate-500 border-t border-slate-100 pt-3">
          <Brain className="w-3.5 h-3.5 text-slate-400 shrink-0" />
          <span>{disclaimer}</span>
        </div>
      </div>
    </div>
  );
};

export default ExpertPreSessionBriefCard;
