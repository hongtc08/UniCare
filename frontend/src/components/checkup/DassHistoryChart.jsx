import { useCallback, useState, useMemo } from "react";
import { Brain, AlertTriangle, RefreshCw, TrendingUp } from "lucide-react";

const SCALES = [
  {
    key: "depression",
    scoreField: "depressionScore",
    levelField: "depressionLevel",
    label: "Trầm cảm",
    color: "#7c3aed",
    dotClass: "bg-violet-600",
  },
  {
    key: "anxiety",
    scoreField: "anxietyScore",
    levelField: "anxietyLevel",
    label: "Lo âu",
    color: "#2563eb",
    dash: "7 5",
    dotClass: "bg-blue-600",
  },
  {
    key: "stress",
    scoreField: "stressScore",
    levelField: "stressLevel",
    label: "Căng thẳng",
    color: "#ea580c",
    dash: "2 10",
    dotClass: "bg-orange-600",
  },
];

const SEVERITY_MAP = {
  NORMAL: {
    label: "Bình thường",
    badgeClass: "bg-emerald-50 text-emerald-700 border-emerald-200",
    cardClass: "bg-gradient-to-br from-white to-emerald-50/70 border-emerald-200/80 border-l-4 border-l-emerald-500",
  },
  MILD: {
    label: "Nhẹ",
    badgeClass: "bg-sky-50 text-sky-700 border-sky-200",
    cardClass: "bg-gradient-to-br from-white to-sky-50/70 border-sky-200/80 border-l-4 border-l-sky-500",
  },
  MODERATE: {
    label: "Vừa",
    badgeClass: "bg-amber-50 text-amber-700 border-amber-200",
    cardClass: "bg-gradient-to-br from-white to-amber-50/70 border-amber-200/80 border-l-4 border-l-amber-500",
  },
  SEVERE: {
    label: "Nặng",
    badgeClass: "bg-orange-50 text-orange-700 border-orange-200",
    cardClass: "bg-gradient-to-br from-white to-orange-50/80 border-orange-200/80 border-l-4 border-l-orange-500",
  },
  EXTREMELY_SEVERE: {
    label: "Rất nặng",
    badgeClass: "bg-rose-50 text-rose-700 border-rose-200",
    cardClass: "bg-gradient-to-br from-white to-rose-50/80 border-rose-200/80 border-l-4 border-l-rose-500",
  },
};

function getSeverityInfo(rawLevel) {
  if (!rawLevel) {
    return {
      label: "Chưa phân loại",
      badgeClass: "bg-slate-100 text-slate-600 border-slate-200",
    };
  }
  const normalized = String(rawLevel).trim().toUpperCase();
  if (SEVERITY_MAP[normalized]) return SEVERITY_MAP[normalized];

  const lower = String(rawLevel).trim().toLowerCase();
  if (lower.includes("rất nặng")) return SEVERITY_MAP.EXTREMELY_SEVERE;
  if (lower.includes("nặng")) return SEVERITY_MAP.SEVERE;
  if (lower.includes("vừa")) return SEVERITY_MAP.MODERATE;
  if (lower.includes("nhẹ")) return SEVERITY_MAP.MILD;
  if (lower.includes("bình thường")) return SEVERITY_MAP.NORMAL;

  return {
    label: String(rawLevel),
    badgeClass: "bg-slate-100 text-slate-700 border-slate-200",
  };
}

function formatShortDate(dateValue) {
  if (!dateValue) return "—";
  const d = new Date(dateValue);
  if (Number.isNaN(d.getTime())) return "—";
  return `${String(d.getDate()).padStart(2, "0")}/${String(
    d.getMonth() + 1
  ).padStart(2, "0")}`;
}

