import {
  Bell,
  BellRing,
  BookOpen,
  CalendarCheck,
  CalendarDays,
  CalendarX,
  ClipboardCheck,
  FileCheck2,
  Megaphone,
} from "lucide-react";

export const NOTIFICATIONS_UPDATED_EVENT = "unicare:notifications-updated";

export function emitNotificationsUpdated() {
  if (typeof window !== "undefined") {
    window.dispatchEvent(new CustomEvent(NOTIFICATIONS_UPDATED_EVENT));
  }
}

export const NOTIFICATION_FILTER_TYPES = {
  APPOINTMENT_REMINDER: "Nhắc / Lịch hẹn",
  BROADCAST: "Thông báo toàn trường",
  COUNSELING_RESULT: "Kết quả tư vấn",
  HANDBOOK_REVIEW: "Duyệt cẩm nang",
};

const TOPIC_LABEL_MAP = {
  APPOINTMENT_REMINDER: "Nhắc lịch hẹn",
  APPOINTMENT_BOOKED: "Đặt lịch thành công",
  APPOINTMENT_CANCELED: "Hủy lịch hẹn",
  APPOINTMENT_RESCHEDULED: "Dời lịch hẹn",
  BROADCAST: "Thông báo toàn trường",
  MEDICAL_NOTICE: "Thông báo toàn trường",
  COUNSELING_RESULT: "Kết quả tư vấn",
  HANDBOOK_REVIEW: "Duyệt cẩm nang",
  HANDBOOK_SUBMITTED: "Cẩm nang chờ duyệt",
  HANDBOOK_APPROVED: "Cẩm nang đã duyệt",
  HANDBOOK_REJECTED: "Cẩm nang bị từ chối",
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
    (notification?.topic && !/^[A-Z0-9_]+$/.test(String(notification.topic).trim())
      ? String(notification.topic)
      : null);

  const isAppointmentKeyword =
    type.includes("APPOINTMENT") ||
    titleLower.includes("lịch hẹn") ||
    titleLower.includes("lịch tư vấn") ||
    titleLower.includes("nhắc lịch");

  // 1. Duyệt cẩm nang / Bài viết cẩm nang
  if (
    type === "HANDBOOK_REVIEW" ||
    type.includes("HANDBOOK") ||
    topic.includes("HANDBOOK") ||
    titleLower.includes("cẩm nang") ||
    titleLower.includes("bài viết")
  ) {
    return {
      Icon: BookOpen,
      boxClass: "bg-purple-50 text-purple-600 border-purple-100",
      badgeClass: "bg-purple-50 text-purple-700 border-purple-200/80",
      label: resolvedLabel || "Duyệt cẩm nang",
      category: "HANDBOOK_REVIEW",
      isAppointment: false,
    };
  }

  // 2. Kết quả tư vấn / Phiếu tư vấn / Đề xuất khám chuyên sâu
  if (
    type === "COUNSELING_RESULT" ||
    type.includes("CHECKUP") ||
    type.includes("RESULT") ||
    type.includes("TRANSFER") ||
    titleLower.includes("kết quả tư vấn") ||
    titleLower.includes("phiếu tư vấn") ||
    titleLower.includes("hoàn tất buổi tư vấn") ||
    titleLower.includes("chuyên sâu")
  ) {
    return {
      Icon: FileCheck2,
      boxClass: "bg-blue-50 text-blue-600 border-blue-100",
      badgeClass: "bg-blue-50 text-blue-700 border-blue-200/80",
      label: resolvedLabel || "Kết quả tư vấn",
      category: "COUNSELING_RESULT",
      isAppointment: false,
    };
  }

  // 3. Hủy lịch hẹn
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
      category: "APPOINTMENT_REMINDER",
      isAppointment: true,
    };
  }

  // 4. Đặt lịch thành công / Xác nhận / Dời lịch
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
      category: "APPOINTMENT_REMINDER",
      isAppointment: true,
    };
  }

  // 5. Nhắc lịch hẹn
  if (type === "APPOINTMENT_REMINDER" || isAppointmentKeyword) {
    return {
      Icon: BellRing,
      boxClass: "bg-amber-50 text-amber-600 border-amber-100",
      badgeClass: "bg-amber-50 text-amber-700 border-amber-200/80",
      label: resolvedLabel || "Nhắc lịch hẹn",
      category: "APPOINTMENT_REMINDER",
      isAppointment: true,
    };
  }

  // 6. Thông báo từ Admin / Nhà trường
  if (BROADCAST_KEYS.has(type) || BROADCAST_KEYS.has(topic)) {
    return {
      Icon: Megaphone,
      boxClass: "bg-indigo-50 text-indigo-600 border-indigo-100",
      badgeClass: "bg-indigo-50 text-indigo-700 border-indigo-200/80",
      label: resolvedLabel || "Thông báo toàn trường",
      category: "BROADCAST",
      isAppointment: false,
    };
  }

  // Mặc định
  return {
    Icon: Bell,
    boxClass: "bg-slate-50 text-slate-600 border-slate-200",
    badgeClass: "bg-slate-100 text-slate-700 border-slate-200",
    label: resolvedLabel || "Thông báo hệ thống",
    category: "SYSTEM",
    isAppointment: false,
  };
}

/**
 * Xác định nút điều hướng nhanh (CTA) trong Modal chi tiết thông báo theo vai trò & loại thông báo (Vấn đề 17).
 */
export function getNotificationQuickAction(notification, role) {
  if (!notification || !role) return null;
  const visual = getNotificationVisual(notification);
  const category = visual.category;

  if (role === "BAN_QUAN_LY") {
    if (category === "COUNSELING_RESULT") {
      return {
        label: "Xem tiếp nhận kết quả",
        to: "/admin/counseling-results",
        Icon: ClipboardCheck,
      };
    }
    if (category === "HANDBOOK_REVIEW") {
      return {
        label: "Mở trang Cẩm nang",
        to: "/health-knowledge?tab=approval",
        Icon: BookOpen,
      };
    }
    return null;
  }

  if (role === "SINH_VIEN") {
    if (category === "COUNSELING_RESULT") {
      return {
        label: "Xem lịch sử & kết quả",
        to: "/lich-su-kham",
        Icon: FileCheck2,
      };
    }
    if (category === "APPOINTMENT_REMINDER" || visual.isAppointment) {
      return {
        label: "Xem lịch hẹn của tôi",
        to: "/lich-hen-cua-toi",
        Icon: CalendarDays,
      };
    }
    return null;
  }

  if (role === "NHAN_VIEN_Y_TE") {
    if (category === "HANDBOOK_REVIEW") {
      return {
        label: "Mở trang Cẩm nang",
        to: "/health-knowledge?tab=mine",
        Icon: BookOpen,
      };
    }
    return null;
  }

  return null;
}
