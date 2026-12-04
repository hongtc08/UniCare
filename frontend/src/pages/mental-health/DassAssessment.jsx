import { useRef, useState } from "react";
import { mentalHealthApi } from "../../api/mentalHealthApi";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import { appointmentError } from "../../utils/appointments";
import LoadError from "./LoadError";
import DassResult from "./DassResult";


const shortOptions = ["Không đúng", "Thỉnh thoảng", "Phần lớn thời gian", "Hầu hết thời gian"];

export default function DassAssessment() {
  const { data, loading, error, reload } = useAppointmentQuery(mentalHealthApi.questionnaire);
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
      setResult(await mentalHealthApi.submit(questions.map(({ questionNumber }) => answers[questionNumber])));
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
