import { useCallback, useRef, useState } from "react";
import { Annoyed, Frown, Laugh, Loader2, Meh, NotebookPen, Smile } from "lucide-react";
import MoodPressureChart from "../../components/mental-health/MoodPressureChart";
import { pressureAspects, pressureScore, pressureTone, pressureValues } from "../../utils/moodPressures";
import { mentalHealthApi } from "../../api/mentalHealthApi";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import { appointmentError, formatDay, todayInVietnam } from "../../utils/appointments";
import GlassDatePicker from "../../components/common/GlassDatePicker";
import GlassSelect from "../../components/common/GlassSelect";
import LoadError from "./LoadError";
import "./MoodJournal.css";

const moods = [
  { label: "Rất tệ", Icon: Frown },
  { label: "Tệ", Icon: Annoyed },
  { label: "Bình thường", Icon: Meh },
  { label: "Vui vẻ", Icon: Smile },
  { label: "Tuyệt vời", Icon: Laugh },
];
const quickTags = ["#Áp_lực_thi_cử", "#Mất_ngủ", "#Mệt_mỏi", "#Vui_vẻ", "#Bình_yên"];
const maxNotesLength = 2000;

function tagPattern(tag) {
  return new RegExp(`(^|\\s)${tag}(?=\\s|$)`, "g");
}

function ReferenceDate({ date, max, onChange }) {
  return <div className="form-field">
    <label htmlFor="mood-reference-date">Ngày tham chiếu</label>
    <GlassDatePicker
      id="mood-reference-date"
      required
      value={date}
      max={max}
      onChange={(event) => {
        const next = event.target.value;
        if (next && next <= max) onChange(next);
      }}
      className="w-full"
      aria-label="Chọn ngày mốc thống kê"
    />
  </div>;
}

function MoodHistoryEntry({ log, active, onEdit }) {
  const mood = moods[log.moodLevel - 1];
  const notes = log.notes ?? "";
  const tags = quickTags.filter((tag) => tagPattern(tag).test(notes));
  const description = tags.reduce((text, tag) => text.replace(tagPattern(tag), ""), notes).trim();

  return <li data-active={active}>
    <div>
      <time dateTime={log.logDate}>{formatDay(log.logDate)}</time>
      <strong className="mental-history-mood" data-mood={log.moodLevel}>
        {mood && <mood.Icon size={16} aria-hidden="true" />}
        {log.moodLabel || mood?.label}
      </strong>
      {description && <p>{description}</p>}
      {tags.length > 0 && <div className="mental-history-tags" aria-label="Thẻ cảm xúc">
        {tags.map((tag) => <span key={tag}>{tag}</span>)}
      </div>}
      <div className="mental-pressure-chips" aria-label="Điểm các khía cạnh cuộc sống">
        {pressureAspects.filter(({ key }) => pressureScore(log[key]) != null).map(({ key, label }) =>
          <span key={key} data-tone={pressureTone(log[key])}>{label}: {log[key]}/5</span>)}
      </div>
    </div>
    <button className="button secondary" type="button" disabled={active} onClick={onEdit}>
      {active ? "Đang sửa..." : "Sửa"}
    </button>
  </li>;
}

function MoodForm({ log, onSaved, onCancel }) {
  const [moodLevel, setMoodLevel] = useState(log?.moodLevel ?? null);
  const [notes, setNotes] = useState(log?.notes ?? "");
  const [pressures, setPressures] = useState(() => pressureValues(log));
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const saving = useRef(false);

  async function submit(event) {
    event.preventDefault();
    if (saving.current) return;
    if (moodLevel == null) {
      setError("Hãy chọn mức tâm trạng trước khi lưu.");
      return;
    }
    saving.current = true;
    setBusy(true);
    setError("");
    try {
      await mentalHealthApi.saveMood({ id: log?.id, moodLevel, notes, ...pressures });
      onSaved(log != null);
    } catch (cause) {
      setError(appointmentError(cause, "Chưa lưu được nhật ký tâm trạng."));
    } finally {
      saving.current = false;
      setBusy(false);
    }
  }

  return <form onSubmit={submit}>
    <fieldset disabled={busy} className="mental-mood-options">
      <legend>Mức tâm trạng</legend>
      <div className="mental-mood-picker">
        {moods.map(({ label, Icon }, index) => <label key={label} data-mood={index + 1}>
          <input type="radio" name="mood-level" checked={moodLevel === index + 1}
            onChange={() => { setMoodLevel(index + 1); setError(""); }} />
          <Icon size={27} aria-hidden="true" />
          <span>{label}</span>
        </label>)}
      </div>
    </fieldset>
    <fieldset disabled={busy} className="mental-pressure-form" aria-describedby="pressure-scale-hint">
      <legend>Tự đánh giá các khía cạnh cuộc sống</legend>
      <p id="pressure-scale-hint" className="mental-muted">Tùy chọn · 1: rất ít áp lực, 5: rất nhiều áp lực. Bấm lại mức đã chọn để bỏ đánh giá.</p>
      {pressureAspects.map(({ key, label }) => <div className="mental-pressure-aspect" key={key}>
        <span id={`pressure-${key}`}>{label}</span>
        <div role="group" aria-labelledby={`pressure-${key}`}>
          {[1, 2, 3, 4, 5].map((score) => <button key={score} type="button" aria-pressed={pressures[key] === score}
            aria-label={`${label}: ${score}/5`} data-tone={pressureTone(score)}
            onClick={() => setPressures((current) => ({ ...current, [key]: current[key] === score ? null : score }))}>{score}</button>)}
        </div>
      </div>)}
    </fieldset>
    <div className="mental-tags" role="group" aria-label="Gợi ý nhanh cho ghi chú">
      <span>Gợi ý nhanh</span>
      <div>{quickTags.map((tag) => {
        const pattern = tagPattern(tag);
        const active = pattern.test(notes);
        const separator = notes && !/\s$/.test(notes) ? " " : "";
        return <button type="button" key={tag} aria-pressed={active}
          disabled={busy || (!active && notes.length + separator.length + tag.length > maxNotesLength)}
          onClick={() => setNotes((current) => active ? current.replace(tagPattern(tag), "") : current + separator + tag)}>
          {tag}
        </button>;
      })}</div>
    </div>
    <label className="form-field mental-notes">
      <span>Ghi chú cảm xúc (không bắt buộc)</span>
      <textarea rows={4} maxLength={maxNotesLength} value={notes} disabled={busy}
        placeholder="Hôm nay của bạn thế nào? Có điều gì khiến bạn suy nghĩ không..."
        onChange={(event) => setNotes(event.target.value)} aria-describedby="mood-note-length" />
    </label>
    <p className="mental-muted mental-notes-length" id="mood-note-length">{notes.length}/2.000 ký tự</p>
    {error && <p className="mental-warning" role="alert">{error}</p>}
    <div className="mental-actions">
      {onCancel && <button type="button" className="button secondary" disabled={busy} onClick={onCancel}>Hủy chỉnh sửa</button>}
      <button type="submit" className="button primary" disabled={busy}>{busy && <Loader2 size={16} className="animate-spin" aria-hidden="true" />}{busy ? "Đang lưu…" : log ? "Cập nhật nhật ký" : "Lưu nhật ký"}</button>
    </div>
  </form>;
}

