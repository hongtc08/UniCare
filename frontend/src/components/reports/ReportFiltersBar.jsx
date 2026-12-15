import { Filter } from "lucide-react";

const monthOptions = Array.from({ length: 12 }, (_, index) => index + 1);
const semesters = [
  [1, "Học kỳ 1"],
  [2, "Học kỳ 2"],
  [3, "Học kỳ hè"],
];

export default function ReportFiltersBar({ filters, onChange, faculties }) {
  function set(key, value) {
    onChange({ ...filters, [key]: value });
  }

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 p-5 shadow-card space-y-3.5">
      <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-500">
        <Filter className="w-4 h-4 text-blue-600" />
        <span>Bộ lọc báo cáo</span>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div>
          <label className="block text-xs font-medium text-slate-600 mb-1.5">
            Loại kỳ
          </label>
          <select
            value={filters.periodType}
            onChange={(event) => set("periodType", event.target.value)}
            className="w-full h-10 px-3 text-sm bg-white border border-slate-300 rounded-xl text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
          >
            <option value="MONTH">Tháng</option>
            <option value="SEMESTER">Học kỳ</option>
          </select>
        </div>

        <div>
          <label className="block text-xs font-medium text-slate-600 mb-1.5">
            Năm
          </label>
          <select
            value={filters.year}
            onChange={(event) => set("year", Number(event.target.value))}
            className="w-full h-10 px-3 text-sm bg-white border border-slate-300 rounded-xl text-slate-800 tabular-nums focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
          >
            {Array.from({ length: 12 }, (_, index) => filters.currentYear + 1 - index).map(
              (year) => (
                <option key={year} value={year}>
                  {year}
                </option>
              )
            )}
          </select>
        </div>

        {filters.periodType === "MONTH" ? (
          <div>
            <label className="block text-xs font-medium text-slate-600 mb-1.5">
              Tháng
            </label>
            <select
              value={filters.month}
              onChange={(event) => set("month", Number(event.target.value))}
              className="w-full h-10 px-3 text-sm bg-white border border-slate-300 rounded-xl text-slate-800 tabular-nums focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
            >
              {monthOptions.map((month) => (
                <option key={month} value={month}>
                  Tháng {month}
                </option>
              ))}
            </select>
          </div>
        ) : (
          <div>
            <label className="block text-xs font-medium text-slate-600 mb-1.5">
              Học kỳ
            </label>
            <select
              value={filters.semester}
              onChange={(event) => set("semester", Number(event.target.value))}
              className="w-full h-10 px-3 text-sm bg-white border border-slate-300 rounded-xl text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
            >
              {semesters.map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </div>
        )}

        <div>
          <label className="block text-xs font-medium text-slate-600 mb-1.5">
            Phạm vi
          </label>
          <select
            value={filters.facultyId}
            disabled={faculties.loading || Boolean(faculties.error)}
            onChange={(event) => set("facultyId", event.target.value)}
            className="w-full h-10 px-3 text-sm bg-white border border-slate-300 rounded-xl text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600 disabled:bg-slate-50"
          >
            <option value="">Toàn trường</option>
            {faculties.data.map((faculty) => (
              <option key={faculty.id} value={faculty.id}>
                {faculty.name || faculty.facultyName || faculty.code}
              </option>
            ))}
          </select>
        </div>
      </div>

      {faculties.error && (
        <p role="alert" className="text-xs text-rose-600 font-medium">
          Không tải được danh sách khoa.{" "}
          <button
            type="button"
            onClick={faculties.reload}
            className="underline font-semibold hover:text-rose-800"
          >
            Thử lại
          </button>
        </p>
      )}
    </div>
  );
}