function formatFullDateTime(dateValue) {
  if (!dateValue) return "—";
  const d = new Date(dateValue);
  if (Number.isNaN(d.getTime())) return "—";
  return d.toLocaleString("vi-VN", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

// Kích thước tọa độ cố định trong SVG viewBox
const SVG_W = 560;
const SVG_H = 294;
const PAD = { top: 18, right: 20, bottom: 32, left: 36 };
const PLOT_H = SVG_H - PAD.top - PAD.bottom;
const Y_MAX = 42;
const Y_TICKS = [0, 10, 20, 30, 42];

function xForIndex(index, total, width) {
  const plotWidth = width - PAD.left - PAD.right;
  if (total <= 1) return PAD.left + plotWidth / 2;
  return PAD.left + (index / (total - 1)) * plotWidth;
}

function yForScore(score) {
  const clamped = Math.max(0, Math.min(Y_MAX, Number(score) || 0));
  return PAD.top + PLOT_H - (clamped / Y_MAX) * PLOT_H;
}

/**
 * Biểu đồ đường diễn biến điểm 3 thang đo DASS-21 (Trầm cảm, Lo âu, Căng thẳng) phục vụ Tư vấn Tâm lý.
 */
export default function DassHistoryChart({
  scoreTrend = [],
  latestResult = null,
  loading = false,
  error = null,
  onRetry,
}) {
  const [selectedIndex, setSelectedIndex] = useState(null);
  const [plotWidth, setPlotWidth] = useState(SVG_W);
  const observePlot = useCallback((svg) => {
    if (!svg) return;
    const observer = new ResizeObserver(([entry]) => {
      if (entry.contentRect.width > 0) setPlotWidth(entry.contentRect.width);
    });
    observer.observe(svg);
    return () => observer.disconnect();
  }, []);

  const points = useMemo(() => {
    if (!Array.isArray(scoreTrend) || scoreTrend.length === 0) return [];
    return [...scoreTrend].sort((a, b) => {
      const ta = a?.testDate ? new Date(a.testDate).getTime() : 0;
      const tb = b?.testDate ? new Date(b.testDate).getTime() : 0;
      if (ta !== tb) return ta - tb;
      return (a?.id || 0) - (b?.id || 0);
    });
  }, [scoreTrend]);

  const effectiveIndex =
    points.length === 0
      ? -1
      : selectedIndex !== null && selectedIndex >= 0 && selectedIndex < points.length
      ? selectedIndex
      : points.length - 1;

  const activePoint = effectiveIndex >= 0 ? points[effectiveIndex] : null;
  const summaryResult = latestResult || (points.length > 0 ? points[points.length - 1] : null);

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
      {/* HEADER — Xanh chàm / Xanh dương pastel */}
      <div className="px-6 py-4 border-b border-indigo-100 bg-gradient-to-r from-indigo-50/80 to-blue-50/50 rounded-t-2xl flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-xl bg-white border border-indigo-100 text-indigo-600 shadow-xs flex items-center justify-center shrink-0">
            <Brain className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-[15px] font-bold text-indigo-950 flex items-center gap-2">
              <span>Diễn biến điểm DASS-21</span>
              {!loading && !error && points.length > 0 && (
                <span className="px-2 py-0.5 rounded-full text-xs font-semibold bg-indigo-100/80 text-indigo-700 tabular-nums">
                  {points.length} lần test
                </span>
              )}
            </h3>
            <p className="text-xs text-slate-500 mt-0.5">
              Thang điểm nhân hệ số 2 (0 – 42) · Chỉ đọc
            </p>
          </div>
        </div>

        {/* CHÚ GIẢI 3 THANG ĐO */}
        <div className="flex flex-wrap items-center gap-3 text-xs font-medium text-slate-600">
          {SCALES.map((scale) => (
            <span key={scale.key} className="inline-flex items-center gap-1.5">
              <span className={`w-2.5 h-2.5 rounded-full ${scale.dotClass}`} />
              <span>{scale.label}</span>
            </span>
          ))}
        </div>
      </div>

      {/* BODY */}
      <div className="p-4 space-y-3.5">
        {loading ? (
          <div className="space-y-3 animate-pulse">
            <div className="grid grid-cols-3 gap-2">
              {[1, 2, 3].map((i) => (
                <div key={i} className="h-14 rounded-lg bg-slate-100" />
              ))}
            </div>
            <div className="h-48 rounded-lg bg-slate-100" />
          </div>
        ) : error ? (
          <div className="p-5 rounded-lg bg-rose-50 border border-rose-200 text-center space-y-2">
            <AlertTriangle className="w-6 h-6 mx-auto text-rose-500" />
            <p className="text-xs font-semibold text-rose-700">{error}</p>
            {onRetry && (
              <div className="flex justify-end"><button
                type="button"
                onClick={onRetry}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold bg-white hover:bg-rose-100 text-rose-700 border border-rose-200 rounded-lg transition-colors"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                <span>Thử lại</span>
              </button></div>
            )}
          </div>
        ) : points.length === 0 ? (
          <div className="py-8 px-4 text-center text-slate-400 space-y-1.5 bg-slate-50/70 rounded-lg border border-dashed border-slate-200">
            <TrendingUp className="w-8 h-8 mx-auto text-slate-300" />
            <p className="text-xs font-semibold text-slate-600">
              Sinh viên chưa có kết quả đánh giá DASS-21
            </p>
            <p className="text-[11px] text-slate-400">
              Biểu đồ xu hướng 3 thang đo sẽ tự động hiển thị khi sinh viên hoàn thành bài test DASS-21.
            </p>
          </div>
        ) : (
          <>
            {/* TÓM TẮT KẾT QUẢ GẦN NHẤT */}
            {summaryResult && (
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                {SCALES.map((scale) => {
                  const score = summaryResult[scale.scoreField] ?? 0;
                  const sev = getSeverityInfo(summaryResult[scale.levelField]);
                  return (
                    <div
                      key={scale.key}
                      className={`p-3 rounded-xl border space-y-1.5 ${sev.cardClass || "border-slate-200 bg-slate-50/70"}`}
                    >
                      <div className="flex items-center justify-between gap-1">
                        <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-700">
                          <span aria-hidden="true" className={`w-2.5 h-2.5 shrink-0 rounded-full ${scale.dotClass}`} />
                          {scale.label}
                        </span>
                        <span className="text-base font-bold text-slate-900 tabular-nums">{score}</span>
                      </div>
                      <span
                        className={`inline-block px-2 py-0.5 rounded-md text-xs font-semibold border ${sev.badgeClass}`}
                      >
                        {sev.label}
                      </span>
                    </div>
                  );
                })}
              </div>
            )}

            {/* BIỂU ĐỒ ĐƯỜNG SVG */}
            <div className="rounded-lg border border-slate-100 bg-slate-50/40 p-2">
              <svg
                ref={observePlot}
                viewBox={`0 0 ${plotWidth} ${SVG_H}`}
                height={SVG_H}
                className="block w-full overflow-visible select-none"
                role="group"
                aria-label="Biểu đồ diễn biến điểm DASS-21 theo thời gian"
              >
                {/* Lưới ngang & Nhãn trục Y */}
                {Y_TICKS.map((tick) => {
                  const y = yForScore(tick);
                  return (
                    <g key={tick}>
                      <line
                        x1={PAD.left}
                        y1={y}
                        x2={plotWidth - PAD.right}
                        y2={y}
                        stroke={tick === 0 ? "#cbd5e1" : "#e2e8f0"}
                        strokeDasharray={tick === 0 ? undefined : "3 3"}
                        strokeWidth="1"
                      />
                      <text
                        x={PAD.left - 8}
                        y={y + 4}
                        textAnchor="end"
                        fill="#64748B"
                        className="text-xs font-medium tabular-nums"
                      >
                        {tick}
                      </text>
                    </g>
                  );
                })}

                {/* Đường gióng dọc tại điểm đang chọn */}
                {effectiveIndex >= 0 && (
                  <line
                    x1={xForIndex(effectiveIndex, points.length, plotWidth)}
                    y1={PAD.top}
                    x2={xForIndex(effectiveIndex, points.length, plotWidth)}
                    y2={PAD.top + PLOT_H}
                    stroke="#94a3b8"
                    strokeDasharray="3 3"
                    strokeWidth="1"
                  />
                )}

                {/* Đường nối 3 thang đo */}
                {points.length > 1 &&
                  SCALES.map((scale) => {
                    const polyPoints = points
                      .map(
                        (pt, idx) =>
                          `${xForIndex(idx, points.length, plotWidth)},${yForScore(
                            pt[scale.scoreField]
                          )}`
                      )
                      .join(" ");
                    return (
                      <polyline
                        key={scale.key}
                        fill="none"
                        stroke={scale.color}
                        strokeWidth="2.5"
                        strokeDasharray={scale.dash}
                        strokeLinejoin="round"
                        strokeLinecap="round"
                        points={polyPoints}
                      />
                    );
                  })}

                {/* Các điểm dữ liệu & Vùng tương tác hover/click theo cột ngày */}
                {points.map((pt, idx) => {
                  const cx = xForIndex(idx, points.length, plotWidth);
                  const isActive = idx === effectiveIndex;
                  const showLabel =
                    points.length <= 7 ||
                    idx === 0 ||
                    idx === points.length - 1 ||
                    idx % Math.ceil(points.length / 6) === 0 ||
                    isActive;

                  return (
                    <g
                      key={pt.id ?? `${pt.testDate}-${idx}`}
                      className="cursor-pointer"
                      role="button"
                      tabIndex={0}
                      aria-pressed={isActive}
                      aria-label={`${formatShortDate(pt.testDate)}. ${SCALES.map((scale) => `${scale.label}: ${pt[scale.scoreField] ?? "—"}`).join(", ")}`}
                      onFocus={() => setSelectedIndex(idx)}
                      onMouseEnter={() => setSelectedIndex(idx)}
                      onClick={() => setSelectedIndex(idx)}
                      onKeyDown={(event) => {
                        if (event.key === "Enter" || event.key === " ") {
                          event.preventDefault();
                          setSelectedIndex(idx);
                        }
                      }}
                    >
                      {/* Vùng bấm/hover rộng để dễ chọn điểm */}
                      <rect
                        x={cx - 16}
                        y={PAD.top}
                        width={32}
                        height={PLOT_H + 22}
                        fill="transparent"
                      />

                      {SCALES.map((scale) => (
                        <circle
                          key={scale.key}
                          cx={cx}
                          cy={yForScore(pt[scale.scoreField])}
                          r={isActive ? 5 : 3.5}
                          fill={isActive ? scale.color : "#ffffff"}
                          stroke={scale.color}
                          strokeWidth="2"
                        />
                      ))}

                      {showLabel && (
                        <text
                          x={cx}
                          y={SVG_H - 8}
                          textAnchor="middle"
                          className={`text-[10px] ${
                            isActive
                              ? "fill-slate-800 font-bold"
                              : "fill-slate-400 font-medium"
                          }`}
                        >
                          {formatShortDate(pt.testDate)}
                        </text>
                      )}
                    </g>
                  );
                })}
              </svg>
            </div>

            {/* TOOLTIP CHI TIẾT LẦN TEST ĐANG CHỌN */}
            {activePoint && (
              <div className="p-3 rounded-lg bg-slate-50 border border-slate-200/80 text-xs space-y-2">
                <div className="flex items-center justify-between gap-2 text-[11px]">
                  <span className="font-semibold text-slate-600">
                    Chi tiết lần test:{" "}
                    <strong className="text-slate-900">
                      {formatFullDateTime(activePoint.testDate)}
                    </strong>
                  </span>
                  {points.length > 1 && (
                    <span className="text-slate-400">
                      Lần {effectiveIndex + 1}/{points.length} (di chuột hoặc chạm điểm để đổi)
                    </span>
                  )}
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
                  {SCALES.map((scale) => {
                    const score = activePoint[scale.scoreField] ?? 0;
                    const sev = getSeverityInfo(activePoint[scale.levelField]);
                    return (
                      <div
                        key={scale.key}
                        className="flex items-center justify-between gap-2 px-2.5 py-1.5 rounded-md bg-white border border-slate-200/70"
                      >
                        <span className="inline-flex items-center gap-1.5 text-[11px] font-medium text-slate-700">
                          <span className={`w-2 h-2 rounded-full ${scale.dotClass}`} />
                          {scale.label}: <strong className="text-slate-900">{score}</strong>
                        </span>
                        <span
                          className={`px-1.5 py-0.2 rounded text-[10px] font-semibold border ${sev.badgeClass}`}
                        >
                          {sev.label}
                        </span>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
}