export default function MoodJournal() {
  const today = todayInVietnam();
  const [period, setPeriod] = useState("WEEK");
  const [date, setDate] = useState(today);
  const [editingId, setEditingId] = useState(null);
  const [status, setStatus] = useState("");
  const heading = useRef(null);
  const request = useCallback((signal) => mentalHealthApi.moodHistory(period, date, signal), [period, date]);
  const { data, error, loading, reload } = useAppointmentQuery(request);
  const logs = data.logs ?? [];
  const todaysLog = logs.find((log) => log.logDate === today);
  const editing = logs.find((log) => log.id === editingId);
  const showToday = !loading && !error && data.fromDate <= today && today <= data.toDate;
  const showForm = Boolean(editing) || (showToday && !todaysLog);

  function changeRange(setter, next) {
    setter(next);
    setEditingId(null);
    setStatus("");
  }

  return <div className="mental-journal">
    <section className="mental-panel" aria-labelledby="mood-form-title">
      <h2 ref={heading} tabIndex={-1} id="mood-form-title">
        {editing?.logDate === today ? "Nhật ký hôm nay (Đang chỉnh sửa)"
          : editing ? `Sửa nhật ký ngày ${formatDay(editing.logDate)}` : "Nhật ký hôm nay"}
      </h2>
      {status && <p role="status" className="mental-success">{status}</p>}
      {showForm && <MoodForm key={editing?.id ?? today} log={editing}
        onCancel={editing ? () => setEditingId(null) : undefined}
        onSaved={(updated) => {
          setEditingId(null);
          setStatus(updated ? "Đã cập nhật nhật ký tâm trạng." : "Đã ghi nhật ký tâm trạng.");
          reload();
        }} />}
      {!editing && todaysLog && !status && <p className="mental-muted">Bạn đã ghi nhật ký hôm nay. Chọn Sửa trong lịch sử để cập nhật.</p>}
      {!showForm && !showToday && !loading && !error && <div className="mental-actions">
        <button type="button" className="button secondary"
          onClick={() => changeRange(setDate, today)}>Về hôm nay để ghi nhật ký</button>
      </div>}
      {error && <LoadError error={error} reload={reload} />}
      {loading && <p role="status"><Loader2 size={16} className="animate-spin inline" aria-hidden="true" /> Đang tải nhật ký…</p>}
    </section>
    <section className="mental-panel" aria-labelledby="mood-list-title">
      <h2 id="mood-list-title">Lịch sử tâm trạng</h2>
      <div className="mental-filters">
        <label className="form-field"><span>Khoảng thời gian</span>
          <GlassSelect value={period} onChange={(event) => changeRange(setPeriod, event.target.value)} className="w-full">
            <option value="WEEK">Theo tuần</option><option value="MONTH">Theo tháng</option>
          </GlassSelect>
        </label>
        <ReferenceDate key={date} date={date} max={today} onChange={(next) => changeRange(setDate, next)} />
      </div>
      <MoodPressureChart logs={logs} period={period} fromDate={data.fromDate} toDate={data.toDate} loading={loading} error={error} onRetry={reload} />
      {!loading && !error && <>
        <p className="mental-muted">{formatDay(data.fromDate)} – {formatDay(data.toDate)}</p>
        {logs.length === 0 ? <div className="mental-journal-empty">
          <NotebookPen size={28} aria-hidden="true" />
          <p><strong>Chưa có nhật ký trong khoảng thời gian này</strong></p>
          <p className="mental-muted">Hãy ghi lại cảm xúc đầu tiên của bạn hôm nay.</p>
          <div className="mental-actions">
            <button type="button" className="button secondary" onClick={() => {
              if (showForm) heading.current?.focus();
              else changeRange(setDate, today);
            }}>Ghi cảm xúc hôm nay</button>
          </div>
        </div> : <ul className="mental-logs">
          {logs.map((log) => <MoodHistoryEntry key={log.id} log={log} active={editingId === log.id} onEdit={() => {
            setEditingId(log.id);
            setStatus("");
            requestAnimationFrame(() => heading.current?.focus());
          }} />)}
        </ul>}
      </>}
    </section>
  </div>;
}
