const monthOptions = Array.from({ length: 12 }, (_, index) => index + 1);
const semesters = [[1, "Học kỳ 1"], [2, "Học kỳ 2"], [3, "Học kỳ hè"]];

export default function ReportFiltersBar({ filters, onChange, faculties }) {
  function set(key, value) {
    onChange({ ...filters, [key]: value });
  }

  return <fieldset className="report-filters">
    <legend>Bộ lọc báo cáo</legend>
    <label className="form-field"><span>Loại kỳ</span><select value={filters.periodType} onChange={(event) => set("periodType", event.target.value)}>
      <option value="MONTH">Tháng</option><option value="SEMESTER">Học kỳ</option>
    </select></label>
    <label className="form-field"><span>Năm</span><select value={filters.year} onChange={(event) => set("year", Number(event.target.value))}>
      {Array.from({ length: 12 }, (_, index) => filters.currentYear + 1 - index).map((year) => <option key={year}>{year}</option>)}
    </select></label>
    {filters.periodType === "MONTH"
      ? <label className="form-field"><span>Tháng</span><select value={filters.month} onChange={(event) => set("month", Number(event.target.value))}>
        {monthOptions.map((month) => <option key={month} value={month}>Tháng {month}</option>)}
      </select></label>
      : <label className="form-field"><span>Học kỳ</span><select value={filters.semester} onChange={(event) => set("semester", Number(event.target.value))}>
        {semesters.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select></label>}
    <label className="form-field"><span>Phạm vi</span><select value={filters.facultyId} disabled={faculties.loading || Boolean(faculties.error)}
      onChange={(event) => set("facultyId", event.target.value)}>
      <option value="">Toàn trường</option>
      {faculties.data.map((faculty) => <option key={faculty.id} value={faculty.id}>{faculty.name || faculty.facultyName || faculty.code}</option>)}
    </select></label>
    {faculties.error && <p role="alert" className="report-filter-error">Không tải được danh sách khoa.{" "}
      <button type="button" onClick={faculties.reload}>Thử lại</button>
    </p>}
  </fieldset>;
}
