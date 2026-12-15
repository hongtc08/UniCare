import { ShieldCheck } from "lucide-react";
import { insuranceCoverageByFaculty } from "../../utils/reportMetrics";

export default function InsuranceReportCard({ stats, rate }) {
  const validRate = Number.isFinite(rate);
  const categories = [
    ["declared", stats?.declaredCount, "đã khai báo", "bg-emerald-50 text-emerald-700 border-emerald-200"],
    ["expiring", stats?.expiringSoonCount, "sắp hết hạn", "bg-amber-50 text-amber-700 border-amber-200"],
    ["expired", stats?.expiredCount, "đã hết hạn", "bg-rose-50 text-rose-700 border-rose-200"],
  ];

  return (
    <section
      className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden"
      aria-labelledby="insurance-report-title"
    >
      <header className="px-6 py-4 bg-emerald-50/70 border-b border-emerald-100 rounded-t-2xl flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-xl bg-white border border-emerald-100 text-emerald-600 shadow-xs flex items-center justify-center shrink-0">
            <ShieldCheck className="w-5 h-5" />
          </div>
          <div>
            <h2 id="insurance-report-title" className="text-[15px] font-bold text-emerald-950">
              Độ phủ bảo hiểm y tế
            </h2>
            <p className="text-xs text-slate-600 mt-0.5">
              Tình trạng khai báo và hiệu lực thẻ BHYT sinh viên
            </p>
          </div>
        </div>

        {validRate && (
          <div className="px-3.5 py-1.5 rounded-xl bg-white border border-emerald-200/80 text-right shadow-2xs">
            <span className="text-xs font-medium text-emerald-700 block">Độ phủ toàn phạm vi</span>
            <strong className="text-lg font-bold text-emerald-900 tabular-nums">
              {rate.toLocaleString("vi-VN")}%
            </strong>
          </div>
        )}
      </header>

      <div className="p-6 space-y-4">
        {validRate && (
          <div className="w-full h-2.5 bg-slate-100 rounded-full overflow-hidden">
            <div
              className="h-full rounded-full bg-gradient-to-r from-emerald-400 to-teal-500 transition-all duration-300"
              style={{ width: `${Math.min(100, Math.max(0, rate))}%` }}
            />
          </div>
        )}

        <ul className="grid grid-cols-3 gap-2.5" aria-label="Tình trạng BHYT">
          {categories.map(([key, value, label, cls]) => (
            <li key={key} className={`p-3 rounded-xl border text-center ${cls}`}>
              <strong className="text-lg font-bold tabular-nums block">
                {value ?? "—"}
              </strong>
              <span className="text-xs font-medium">{label}</span>
            </li>
          ))}
        </ul>

        {stats?.undeclaredCount != null && (
          <p className="text-xs text-slate-600 font-medium tabular-nums">
            <strong className="text-slate-900">{stats.undeclaredCount}</strong> sinh viên chưa khai báo BHYT
          </p>
        )}

        {stats?.byFaculty?.length ? (
          <div className="overflow-x-auto rounded-xl border border-slate-200/80">
            <table className="w-full text-sm text-left">
              <caption className="px-4 py-2.5 text-left text-xs font-semibold text-slate-500 bg-slate-50 border-b border-slate-200">
                Tình trạng BHYT theo khoa
              </caption>
              <thead className="bg-[#F1F5F9] text-xs font-semibold text-slate-600">
                <tr>
                  <th scope="col" className="px-3.5 py-2.5">Khoa</th>
                  <th scope="col" className="px-3 py-2.5 whitespace-nowrap text-right">Tổng SV</th>
                  <th scope="col" className="px-3 py-2.5 whitespace-nowrap text-right">Đã khai báo</th>
                  <th scope="col" className="px-3 py-2.5 whitespace-nowrap text-right">Tỷ lệ phủ</th>
                  <th scope="col" className="px-3 py-2.5 whitespace-nowrap text-right">Sắp hết hạn</th>
                  <th scope="col" className="px-3.5 py-2.5 whitespace-nowrap text-right">Đã hết hạn</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {stats.byFaculty.map((row) => (
                  <tr key={row.facultyId} className="hover:bg-slate-50/70">
                    <th scope="row" className="px-3.5 py-2.5 font-medium text-slate-800">
                      {row.facultyName}
                    </th>
                    <td className="px-3 py-2.5 text-right tabular-nums text-slate-700 whitespace-nowrap">
                      {row.totalStudents ?? "—"}
                    </td>
                    <td className="px-3 py-2.5 text-right tabular-nums text-slate-700 whitespace-nowrap">
                      {row.declaredCount ?? "—"}
                    </td>
                    <td className="px-3 py-2.5 text-right tabular-nums font-semibold text-emerald-700 whitespace-nowrap">
                      {insuranceCoverageByFaculty(row) == null
                        ? "—"
                        : `${insuranceCoverageByFaculty(row).toLocaleString("vi-VN", {
                            maximumFractionDigits: 1,
                          })}%`}
                    </td>
                    <td className="px-3 py-2.5 text-right tabular-nums text-amber-700 whitespace-nowrap">
                      {row.expiringSoonCount ?? "—"}
                    </td>
                    <td className="px-3.5 py-2.5 text-right tabular-nums text-rose-700 whitespace-nowrap">
                      {row.expiredCount ?? "—"}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p className="text-xs text-slate-500">Chưa có số liệu theo khoa.</p>
        )}
      </div>
    </section>
  );
}
