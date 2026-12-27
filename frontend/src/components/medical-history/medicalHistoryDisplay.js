const dateFormat = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit", month: "2-digit", year: "numeric",
  timeZone: "Asia/Ho_Chi_Minh",
});
const dateTimeFormat = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit", month: "2-digit", year: "numeric",
  hour: "2-digit", minute: "2-digit", hourCycle: "h23",
  timeZone: "Asia/Ho_Chi_Minh",
});

export function medicalDate(value, withTime = false) {
  if (!value) return "Chưa ghi nhận";
  const date = new Date(value);
  if (!Number.isFinite(date.getTime())) return "Chưa ghi nhận";
  return (withTime ? dateTimeFormat : dateFormat).format(date);
}

export function checkupDate(record) {
  return medicalDate(record.shiftDate || record.createdAt || record.completedAt);
}

export function checkupDateKey(record) {
  if (record.shiftDate) return record.shiftDate;
  const value = record.createdAt || record.completedAt;
  const date = new Date(value);
  if (!value || !Number.isFinite(date.getTime())) return "";
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Ho_Chi_Minh", year: "numeric", month: "2-digit", day: "2-digit",
  }).format(date);
}

export function isPsychologicalCheckup(record) {
  return record.checkupType === "PSYCHOLOGICAL" || record.timelineCategory === "PSYCHOLOGICAL";
}
