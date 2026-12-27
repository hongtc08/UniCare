import { useState } from "react";
import { Loader2 } from "lucide-react";
import { averagePressures, pressureScore } from "../../utils/moodPressures";
import "./MoodPressureChart.css";

/** Shared with the counselor view. Pass the logs in the selected week/month. */
export default function MoodPressureChart({ logs = [], period = "WEEK", fromDate, toDate, loading = false, error = "", onRetry }) {
  const [view, setView] = useState("average");
  const rows = averagePressures(logs);
  const hasScores = rows.some((row) => row.count > 0);
  const trend = logs.filter((log) => log.logDate).slice().sort((a, b) => a.logDate.localeCompare(b.logDate));
  const scoreLabel = (value) => value == null ? "Chưa đánh giá" : `${value.toLocaleString("vi-VN", { maximumFractionDigits: 1 })}/5`;

  return <section className="mood-pressure-chart" aria-label="Biểu đồ khía cạnh cuộc sống" aria-busy={loading}>
    <div className="mood-chart-heading">
      <div><h3>Áp lực trong các khía cạnh cuộc sống</h3><p>Điểm 1: rất ít áp lực · Điểm 5: rất nhiều áp lực</p></div>
      <div className="mood-chart-tabs" role="group" aria-label="Cách xem biểu đồ">
        <button type="button" aria-pressed={view === "average"} onClick={() => setView("average")}>Trung bình</button>
        <button type="button" aria-pressed={view === "trend"} onClick={() => setView("trend")}>Xu hướng</button>
      </div>
    </div>
    {fromDate && toDate && <p className="mood-chart-range">{period === "MONTH" ? "Theo tháng" : "Theo tuần"}: {fromDate.split("-").reverse().join("/")} – {toDate.split("-").reverse().join("/")}</p>}
    {loading ? <p role="status"><Loader2 size={16} className="animate-spin" aria-hidden="true" /> Đang tải biểu đồ…</p>
      : error ? <div role="alert"><p>{error}</p>{onRetry && <button className="button secondary" type="button" onClick={onRetry}>Thử lại</button>}</div>
      : !hasScores ? <p className="mood-chart-empty">Chưa có đánh giá khía cạnh cuộc sống trong khoảng thời gian này. Các nhật ký cũ vẫn được giữ nguyên.</p>
      : view === "average" ? <div className="mood-chart-bars">
        {rows.map(({ key, label, average, count }) => <div className="mood-chart-row" key={key}>
          <span>{label}<small>{count ? `${count} lượt đánh giá` : "Chưa có dữ liệu"}</small></span>
          <svg viewBox="0 0 250 18" role="img" aria-label={`${label}: ${scoreLabel(average)}`}>
            <rect width="250" height="18" rx="5" fill="#edf2f7" />
            {average != null && <rect width={average / 5 * 250} height="18" rx="5" fill="#2563eb" />}
          </svg><strong>{scoreLabel(average)}</strong>
        </div>)}
      </div> : <div className="mood-chart-trends">
        {rows.map(({ key, label }) => {
          const points = trend.map((log, index) => ({ score: log[key], x: trend.length > 1 ? 12 + index / (trend.length - 1) * 276 : 150, date: log.logDate }));
          return <div key={key} className="mood-chart-trend"><h4>{label}</h4>
            {points.some((point) => pressureScore(point.score) != null) ? <><svg viewBox="0 0 300 100" role="img" aria-label={`Xu hướng ${label}; điểm từ 1 đến 5`}>
              <text x="0" y="13" fill="#64748b" fontSize="11">5</text><text x="0" y="89" fill="#64748b" fontSize="11">1</text>
              {points.map((point, index) => {
                const valid = Number.isInteger(point.score) && point.score >= 1 && point.score <= 5;
                if (!valid) return null;
                const previous = points[index - 1];
                const y = 86 - (point.score - 1) * 18;
                return <g key={`${point.date}-${index}`}>
                  {Number.isInteger(previous?.score) && previous.score >= 1 && previous.score <= 5 && <line x1={previous.x} y1={86 - (previous.score - 1) * 18} x2={point.x} y2={y} stroke="#2563eb" strokeWidth="2" />}
                  <circle cx={point.x} cy={y} r="4" fill="#2563eb"><title>{point.date}: {point.score}/5</title></circle>
                </g>;
              })}
            </svg>
            <div className="mood-trend-dates"><span>{trend[0]?.logDate?.slice(5).split("-").reverse().join("/")}</span><span>{trend.length > 1 ? trend.at(-1)?.logDate?.slice(5).split("-").reverse().join("/") : ""}</span></div></> : <p className="mood-chart-range">Chưa có đánh giá</p>}
          </div>;
        })}
        <details className="mood-trend-data"><summary>Xem số liệu theo ngày</summary><div className="mood-trend-table"><table><caption>Điểm áp lực đã ghi nhận; dấu — là chưa đánh giá</caption><thead><tr><th>Ngày</th>{rows.map(({ key, label }) => <th key={key}>{label}</th>)}</tr></thead><tbody>{trend.map((log) => <tr key={log.id ?? log.logDate}><th>{log.logDate}</th>{rows.map(({ key }) => <td key={key}>{Number.isInteger(log[key]) && log[key] >= 1 && log[key] <= 5 ? log[key] : "—"}</td>)}</tr>)}</tbody></table></div></details>
      </div>}
  </section>;
}
