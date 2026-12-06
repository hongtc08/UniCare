import {
  Activity,
  BookOpen,
  Clock,
  Heart,
  LayoutDashboard,
  ClipboardList,
  ChartColumn,
  FileChartColumn,
  Bell,
  Users,
  FolderTree,
  CalendarRange,
  CalendarCheck,
} from "lucide-react";

export const navigation = {
  SINH_VIEN: [
    { to: "/dashboard", label: "Bảng điều khiển", icon: LayoutDashboard },
    { to: "/profile", label: "Hồ sơ sức khỏe", icon: Heart },
    { to: "/lich-kham", label: "Đặt lịch tư vấn", icon: CalendarRange },
    { to: "/lich-hen-cua-toi", label: "Lịch hẹn của tôi", icon: Clock },
    { to: "/lich-su-kham", label: "Lịch sử tư vấn", icon: ClipboardList },
    { to: "/mental-health", label: "Sức khỏe tinh thần", icon: Activity },
    {
      to: "/health-knowledge",
      label: "Cẩm nang tinh thần",
      searchTerms: "bài viết sức khỏe tinh thần cẩm nang",
      icon: BookOpen,
    },
  ],
  NHAN_VIEN_Y_TE: [
    { to: "/medical-list", label: "Lịch tư vấn hôm nay", icon: Clock },
    { to: "/shifts", label: "Lịch trực tư vấn", icon: CalendarRange },
    { to: "/health-knowledge", label: "Cẩm nang sức khỏe tinh thần", icon: BookOpen },
    { to: "/medical-records", label: "Hồ sơ tư vấn", icon: ClipboardList },
  ],
  BAN_QUAN_LY: [
    { to: "/dashboard", label: "Bảng điều hành", icon: ChartColumn },
    { to: "/admin/appointments", label: "Quản lý lịch hẹn", icon: CalendarCheck },
    { to: "/shifts", label: "Quản lý lịch trực & ca", icon: CalendarRange },
    { to: "/health-knowledge", label: "Cẩm nang sức khỏe tinh thần", icon: BookOpen },
    { to: "/admin/accounts", label: "Quản lý tài khoản", icon: Users },
    { to: "/admin/catalogs", label: "Danh mục dùng chung", icon: FolderTree },
    { to: "/admin/reports", label: "Thống kê & báo cáo", icon: FileChartColumn },
    { to: "/admin/notifications", label: "Thông báo & Cẩm nang", icon: Bell },
  ],
};
