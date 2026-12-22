const VIETNAM_TIME_ZONE = "Asia/Ho_Chi_Minh";

const dateFormatter = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  timeZone: VIETNAM_TIME_ZONE,
});

const timeFormatter = new Intl.DateTimeFormat("vi-VN", {
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
  timeZone: VIETNAM_TIME_ZONE,
});

const dateTimeFormatter = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
  timeZone: VIETNAM_TIME_ZONE,
});

/**
 * Format ngày giờ đầy đủ theo múi giờ Việt Nam (Asia/Ho_Chi_Minh).
 */
export function formatVietnamDateTime(value, fallback = "—") {
  if (!value) return fallback;
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return fallback;
  return dateTimeFormatter.format(date);
}

/**
 * Format ngày (dd/MM/yyyy) theo múi giờ Việt Nam.
 */
export function formatVietnamDate(value, fallback = "—") {
  if (!value) return fallback;
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return fallback;
  return dateFormatter.format(date);
}

/**
 * Format thời gian tương đối (Vừa xong / X phút trước / X giờ trước / dd/MM/yyyy theo giờ VN).
 */
export function formatVietnamRelativeTime(value) {
  if (!value) return "";
  const time = Date.parse(value);
  if (!Number.isFinite(time)) return "";
  const diffMin = Math.floor((Date.now() - time) / 60000);
  if (diffMin < 1) return "Vừa xong";
  if (diffMin < 60) return `${diffMin} phút trước`;
  const diffHours = Math.floor(diffMin / 60);
  if (diffHours < 24) return `${diffHours} giờ trước`;
  return dateFormatter.format(new Date(time));
}

/**
 * Format thời gian cho danh sách / modal Thông báo (Hôm nay, HH:mm hoặc HH:mm · dd/MM/yyyy theo giờ VN).
 */
export function formatVietnamNotificationTime(value) {
  const time = Date.parse(value);
  if (!Number.isFinite(time)) return null;
  const dateObj = new Date(time);
  const dateStr = dateFormatter.format(dateObj);
  const hourStr = timeFormatter.format(dateObj);
  const todayStr = dateFormatter.format(new Date());
  const full = `${hourStr} · ${dateStr}`;
  return {
    full,
    label: dateStr === todayStr ? `Hôm nay, ${hourStr}` : full,
  };
}
