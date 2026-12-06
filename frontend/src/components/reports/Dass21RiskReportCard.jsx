const scales = [["depression", "Trầm cảm"], ["anxiety", "Lo âu"], ["stress", "Căng thẳng"]];
const levels = [["normal", "Bình thường"], ["mild", "Nhẹ"], ["moderate", "Vừa"], ["severe", "Nặng"], ["extremelySevere", "Rất nặng"]];
export default function Dass21RiskReportCard({ distribution = {} }) {
  return <section className="report-card" aria-labelledby="risk-report-title">
    <header><h2 id="risk-report-title">Phân bố mức độ DASS-21</h2>
    </header>
    <ul className="report-legend">{levels.map(([key, label], index) => <li key={key} data-level={index}>{label}</li>)}</ul>
    <div className="report-bars">
      {scales.map(([key, label]) => {
        const buckets = distribution?.[key] ?? [];
        const ordered = levels.map(([code, name]) => buckets.find((bucket) => bucket.level === name || bucket.level === code));
        const total = ordered.reduce((sum, bucket) => sum + (bucket?.count || 0), 0);
        return <div key={key} className="report-scale">
          <strong>{label}</strong>
          <div className="report-stack" role="img" aria-label={total ? ordered.map((bucket, i) => `${levels[i][1]}: ${bucket?.count ?? 0}`).join(", ") : "Chưa có lượt đánh giá"}>
            {ordered.map((bucket, i) => bucket?.count > 0 && <span key={levels[i][0]} data-level={i}
              style={{ flexGrow: bucket.count }} title={`${levels[i][1]}: ${bucket.count} (${bucket.percent ?? (bucket.count / total * 100).toFixed(1)}%)`}>{bucket.count}</span>)}
          </div>
          <small>{total} lượt</small>
        </div>;
      })}
    </div>
    {distribution?.byFaculty?.length > 0 && <div className="report-table-wrap"><table className="report-table">
      <caption>Phân bố theo khoa</caption>
      <thead><tr><th scope="col">Khoa</th>{levels.map(([key, label]) => <th key={key} scope="col">{label}</th>)}<th scope="col">Tổng lượt</th></tr></thead>
      <tbody>{distribution.byFaculty.map((row) => <tr key={row.facultyId}><th scope="row">{row.facultyName}</th>
        {levels.map(([key]) => <td key={key}>{row[key] ?? 0}</td>)}
        <td><strong>{levels.reduce((sum, [key]) => sum + (row[key] ?? 0), 0)}</strong></td></tr>)}</tbody>
    </table></div>}
  </section>;
}
