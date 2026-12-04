import { useId } from "react";
import { groupConsultationSlots, slotUnavailableReason, timeLabel } from "../../utils/appointments";
import "./SlotPicker.css";

export default function SlotPicker({
  slots, value, onChange, appointments = [], excludedAppointmentId, excludedShiftId,
  disabled = false, showDoctor = false, compact = false, now = new Date(), label = "Khung giờ tư vấn (30 phút)",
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

  return <div className={`slot-picker${compact ? " is-compact" : ""}`}>
    <label htmlFor={id}>{label}</label>
    <select id={id} value={selected ? String(selected.slot.id) : ""} disabled={disabled || !slots.length}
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
    </select>
    {!slots.length && <p className="slot-empty">Chưa có khung giờ tư vấn trong ngày này.</p>}
  </div>;
}
