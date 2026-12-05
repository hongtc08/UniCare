import { Activity, BookOpen, Clock, Heart, LayoutDashboard, ClipboardList, TriangleAlert, ChartColumn, FileChartColumn, Bell, Settings, Users, FolderTree, CalendarRange } from "lucide-react";

export const navigation = {
  SINH_VIEN: [
    { to: "/dashboard", label: "Bảng điều khiển", icon: LayoutDashboard },
    { to: "/profile", label: "Hồ sơ sức khỏe", icon: Heart },
    { to: "/lich-kham", label: "Đặt lịch khám", icon: CalendarRange },
    { to: "/lich-hen-cua-toi", label: "Lịch hẹn của tôi", icon: Clock },
    { to: "/lich-su-kham", label: "Lịch sử khám bệnh", icon: ClipboardList },
    { to: "/mental-health", label: "Sức khỏe tinh thần", icon: Activity },
    { to: "/health-knowledge", label: "Kiến thức sức khỏe", searchTerms: "bài viết sức khỏe cẩm nang", icon: BookOpen },
  ],
  NHAN_VIEN_Y_TE: [
    { to: "/medical-list", label: "Lịch hôm nay", icon: Clock },
    { to: "/shifts", label: "Lịch trực ca khám", icon: CalendarRange },
    { to: "/medical-records", label: "Hồ sơ bệnh án", icon: ClipboardList },
    { to: "/emergency", label: "Cấp cứu & Chuyển viện", icon: TriangleAlert },
  ],
  BAN_QUAN_LY: [
    { to: "/dashboard", label: "Bảng điều hành", icon: ChartColumn },
    { to: "/shifts", label: "Quản lý lịch trực & ca", icon: CalendarRange },
    { to: "/admin/accounts", label: "Quản lý tài khoản", icon: Users },
    { to: "/admin/catalogs", label: "Danh mục dùng chung", icon: FolderTree },
    { to: "/admin/reports", label: "Thống kê & báo cáo", icon: FileChartColumn },
    { to: "/admin/notifications", label: "Trung tâm thông báo", icon: Bell },
    { to: "/admin/settings", label: "Cài đặt hệ thống", icon: Settings },
  ],
};
