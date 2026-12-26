import { useId } from "react";
import { groupConsultationSlots, slotUnavailableReason, timeLabel } from "../../utils/appointments";
import GlassSelect from "../common/GlassSelect";
import "./SlotPicker.css";

export default function SlotPicker({
  slots, value, onChange, appointments = [], excludedAppointmentId, excludedShiftId,
  grid = false, disabled = false, showDoctor = false, compact = false, now = new Date(), label = "Khung giờ tư vấn (30 phút)",
}) {
  const id = useId();
  const groups = groupConsultationSlots(slots).map((group) => ({
    label: group.label,
    options: group.slots.map((slot) => ({
      slot,
      reason: slotUnavailableReason(slot, appointments, { excludedAppointmentId, excludedShiftId, now }),
    })),
  }));
  const options = groups.flatMap((group) => group.options);
  const selected = options.find(({ slot }) => String(slot.id) === String(value));

  if (grid) return <div className="booking-slot-grid" role="group" aria-label={label}>{groups.map(({ label: groupLabel, options: members }) => members.length > 0 && <section key={groupLabel}><h4>{groupLabel}</h4><div>{members.map(({ slot, reason }) => <button type="button" key={slot.id} disabled={disabled || Boolean(reason)} aria-pressed={String(slot.id) === String(value)} title={reason || slot.room || "Trạm y tế"} onClick={() => onChange(slot)}><strong>{timeLabel(slot.startTime)} – {timeLabel(slot.endTime)}</strong><small>{reason || slot.room || "Trạm y tế"}</small></button>)}</div></section>)}{!slots.length && <p role="status">Chưa có khung giờ tư vấn trong ngày này.</p>}</div>;

  return <div className={`slot-picker${compact ? " is-compact" : ""}`}>
    <label htmlFor={id}>{label}</label>
    <GlassSelect id={id} className="w-full" value={selected ? String(selected.slot.id) : ""} disabled={disabled || !slots.length}
      onChange={(event) => {
        const choice = options.find(({ slot }) => String(slot.id) === event.target.value);
        if (!choice?.reason) onChange(choice?.slot ?? null);
      }}>
      <option value="">Chọn khung giờ tư vấn</option>
      {groups.map(({ label: groupLabel, options: members }) => members.length > 0 &&
        <optgroup key={groupLabel} label={groupLabel}>
          {members.map(({ slot, reason }) => <option key={slot.id} value={slot.id} disabled={Boolean(reason)}>
              {timeLabel(slot.startTime)} – {timeLabel(slot.endTime)}
              {slot.room && ` — ${slot.room}`}
              {showDoctor && slot.doctorName && ` · ${slot.doctorName.replace(/^(?:BS\.?|Bác sĩ)\s+/i, "")}`}
              {reason && ` (${reason})`}
            </option>)}
        </optgroup>)}
    </GlassSelect>
    {!slots.length && <p className="slot-empty">Chưa có khung giờ tư vấn trong ngày này.</p>}
  </div>;
}
