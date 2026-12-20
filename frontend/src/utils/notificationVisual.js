import {
  Bell,
  BellRing,
  BookOpen,
  CalendarCheck,
  CalendarX,
  FileCheck2,
  Megaphone,
} from "lucide-react";

const TOPIC_LABEL_MAP = {
  APPOINTMENT_REMINDER: "Nhắc lịch hẹn",
  MEDICAL_NOTICE: "Thông báo từ nhà trường",
  BROADCAST: "Thông báo toàn trường",
  BLOOD_DONATION: "Hiến máu nhân đạo",
  EPIDEMIC_ALERT: "Cảnh báo dịch bệnh",
  CAMPUS_CHECKUP: "Khám sức khỏe định kỳ",
  HEALTH_CHECKUP: "Khám sức khỏe định kỳ",
  MENTAL_HEALTH: "Sức khỏe tinh thần",
  HEALTH_INSURANCE: "Bảo hiểm y tế",
  VACCINATION: "Tiêm chủng phòng ngừa",
  COUNSELING: "Tư vấn tâm lý",
  GENERAL: "Thông báo chung",
  SYSTEM: "Thông báo hệ thống",
};

const BROADCAST_KEYS = new Set([
  "BROADCAST",
  "MEDICAL_NOTICE",
  "CAMPUS_CHECKUP",
  "HEALTH_CHECKUP",
  "BLOOD_DONATION",
  "EPIDEMIC_ALERT",
  "VACCINATION",
  "HEALTH_INSURANCE",
  "GENERAL",
  "SYSTEM",
]);

/**
 * Helper dùng chung phân loại icon, màu sắc & nhãn hiển thị cho từng thông báo
 * (áp dụng đồng bộ cho NotificationBellDropdown và NotificationsPage).
 */
export function getNotificationVisual(notification) {
  const type = String(notification?.type || "").trim().toUpperCase();
  const topic = String(notification?.topic || "").trim().toUpperCase();
  const titleLower = String(notification?.title || "").toLowerCase();

  const resolvedLabel =
    TOPIC_LABEL_MAP[topic] ||
    TOPIC_LABEL_MAP[type] ||
    (notification?.topic ? String(notification.topic) : null);

  const isAppointmentKeyword =
    type.includes("APPOINTMENT") ||
    titleLower.includes("lịch hẹn") ||
    titleLower.includes("lịch tư vấn") ||
    titleLower.includes("nhắc lịch");

  // 1. Hủy lịch hẹn
  if (
    type.includes("CANCEL") ||
    titleLower.includes("hủy lịch") ||
    titleLower.includes("đã hủy")
  ) {
    return {
      Icon: CalendarX,
      boxClass: "bg-rose-50 text-rose-600 border-rose-100",
      badgeClass: "bg-rose-50 text-rose-700 border-rose-200/80",
      label: resolvedLabel || "Hủy lịch hẹn",
      isAppointment: true,
    };
  }

  // 2. Đặt lịch thành công / Xác nhận / Dời lịch
  if (
    type.includes("BOOK") ||
    type.includes("CONFIRM") ||
    titleLower.includes("đặt lịch thành công") ||
    titleLower.includes("xác nhận lịch") ||
    titleLower.includes("dời lịch") ||
    (isAppointmentKeyword && titleLower.includes("thành công"))
  ) {
    return {
      Icon: CalendarCheck,
      boxClass: "bg-emerald-50 text-emerald-600 border-emerald-100",
      badgeClass: "bg-emerald-50 text-emerald-700 border-emerald-200/80",
      label: resolvedLabel || "Lịch hẹn tư vấn",
      isAppointment: true,
    };
  }

  // 3. Nhắc lịch hẹn
  if (type === "APPOINTMENT_REMINDER" || isAppointmentKeyword) {
    return {
      Icon: BellRing,
      boxClass: "bg-amber-50 text-amber-600 border-amber-100",
      badgeClass: "bg-amber-50 text-amber-700 border-amber-200/80",
      label: resolvedLabel || "Nhắc lịch hẹn",
      isAppointment: true,
    };
  }

  // 4. Cẩm nang sức khỏe tinh thần
  if (
    type.includes("HANDBOOK") ||
    topic.includes("HANDBOOK") ||
    titleLower.includes("cẩm nang") ||
    titleLower.includes("bài viết")
  ) {
    return {
      Icon: BookOpen,
      boxClass: "bg-blue-50 text-blue-600 border-blue-100",
      badgeClass: "bg-blue-50 text-blue-700 border-blue-200/80",
      label: resolvedLabel || "Cẩm nang tinh thần",
      isAppointment: false,
    };
  }

  // 5. Kết quả tư vấn / Phiếu tư vấn / Đề xuất khám chuyên sâu
  if (
    type.includes("CHECKUP") ||
    type.includes("RESULT") ||
    type.includes("TRANSFER") ||
    titleLower.includes("kết quả") ||
    titleLower.includes("phiếu tư vấn") ||
    titleLower.includes("hoàn tất") ||
    titleLower.includes("chuyên sâu")
  ) {
    return {
      Icon: FileCheck2,
      boxClass: "bg-blue-50 text-blue-600 border-blue-100",
      badgeClass: "bg-blue-50 text-blue-700 border-blue-200/80",
      label: resolvedLabel || "Kết quả tư vấn",
      isAppointment: false,
    };
  }

  // 6. Thông báo từ Admin / Nhà trường
  if (BROADCAST_KEYS.has(type) || BROADCAST_KEYS.has(topic)) {
    return {
      Icon: Megaphone,
      boxClass: "bg-indigo-50 text-indigo-600 border-indigo-100",
      badgeClass: "bg-indigo-50 text-indigo-700 border-indigo-200/80",
      label: resolvedLabel || "Thông báo từ nhà trường",
      isAppointment: false,
    };
  }

  // Mặc định
  return {
    Icon: Bell,
    boxClass: "bg-slate-50 text-slate-600 border-slate-200",
    badgeClass: "bg-slate-100 text-slate-700 border-slate-200",
    label: resolvedLabel || "Thông báo hệ thống",
    isAppointment: false,
  };
}
