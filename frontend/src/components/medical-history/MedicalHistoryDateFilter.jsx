import { useId } from "react";
import GlassDatePicker from "../common/GlassDatePicker";

export default function MedicalHistoryDateFilter({ from, to, onFromChange, onToChange }) {
  const id = useId();
  const invalid = from && to && from > to;

  return (
    <fieldset className="history-filters history-date-filter">
      <legend>Thời gian khám</legend>
      <label htmlFor={`${id}-from`}>Từ ngày</label>
      <GlassDatePicker
        id={`${id}-from`}
        value={from}
        max={to || undefined}
        aria-invalid={Boolean(invalid)}
        aria-describedby={invalid ? `${id}-error` : undefined}
        onChange={(event) => onFromChange(event.target.value)}
        className="min-w-[160px]"
      />
      <label htmlFor={`${id}-to`}>Đến ngày</label>
      <GlassDatePicker
        id={`${id}-to`}
        value={to}
        min={from || undefined}
        aria-invalid={Boolean(invalid)}
        aria-describedby={invalid ? `${id}-error` : undefined}
        onChange={(event) => onToChange(event.target.value)}
        className="min-w-[160px]"
      />
      {invalid && <p id={`${id}-error`} role="alert">Ngày kết thúc phải từ ngày bắt đầu trở đi.</p>}
      {(from || to) && <button type="button" className="history-action" onClick={() => {
        onFromChange("");
        onToChange("");
      }}>Xóa lọc thời gian</button>}
    </fieldset>
  );
}
