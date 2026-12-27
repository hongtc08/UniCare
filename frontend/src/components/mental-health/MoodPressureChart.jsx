import { useState } from "react";
import { Loader2 } from "lucide-react";
import { averagePressures, pressureScore } from "../../utils/moodPressures";
import "./MoodPressureChart.css";

function formatDdMmYyyy(isoDate) {
  if (!isoDate) return "";
  const parts = String(isoDate).slice(0, 10).split("-");
  return parts.length === 3 ? `${parts[2]}/${parts[1]}/${parts[0]}` : String(isoDate);
}

function getPressureBarColor(average) {
  if (average == null) return "bg-slate-300";
  if (average <= 2) return "bg-emerald-500";
  if (average <= 3.5) return "bg-amber-500";
  return "bg-rose-500";
}

/** Shared with the counselor view. Pass the logs in the selected week/month. */
export default function MoodPressureChart({
  logs = [],
  period = "WEEK",
  fromDate,
  toDate,
  loading = false,
  error = "",
  onRetry,
  hideHeader = false,
  columns = 1,
  view: controlledView,
  onViewChange,
}) {
  const [localView, setLocalView] = useState("average");
  const view = controlledView ?? localView;
  const setView = (next) => {
    if (onViewChange) onViewChange(next);
    else setLocalView(next);
  };

  const rows = averagePressures(logs);
  const hasScores = rows.some((row) => row.count > 0);
  const trend = logs
    .filter((log) => log.logDate)
    .slice()
    .sort((a, b) => a.logDate.localeCompare(b.logDate));
  const scoreLabel = (value) =>
    value == null
      ? "Chưa đánh giá"
      : `${value.toLocaleString("vi-VN", { maximumFractionDigits: 1 })}/5`;

  return (
    <section
      className={hideHeader ? "space-y-3" : "mood-pressure-chart"}
      aria-label="Biểu đồ khía cạnh cuộc sống"
      aria-busy={loading}
    >
      {!hideHeader && (
        <>
          <div className="mood-chart-heading">
            <div>
              <h3>Áp lực trong các khía cạnh cuộc sống</h3>
              <p>Điểm 1: rất ít áp lực · Điểm 5: rất nhiều áp lực</p>
            </div>
            <div className="mood-chart-tabs" role="group" aria-label="Cách xem biểu đồ">
              <button
                type="button"
                aria-pressed={view === "average"}
                onClick={() => setView("average")}
              >
                Trung bình
              </button>
              <button
                type="button"
                aria-pressed={view === "trend"}
                onClick={() => setView("trend")}
              >
                Xu hướng
              </button>
            </div>
          </div>
          {fromDate && toDate && (
            <p className="mood-chart-range">
              {period === "MONTH" ? "Theo tháng" : "Theo tuần"}: {formatDdMmYyyy(fromDate)} –{" "}
              {formatDdMmYyyy(toDate)}
            </p>
          )}
        </>
      )}

      {loading ? (
        <p role="status" className="inline-flex items-center gap-2 text-sm text-slate-600 py-4">
          <Loader2 size={16} className="animate-spin text-brand-600" aria-hidden="true" />
          <span>Đang tải biểu đồ…</span>
        </p>
      ) : error ? (
        <div
          role="alert"
          className="rounded-xl bg-rose-50 border border-rose-200 p-3.5 text-sm text-rose-700 flex flex-wrap items-center justify-between gap-2"
        >
          <p>{error}</p>
          {onRetry && (
            <button className="button secondary" type="button" onClick={onRetry}>
              Thử lại
            </button>
          )}
        </div>
      ) : !hasScores ? (
        <p className="mood-chart-empty text-sm text-slate-500 py-3">
          Chưa có đánh giá khía cạnh cuộc sống trong khoảng thời gian này. Các nhật ký cũ vẫn được giữ nguyên.
        </p>
      ) : view === "average" ? (
        <div
          className={
            columns === 2
              ? "grid grid-cols-1 lg:grid-cols-2 gap-x-10 gap-y-5"
              : "grid grid-cols-1 gap-y-4"
          }
        >
          {rows.map(({ key, label, average, count }) => {
            const widthPct = average != null ? Math.min(100, Math.max(0, (average / 5) * 100)) : 0;
            return (
              <div key={key}>
                <div className="flex items-baseline justify-between gap-2 mb-2">
                  <span className="text-sm font-medium text-slate-800 truncate">
                    {label}{" "}
                    <span className="text-xs font-normal text-slate-400">
                      ({count ? `${count} lượt` : "Chưa có dữ liệu"})
                    </span>
                  </span>
                  <strong
                    className={`text-sm font-semibold tabular-nums shrink-0 ${
                      average != null ? "text-slate-900" : "text-slate-400 font-normal text-xs"
                    }`}
                  >
                    {scoreLabel(average)}
                  </strong>
                </div>
                <div
                  className="h-2 w-full rounded-full bg-slate-100 overflow-hidden"
                  role="img"
                  aria-label={`${label}: ${scoreLabel(average)}`}
                >
                  {average != null && (
                    <div
                      className={`h-full rounded-full transition-all duration-300 ${getPressureBarColor(
                        average
                      )}`}
                      style={{ width: `${widthPct}%` }}
                    />
                  )}
                </div>
              </div>
            );
          })}
        </div>
      ) : (
        <div className="space-y-4">
          <div
            className={
              columns === 2 ? "grid grid-cols-1 md:grid-cols-2 gap-4" : "grid grid-cols-1 gap-3"
            }
          >
            {rows.map(({ key, label }) => {
              const points = trend.map((log, index) => ({
                score: log[key],
                x: trend.length > 1 ? 22 + (index / (trend.length - 1)) * 258 : 150,
                date: log.logDate,
              }));
              const yForScore = (score) => 68 - (score - 1) * 13; // 5->16, 3->42, 1->68
              return (
                <div
                  key={key}
                  className="rounded-xl border border-slate-200/80 bg-slate-50/50 p-3 space-y-1.5"
                >
                  <h4 className="text-xs font-semibold text-slate-800">{label}</h4>
                  {points.some((point) => pressureScore(point.score) != null) ? (
                    <>
                      <svg
                        viewBox="0 0 300 84"
                        className="w-full h-20 overflow-visible"
                        role="img"
                        aria-label={`Xu hướng ${label}; điểm từ 1 đến 5`}
                      >
                        {[5, 3, 1].map((tick) => {
                          const ty = yForScore(tick);
                          return (
                            <g key={tick}>
                              <line
                                x1="16"
                                y1={ty}
                                x2="292"
                                y2={ty}
                                stroke="#e2e8f0"
                                strokeWidth="1"
                                strokeDasharray="3 3"
                              />
                              <text x="2" y={ty + 3.5} fill="#94a3b8" fontSize="10">
                                {tick}
                              </text>
                            </g>
                          );
                        })}
                        {points.map((point, index) => {
                          const valid =
                            Number.isInteger(point.score) && point.score >= 1 && point.score <= 5;
                          if (!valid) return null;
                          const previous = points[index - 1];
                          const y = yForScore(point.score);
                          return (
                            <g key={`${point.date}-${index}`}>
                              {Number.isInteger(previous?.score) &&
                                previous.score >= 1 &&
                                previous.score <= 5 && (
                                  <line
                                    x1={previous.x}
                                    y1={yForScore(previous.score)}
                                    x2={point.x}
                                    y2={y}
                                    stroke="#2563eb"
                                    strokeWidth="2"
                                  />
                                )}
                              <circle cx={point.x} cy={y} r="3.5" fill="#2563eb">
                                <title>
                                  {formatDdMmYyyy(point.date)}: {point.score}/5
                                </title>
                              </circle>
                              <text
                                x={point.x}
                                y={y - 6}
                                textAnchor="middle"
                                fontSize="9.5"
                                fontWeight="600"
                                fill="#1e293b"
                              >
                                {point.score}
                              </text>
                            </g>
                          );
                        })}
                      </svg>
                      <div className="flex items-center justify-between text-[11px] text-slate-500 tabular-nums">
                        <span>{formatDdMmYyyy(trend[0]?.logDate)}</span>
                        <span>
                          {trend.length > 1 ? formatDdMmYyyy(trend.at(-1)?.logDate) : ""}
                        </span>
                      </div>
                    </>
                  ) : (
                    <p className="text-xs text-slate-400 py-4">Chưa có đánh giá</p>
                  )}
                </div>
              );
            })}
          </div>

          <details className="mood-trend-data">
            <summary className="text-xs font-semibold text-brand-600 cursor-pointer select-none">
              Xem số liệu theo ngày
            </summary>
            <div className="mood-trend-table mt-2 overflow-x-auto">
              <table className="w-full text-xs text-left border-collapse">
                <caption className="caption-top text-left text-xs text-slate-500 mb-2">
                  Điểm áp lực đã ghi nhận; dấu — là chưa đánh giá
                </caption>
                <thead>
                  <tr className="border-b border-slate-200 text-slate-600">
                    <th className="py-1.5 pr-3 font-semibold">Ngày</th>
                    {rows.map(({ key, label }) => (
                      <th key={key} className="py-1.5 px-2 font-semibold whitespace-nowrap">
                        {label}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {trend.map((log) => (
                    <tr key={log.id ?? log.logDate}>
                      <th className="py-1.5 pr-3 font-medium text-slate-700 tabular-nums whitespace-nowrap">
                        {formatDdMmYyyy(log.logDate)}
                      </th>
                      {rows.map(({ key }) => (
                        <td key={key} className="py-1.5 px-2 text-slate-700 tabular-nums">
                          {Number.isInteger(log[key]) && log[key] >= 1 && log[key] <= 5
                            ? log[key]
                            : "—"}
                        </td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </details>
        </div>
      )}
    </section>
  );
}
