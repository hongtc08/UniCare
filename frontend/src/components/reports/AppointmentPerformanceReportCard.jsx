import { CalendarCheck2, AlertTriangle } from "lucide-react";
import { buildDonutSegments } from "../../utils/reportCharts";

/**
 * Báo cáo 3 — Hiệu suất lịch hẹn & Tỷ lệ vắng mặt No-Show (UC-14).
 * Vẽ biểu đồ Donut SVG thuần, an toàn tuyệt đối khi total = 0.
 */
export default function AppointmentPerformanceReportCard({ performance = {} }) {
  const radius = 54;
  const center = 72;
  const strokeWidth = 18;
  const { total, circumference, segments } = buildDonutSegments(performance, radius);
  const activeSegmentCount = segments.filter((s) => s.length > 0).length;
  const segmentGap = activeSegmentCount > 1 ? 3 : 0;
  const noShowSegment = segments.find((s) => s.key === "noShow");
  const noShowRate = noShowSegment?.rate ?? 0;

  return (
    <section className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden" aria-labelledby="appointment-perf-title">
      <header className="px-6 py-4 bg-blue-50/70 border-b border-blue-100 rounded-t-2xl flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-xl bg-white border border-blue-100 text-blue-600 shadow-xs flex items-center justify-center shrink-0">
            <CalendarCheck2 className="w-5 h-5" />
          </div>
          <div>
            <h2 id="appointment-perf-title" className="text-[15px] font-bold text-blue-950">Hiệu suất lịch hẹn &amp; Vắng mặt</h2>
            <p className="text-xs text-slate-600 mt-0.5">
              Phân bố trạng thái lịch tư vấn tâm lý trong kỳ
            </p>
          </div>
        </div>

        <div className="px-3.5 py-1.5 rounded-xl bg-white border border-rose-200 flex items-center gap-2 shadow-2xs">
          <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0" />
          <div>
            <span className="text-xs font-medium text-rose-700 block">
              Tỷ lệ Vắng mặt
            </span>
            <strong className="text-base font-bold text-rose-800 tabular-nums">
              {noShowRate.toLocaleString("vi-VN")}%
            </strong>
          </div>
        </div>
      </header>

      <div className="p-6">

      {total === 0 ? (
        <div className="w-full py-6 flex flex-col items-center justify-center gap-3 bg-slate-50 rounded-xl border border-dashed border-slate-200">
          <svg
            width="144"
            height="144"
            viewBox="0 0 144 144"
            role="img"
            aria-label="Chưa có dữ liệu lịch hẹn trong kỳ"
          >
            <circle
              cx={center}
              cy={center}
              r={radius}
              fill="none"
              stroke="#e2e8f0"
              strokeWidth={strokeWidth}
            />
            <text
              x={center}
              y={center - 2}
              textAnchor="middle"
              fontSize="20"
              fontWeight="700"
              fill="#64748b"
            >
              0
            </text>
            <text
              x={center}
              y={center + 14}
              textAnchor="middle"
              fontSize="11"
              fill="#94a3b8"
            >
              lịch hẹn
            </text>
          </svg>
          <p className="text-xs text-slate-500 font-medium">
            Chưa có dữ liệu lịch hẹn trong kỳ báo cáo.
          </p>
        </div>
      ) : (
        <div className="w-full grid grid-cols-1 sm:grid-cols-12 gap-4 items-center pt-1">
          {/* Biểu đồ Donut SVG */}
          <div className="sm:col-span-5 flex justify-center">
            <svg
              width="148"
              height="148"
              viewBox="0 0 144 144"
              role="img"
              aria-label={`Tổng ${total} lịch hẹn: ${segments
                .map((s) => `${s.label} ${s.count} (${s.rate}%)`)
                .join(", ")}`}
            >
              <circle
                cx={center}
                cy={center}
                r={radius}
                fill="none"
                stroke="#f1f5f9"
                strokeWidth={strokeWidth}
              />
              <g transform={`rotate(-90 ${center} ${center})`}>
                {segments.map((seg) => {
                  if (!(seg.length > 0)) return null;
                  const visibleLength = Math.max(1, seg.length - segmentGap);
                  return (
                    <circle
                      key={seg.key}
                      cx={center}
                      cy={center}
                      r={radius}
                      fill="none"
                      stroke={seg.color}
                      strokeWidth={strokeWidth}
                      strokeDasharray={`${visibleLength} ${circumference - visibleLength}`}
                      strokeDashoffset={seg.offset - segmentGap / 2}
                    />
                  );
                })}
              </g>
              <text
                x={center}
                y={center - 2}
                textAnchor="middle"
                fontSize="22"
                fontWeight="700"
                fill="#0f172a"
              >
                {total.toLocaleString("vi-VN")}
              </text>
              <text
                x={center}
                y={center + 14}
                textAnchor="middle"
                fontSize="11"
                fill="#64748b"
              >
                Tổng lịch
              </text>
            </svg>
          </div>

          {/* Bảng chú giải chi tiết 4 trạng thái */}
          <div className="sm:col-span-7 space-y-2 text-xs">
            {segments.map((seg) => (
              <div
                key={seg.key}
                className="flex items-center justify-between gap-2 p-2.5 rounded-lg bg-slate-50 border border-slate-100"
              >
                <div className="flex items-center gap-2 min-w-0">
                  <span
                    className="w-3 h-3 rounded-full shrink-0"
                    style={{ backgroundColor: seg.color }}
                  />
                  <span className="font-semibold text-slate-700 truncate">
                    {seg.label}
                  </span>
                </div>
                <div className="flex items-center gap-2 shrink-0">
                  <span className="font-bold text-slate-900 tabular-nums">
                    {seg.count.toLocaleString("vi-VN")}
                  </span>
                  <span
                    className={`min-w-[58px] text-center px-2 py-0.5 rounded-full text-xs font-semibold tabular-nums border ${seg.badgeClass}`}
                  >
                    {seg.rate.toLocaleString("vi-VN")}%
                  </span>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
      </div>
    </section>
  );
}
