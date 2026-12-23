import {
  Activity,
  BookOpen,
  Clock,
  Heart,
  LayoutDashboard,
  ClipboardList,
  ClipboardCheck,
  ChartColumn,
  Bell,
  Users,
  CalendarRange,
  CalendarCheck,
} from "lucide-react";

export const navigation = {
  SINH_VIEN: [
    { to: "/dashboard", label: "Bảng điều khiển", icon: LayoutDashboard },
    { to: "/profile", label: "Hồ sơ sức khỏe", icon: Heart },
    { to: "/lich-kham", label: "Tư vấn & Lịch hẹn", icon: CalendarRange, activePaths: ["/lich-kham", "/lich-hen-cua-toi", "/lich-su-kham"] },
    { to: "/mental-health", label: "Sức khỏe tinh thần", icon: Activity },
    {
      to: "/health-knowledge",
      label: "Cẩm nang tinh thần",
      searchTerms: "bài viết sức khỏe tinh thần cẩm nang",
      icon: BookOpen,
    },
  ],
  NHAN_VIEN_Y_TE: [
    { to: "/medical-list", label: "Lịch tư vấn hôm nay", icon: Clock, activePaths: ["/medical-list", "/doctor/appointments"] },
    { to: "/shifts", label: "Lịch trực tư vấn", icon: CalendarRange },
    { to: "/health-knowledge", label: "Cẩm nang sức khỏe tinh thần", icon: BookOpen },
    { to: "/medical-records", label: "Hồ sơ tư vấn", icon: ClipboardList },
  ],
  BAN_QUAN_LY: [
    { to: "/dashboard", label: "Bảng điều hành", icon: ChartColumn },
    { to: "/admin/appointments", label: "Quản lý lịch hẹn", icon: CalendarCheck },
    { to: "/admin/counseling-results", label: "Tiếp nhận kết quả tư vấn", icon: ClipboardCheck },
    { to: "/shifts", label: "Quản lý lịch trực & ca", icon: CalendarRange },
    { to: "/health-knowledge", label: "Cẩm nang sức khỏe tinh thần", icon: BookOpen },
    { to: "/admin/accounts", label: "Quản lý tài khoản", icon: Users },
    { to: "/admin/notifications", label: "Thông báo toàn trường", icon: Bell },
  ],
};
