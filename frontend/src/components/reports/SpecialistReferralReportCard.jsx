import { FilePlus2, Building2, Calendar } from "lucide-react";
import { buildBarScale } from "../../utils/reportCharts";

/**
 * Báo cáo 2 — Thống kê Phiếu Đề xuất Khám chuyên sâu Tâm lý / Tâm thần (UC-14).
 * Vẽ hoàn toàn bằng SVG & HTML + TailwindCSS thuần (không reason_category).
 */
export default function SpecialistReferralReportCard({ referrals = {} }) {
  const totalCount = Number(referrals?.totalCount ?? 0) || 0;
  const facultyScale = buildBarScale(referrals?.byFaculty || [], "count");
  const monthScale = buildBarScale(referrals?.byMonth || [], "count");

  const monthItems = monthScale.items;
  const svgWidth = Math.max(320, monthItems.length * 64 + 32);
  const svgHeight = 160;
  const plotTop = 22;
  const plotBottom = 128;
  const plotHeight = plotBottom - plotTop;

  return (
    <section className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden" aria-labelledby="referral-report-title">
      <header className="px-6 py-4 bg-purple-50/70 border-b border-purple-100 rounded-t-2xl flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-xl bg-white border border-purple-100 text-purple-600 shadow-xs flex items-center justify-center shrink-0">
            <FilePlus2 className="w-5 h-5" />
          </div>
          <div>
            <h2 id="referral-report-title" className="text-[15px] font-bold text-purple-950">Đề xuất khám chuyên sâu</h2>
            <p className="text-xs text-slate-600 mt-0.5">
              Thống kê lượt lập Phiếu đề xuất khám chuyên khoa Tâm lý / Tâm thần
            </p>
          </div>
        </div>
        <div className="px-3.5 py-1.5 rounded-xl bg-white border border-purple-200/80 text-right shadow-2xs">
          <span className="text-xs font-medium text-purple-700 block">
            Tổng lượt đề xuất
          </span>
          <strong className="text-lg font-bold text-purple-950 tabular-nums">
            {totalCount.toLocaleString("vi-VN")}
          </strong>
        </div>
      </header>

      <div className="p-6">

      {totalCount === 0 && facultyScale.items.length === 0 && monthItems.length === 0 ? (
        <div className="w-full py-10 text-center text-xs text-slate-400 bg-slate-50 rounded-xl border border-dashed border-slate-200">
          Chưa có Phiếu đề xuất khám chuyên sâu nào trong kỳ báo cáo.
        </div>
      ) : (
        <div className="w-full grid grid-cols-1 md:grid-cols-2 gap-4 pt-1">
          {/* Biểu đồ cột ngang Theo Khoa */}
          <div className="p-3.5 rounded-xl bg-slate-50/70 border border-slate-200/80 space-y-3">
            <h3 className="text-xs font-bold text-slate-700 uppercase tracking-wider flex items-center gap-1.5">
              <Building2 className="w-3.5 h-3.5 text-indigo-600" />
              <span>Theo Khoa đào tạo</span>
            </h3>

            {facultyScale.items.length === 0 ? (
              <p className="text-xs text-slate-400 py-6 text-center">
                Chưa có số liệu phân theo Khoa.
              </p>
            ) : (
              <div className="space-y-2.5">
                {facultyScale.items.map((row, idx) => (
                  <div key={row.facultyId ?? `${row.facultyName}-${idx}`} className="space-y-1 text-xs">
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-medium text-slate-700 truncate" title={row.facultyName}>
                        {row.facultyName || "Chưa phân khoa"}
                      </span>
                      <strong className="font-bold text-indigo-700 shrink-0">
                        {row.value.toLocaleString("vi-VN")} lượt
                      </strong>
                    </div>
                    <div className="w-full h-2.5 rounded-full bg-slate-200/80 overflow-hidden">
                      <div
                        className="h-full rounded-full bg-gradient-to-r from-indigo-300 via-violet-400 to-purple-400 transition-all duration-300"
                        style={{ width: `${row.percent}%` }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          {/* Biểu đồ cột đứng SVG Theo Tháng */}
          <div className="p-3.5 rounded-xl bg-slate-50/70 border border-slate-200/80 space-y-2">
            <h3 className="text-xs font-bold text-slate-700 uppercase tracking-wider flex items-center gap-1.5">
              <Calendar className="w-3.5 h-3.5 text-indigo-600" />
              <span>Xu hướng theo Tháng</span>
            </h3>

            {monthItems.length === 0 ? (
              <p className="text-xs text-slate-400 py-6 text-center">
                Chưa có số liệu theo tháng.
              </p>
            ) : (
              <div className="w-full overflow-x-auto">
                <svg
                  viewBox={`0 0 ${svgWidth} ${svgHeight}`}
                  className="w-full h-40 min-w-[260px]"
                  role="img"
                  aria-label="Biểu đồ cột số lượt đề xuất khám chuyên sâu theo tháng"
                >
                  <defs>
                    <linearGradient id="referralBarGradient" x1="0" y1="1" x2="0" y2="0">
                      <stop offset="0%" stopColor="#a5b4fc" />
                      <stop offset="100%" stopColor="#a78bfa" />
                    </linearGradient>
                  </defs>
                  <line
                    x1="12"
                    y1={plotBottom}
                    x2={svgWidth - 12}
                    y2={plotBottom}
                    stroke="#cbd5e1"
                    strokeWidth="1"
                  />
                  {monthItems.map((m, idx) => {
                    const step = (svgWidth - 32) / monthItems.length;
                    const barWidth = Math.min(34, Math.max(18, step * 0.55));
                    const cx = 16 + step * idx + step / 2;
                    const x = cx - barWidth / 2;
                    const barHeight =
                      m.value > 0 ? Math.max(6, (m.percent / 100) * plotHeight) : 0;
                    const y = plotBottom - barHeight;

                    return (
                      <g key={m.label || idx}>
                        <rect
                          x={x}
                          y={y}
                          width={barWidth}
                          height={barHeight}
                          rx="8"
                          fill="url(#referralBarGradient)"
                        />
                        <text
                          x={cx}
                          y={Math.max(12, y - 5)}
                          textAnchor="middle"
                          fontSize="11"
                          fontWeight="700"
                          fill="#312e81"
                        >
                          {m.value}
                        </text>
                        <text
                          x={cx}
                          y={plotBottom + 16}
                          textAnchor="middle"
                          fontSize="11"
                          fill="#475569"
                        >
                          {m.label || "—"}
                        </text>
                      </g>
                    );
                  })}
                </svg>
              </div>
            )}
          </div>
        </div>
      )}
      </div>
    </section>
  );
}
