export const DEFAULT_EDIT_GRACE_MINUTES = 15;

const vietnamDateTimeFormatter = new Intl.DateTimeFormat("vi-VN", {
  hour: "2-digit",
  minute: "2-digit",
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour12: false,
  timeZone: "Asia/Ho_Chi_Minh",
});

function normalizeTimeString(rawTime) {
  if (!rawTime) return null;
  const trimmed = String(rawTime).trim();
  if (/^\d{2}:\d{2}:\d{2}$/.test(trimmed)) return trimmed;
  if (/^\d{2}:\d{2}$/.test(trimmed)) return `${trimmed}:00`;
  if (/^\d{1}:\d{2}$/.test(trimmed)) return `0${trimmed}:00`;
  return null;
}

export function formatVietnamDeadline(date) {
  if (!(date instanceof Date) || Number.isNaN(date.getTime())) return null;
  return vietnamDateTimeFormatter.format(date);
}

/**
 * Xác định trạng thái quá hạn chỉnh sửa phiếu khám theo múi giờ Việt Nam (Asia/Ho_Chi_Minh).
 * Ưu tiên cờ/mốc thời gian từ Backend (`editable`, `editDeadline`, `editGraceMinutes`),
 * fallback tính tại FE theo `shiftDate + endTime + graceMinutes` (mặc định 15 phút).
 */
export function getCheckupEditLockState(
  source,
  { now = new Date(), defaultGraceMinutes = DEFAULT_EDIT_GRACE_MINUTES } = {}
) {
  if (!source) {
    return {
      isExpired: false,
      deadlineDate: null,
      deadlineLabel: null,
      graceMinutes: defaultGraceMinutes,
    };
  }

  const rawGrace = source.editGraceMinutes ?? source.edit_grace_minutes;
  const parsedGrace = rawGrace != null && rawGrace !== "" ? Number(rawGrace) : NaN;
  const graceMinutes = Number.isFinite(parsedGrace) && parsedGrace >= 0
    ? parsedGrace
    : defaultGraceMinutes;

  // 1. Tính mốc deadline nếu BE trả về editDeadline
  let deadlineDate = null;
  const rawDeadline = source.editDeadline || source.edit_deadline;
  if (rawDeadline) {
    const parsed = new Date(rawDeadline);
    if (!Number.isNaN(parsed.getTime())) {
      deadlineDate = parsed;
    }
  }

  // 2. Fallback tính deadline theo shiftDate + endTime + graceMinutes (UTC+07:00)
  if (!deadlineDate) {
    const shiftDate = source.shiftDate || source.shift_date;
    const endTime = normalizeTimeString(source.endTime || source.end_time);
    if (shiftDate && /^\d{4}-\d{2}-\d{2}$/.test(String(shiftDate).trim()) && endTime) {
      const endDate = new Date(`${String(shiftDate).trim()}T${endTime}+07:00`);
      if (!Number.isNaN(endDate.getTime())) {
        deadlineDate = new Date(endDate.getTime() + graceMinutes * 60 * 1000);
      }
    }
  }

  const deadlineLabel = formatVietnamDeadline(deadlineDate);

  // 3. Ưu tiên cờ editable từ Backend nếu có
  const explicitEditable =
    typeof source.editable === "boolean"
      ? source.editable
      : typeof source.isEditable === "boolean"
      ? source.isEditable
      : null;

  const passedDeadline = Boolean(deadlineDate && now.getTime() > deadlineDate.getTime());
  const isExpired = explicitEditable === false ? true : passedDeadline;

  return {
    isExpired,
    deadlineDate,
    deadlineLabel,
    graceMinutes,
  };
}

/**
 * Nhận diện lỗi HTTP 400 Bad Request từ Backend khi phiếu khám vừa quá hạn chỉnh sửa.
 */
export function isCheckupExpiredApiError(err) {
  const status = err?.response?.status ?? err?.status;
  if (status !== 400) return false;
  const message = String(err?.response?.data?.message || err?.message || "").toLowerCase();
  return (
    message.includes("quá hạn") ||
    message.includes("quá thời hạn") ||
    message.includes("hết hạn") ||
    message.includes("khóa") ||
    message.includes("kết thúc ca") ||
    message.includes("deadline") ||
    message.includes("expired") ||
    message.includes("locked")
  );
}
