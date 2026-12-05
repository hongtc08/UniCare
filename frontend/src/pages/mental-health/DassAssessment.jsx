import { useRef, useState } from "react";
import { Link } from "react-router-dom";
import { CalendarDays, HeartHandshake, Info } from "lucide-react";
import { studentMentalHealthApi } from "../../api/studentMentalHealthApi";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import { appointmentError } from "../../utils/appointments";
import LoadError from "./LoadError";


const scales = [["depression", "Trầm cảm"], ["anxiety", "Lo âu"], ["stress", "Căng thẳng"]];
const maximumScore = 42;
const shortOptions = ["Không đúng", "Thỉnh thoảng", "Phần lớn thời gian", "Hầu hết thời gian"];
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

function DassResult({ result, onRestart, titleRef }) {
  const scores = scales.map(([key, label]) => ({
    key, label,
    score: result[`${key}Score`],
    level: severity(result[`${key}SeverityCode`], result[`${key}Level`]),
  }));
  const overallTone = severity(result.overallSeverityCode, result.overallLevel)[1];
  const verySevere = overallTone === "very-severe" || scores.some(({ level }) => level[1] === "very-severe");
  const needsCounseling = result.counselingRecommended === true ||
    needsSupport(overallTone) || scores.some(({ level }) => needsSupport(level[1]));

  return <section className="mental-panel" aria-labelledby="dass-result-title">
    <h2 ref={titleRef} id="dass-result-title" tabIndex={-1}>Kết quả đánh giá DASS-21</h2>
    <dl className="mental-scores">
      {scores.map(({ key, label, score, level: [levelLabel, tone] }) => <div
        className="mental-score" data-tone={tone} key={key}>
        <dt>{label}</dt>
        <dd><span className="mental-severity">{levelLabel}</span></dd>
        <dd className="mental-score-value"><strong>{score ?? "—"}</strong><span> / {maximumScore} điểm</span></dd>
        {Number.isFinite(score) && <dd><progress max={maximumScore} value={score} aria-label={`Điểm ${label.toLowerCase()}`} /></dd>}
      </div>)}
    </dl>
    {needsCounseling ? <aside className="mental-support" data-tone={verySevere ? "very-severe" : "severe"}
      aria-labelledby="dass-support-title">
      <HeartHandshake size={22} aria-hidden="true" />
      <div>
        <h3 id="dass-support-title">Bạn không đơn độc. Hãy kết nối với chuyên gia</h3>
        <p>Chuyên gia tâm lý của trường có thể lắng nghe và cùng bạn tìm cách hỗ trợ phù hợp. Bạn có thể đặt lịch để được trao đổi sớm.</p>
      </div>
    </aside> : result.recommendation && <p className="mental-recommendation">{result.recommendation}</p>}
    <div className="mental-actions">
      <button type="button" className="button secondary" onClick={onRestart}>Làm bài mới</button>
      {needsCounseling && <Link className="button primary mental-counseling-cta" to="/lich-kham?service=TU_VAN_TAM_LY">
        <CalendarDays size={19} aria-hidden="true" /> Đăng ký lịch tư vấn tâm lý ngay
      </Link>}
    </div>
    {result.disclaimer && <div className="mental-disclaimer">
      <Info size={16} aria-hidden="true" /><p>{result.disclaimer}</p>
    </div>}
  </section>;
}

export default function DassAssessment() {
  const { data, loading, error, reload } = useAppointmentQuery(studentMentalHealthApi.questionnaire);
  const [answers, setAnswers] = useState({});
  const [showMissing, setShowMissing] = useState(false);
  const [feedback, setFeedback] = useState("");
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);
  const submitting = useRef(false);
  const form = useRef(null);
  const title = useRef(null);
  const questions = data.questions || [];
  const missing = questions.filter((question) => answers[question.questionNumber] === undefined);
  const answered = questions.length - missing.length;

  async function submit(event) {
    event.preventDefault();
    if (submitting.current) return;
    if (missing.length) {
      setShowMissing(true);
      const firstOption = form.current.elements.namedItem(`question-${missing[0].questionNumber}`)?.[0];
      firstOption?.focus({ preventScroll: true });
      firstOption?.closest("fieldset")?.scrollIntoView({
        behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "instant" : "smooth",
        block: "start",
      });
      return;
    }
    submitting.current = true;
    setBusy(true);
    setFeedback("");
    try {
      setResult(await studentMentalHealthApi.submit(questions.map(({ questionNumber }) => answers[questionNumber])));
      requestAnimationFrame(() => title.current?.focus());
    } catch (cause) {
      setFeedback(appointmentError(cause, "Chưa nộp được bài đánh giá."));
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  function restart() {
    setResult(null);
    setAnswers({});
    setShowMissing(false);
    requestAnimationFrame(() => title.current?.focus());
  }

  if (result) return <DassResult result={result} onRestart={restart} titleRef={title} />;
  return <section className="mental-panel" aria-labelledby="dass-title">
    <h2 id="dass-title" ref={title} tabIndex={-1}>Bài đánh giá DASS-21</h2>
    {loading && <p role="status">Đang tải câu hỏi…</p>}
    {error && <LoadError error={error} reload={reload} />}
    {!loading && !error && <form ref={form} onSubmit={submit}>
      <p>{data.instruction}</p>
      {data.disclaimer && <p className="mental-muted">{data.disclaimer}</p>}
      <details className="mental-option-legend" open>
        <summary>Ý nghĩa các mức trả lời</summary>
        <dl>{data.options.map(({ score, label }) => <div key={score}>
          <dt>{score} – {shortOptions[score]}</dt><dd>{label}</dd>
        </div>)}</dl>
      </details>
      <div className="mental-progress">
        <span role="status">{answered}/{questions.length} câu đã trả lời</span>
        <progress value={answered} max={questions.length} aria-label="Tiến độ trả lời" />
      </div>
      {showMissing && missing.length > 0 && <p className="mental-warning" role="alert">
        Còn {missing.length} câu chưa trả lời. Hãy chọn một mức cho mỗi câu.
      </p>}
      {questions.map(({ questionNumber, content }) => {
        const unanswered = showMissing && answers[questionNumber] === undefined;
        return <fieldset className={`mental-question${unanswered ? " is-unanswered" : ""}`}
          key={questionNumber} disabled={busy}
          aria-describedby={unanswered ? `missing-${questionNumber}` : undefined}>
          <legend><span>{questionNumber}.</span> {content}</legend>
          {unanswered && <p className="mental-warning" id={`missing-${questionNumber}`}>Chưa trả lời</p>}
          <div className="mental-options">
            {data.options.map(({ score, label }) => <label key={score}>
              <input type="radio" name={`question-${questionNumber}`} checked={answers[questionNumber] === score}
                title={label} onChange={() => setAnswers((current) => ({ ...current, [questionNumber]: score }))} />
              <span><strong>{score}</strong> – {shortOptions[score]}</span>
            </label>)}
          </div>
        </fieldset>;
      })}
      {feedback && <p role="alert" className="mental-warning">{feedback}</p>}
      <div className="mental-actions">
        <button type="submit" className="button primary" disabled={busy}>{busy ? "Đang nộp…" : "Nộp bài đánh giá"}</button>
      </div>
    </form>}
  </section>;
}
