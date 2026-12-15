import { insuranceCoverageByFaculty } from "../../utils/reportMetrics";

export default function InsuranceReportCard({ stats, rate }) {
  const validRate = Number.isFinite(rate);
  const categories = [
    ["declared", stats?.declaredCount, "đã khai báo"],
    ["expiring", stats?.expiringSoonCount, "sắp hết hạn"],
    ["expired", stats?.expiredCount, "đã hết hạn"],
  ];
  return <section className="report-card" aria-labelledby="insurance-report-title">
    <header><h2 id="insurance-report-title">Độ phủ bảo hiểm y tế</h2></header>
    {validRate && <div className="report-coverage">
      <strong>{rate.toLocaleString("vi-VN")}%</strong>
      <progress max={100} value={rate} aria-label="Tỷ lệ phủ bảo hiểm y tế" />
    </div>}
    <ul className="report-insurance-statuses" aria-label="Tình trạng BHYT">
      {categories.map(([key, value, label]) => <li key={key} data-status={key}>
        <strong>{value ?? "—"}</strong> {label}
      </li>)}
    </ul>
    {stats?.undeclaredCount != null && <p className="report-insurance-undeclared">{stats.undeclaredCount} sinh viên chưa khai báo BHYT</p>}
    {stats?.byFaculty?.length ? <div className="report-table-wrap"><table className="report-table">
      <caption>Tình trạng BHYT theo khoa</caption>
      <thead><tr><th scope="col">Khoa</th><th scope="col">Tổng sinh viên</th><th scope="col">Đã khai báo</th><th scope="col">Tỷ lệ phủ</th><th scope="col">Sắp hết hạn (&lt; 30 ngày)</th><th scope="col">Đã hết hạn</th></tr></thead>
      <tbody>{stats.byFaculty.map((row) => <tr key={row.facultyId}><th scope="row">{row.facultyName}</th>
        <td>{row.totalStudents ?? "—"}</td><td>{row.declaredCount ?? "—"}</td>
        <td>{insuranceCoverageByFaculty(row) == null ? "—" : `${insuranceCoverageByFaculty(row).toLocaleString("vi-VN", { maximumFractionDigits: 1 })}%`}</td>
        <td>{row.expiringSoonCount ?? "—"}</td><td>{row.expiredCount ?? "—"}</td>
      </tr>)}</tbody>
    </table></div> : <p>Chưa có số liệu theo khoa.</p>}
  </section>;
}
