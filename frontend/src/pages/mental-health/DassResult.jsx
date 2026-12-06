import { useId, useRef, useState } from "react";
import { mentalHealthApi } from "../../api/mentalHealthApi";
import { appointmentError } from "../../utils/appointments";
import AiAnalysisCard from "../../components/mental-health/AiAnalysisCard";

const scales = [["depression", "Trầm cảm"], ["anxiety", "Lo âu"], ["stress", "Căng thẳng"]];
const maximumScore = 42;
const levels = {
  NORMAL: ["Bình thường", "normal"],
  MILD: ["Nhẹ", "mild"],
  MODERATE: ["Vừa", "moderate"],
  SEVERE: ["Nặng", "severe"],
  EXTREMELY_SEVERE: ["Rất nặng", "very-severe"],
};
const unknownLevel = ["Chưa có mức độ", "unknown"];

function severity(code, label) {
  return levels[code] ?? Object.values(levels).find(([name]) => name === label) ?? unknownLevel;
}

function needsSupport(tone) {
  return tone === "severe" || tone === "very-severe";
}

export default function DassResult({ result, onRestart, titleRef, embedded = false }) {
  const [updatedResult, setUpdatedResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const pending = useRef(false);
  const headingId = useId();
  const data = updatedResult ?? result;

  async function reanalyze() {
    if (pending.current) return;
    pending.current = true;
    setLoading(true);
    setError("");
    try {
      setUpdatedResult(await mentalHealthApi.reanalyze(data.id));
    } catch (cause) {
      setError(appointmentError(cause, "Chưa thể phân tích lại. Vui lòng thử lại."));
    } finally {
      pending.current = false;
      setLoading(false);
    }
  }

  const scores = scales.map(([key, label]) => ({
    key, label,
    score: data[`${key}Score`],
    level: severity(data[`${key}SeverityCode`], data[`${key}Level`]),
  }));
  const overallTone = severity(data.overallSeverityCode, data.overallLevel)[1];
  const hasSevereScore =
    needsSupport(overallTone) || scores.some(({ level }) => needsSupport(level[1]));

  return <section className={embedded ? "mental-result-embedded" : "mental-panel"} aria-labelledby={headingId}>
    <h2 ref={titleRef} id={headingId} tabIndex={-1}>Kết quả đánh giá DASS-21</h2>
    <dl className="mental-scores">
      {scores.map(({ key, label, score, level: [levelLabel, tone] }) => <div
        className="mental-score" data-tone={tone} key={key}>
        <dt>{label}</dt>
        <dd><span className="mental-severity">{levelLabel}</span></dd>
        <dd className="mental-score-value"><strong>{score ?? "—"}</strong><span> / {maximumScore} điểm</span></dd>
        {Number.isFinite(score) && <dd><progress max={maximumScore} value={score} aria-label={`Điểm ${label.toLowerCase()}`} /></dd>}
      </div>)}
    </dl>
    <AiAnalysisCard analysis={data.aiAnalysis} onReanalyze={data.id != null ? reanalyze : undefined}
      loading={loading} error={error} showBookingButton hasSevereScore={hasSevereScore || data.counselingRecommended === true} />
    {onRestart && <div className="mental-actions">
      <button type="button" className="button secondary" onClick={onRestart}>Làm bài mới</button>
    </div>}
  </section>;
}
