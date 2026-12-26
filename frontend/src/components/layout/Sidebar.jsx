import { NavLink, useLocation } from "react-router-dom";
import { Clock, Heart, Menu, ShieldCheck, X } from "lucide-react";
import { navigation } from "../../config/navigation";
import { useAuth } from "../../hooks/useAuth";
import { ROLE_LABELS } from "../../config/roles";

const SIDEBAR_CONTEXT = {
  SINH_VIEN: {
    Icon: ShieldCheck,
    title: "Tư vấn tâm lý 1–1",
    subtitle: "Bảo mật thông tin · Thứ 2 – Thứ 7",
  },
  NHAN_VIEN_Y_TE: {
    Icon: Clock,
    title: "Phiên tư vấn chuẩn",
    subtitle: "30 phút / ca · Hồ sơ bảo mật",
  },
  BAN_QUAN_LY: {
    Icon: ShieldCheck,
    title: "Điều phối học đường",
    subtitle: "Ẩn dữ liệu lâm sàng nhạy cảm",
  },
};


const SHORT_NAV_LABELS = {
  "/dashboard": "Tổng quan",
  "/profile": "Hồ sơ",
  "/lich-kham": "Đặt lịch",
  "/mental-health": "Tinh thần",
  "/health-knowledge": "Cẩm nang",
  "/medical-list": "Hôm nay",
  "/shifts": "Lịch trực",
  "/medical-records": "Hồ sơ TV",
  "/admin/appointments": "Lịch hẹn",
  "/admin/counseling-results": "Kết quả",
  "/admin/accounts": "Tài khoản",
  "/admin/notifications": "Thông báo",
};

export default function Sidebar({
  collapsed,
  mobile = false,
  onToggle,
  onNavigate,
}) {
  const { user } = useAuth();
  const { pathname } = useLocation();
  return (
    <aside
      className={`app-sidebar ${collapsed ? "is-collapsed" : ""} ${mobile ? "is-mobile" : ""}`}
    >
      <div className="sidebar-brand">
        {collapsed && !mobile ? (
          <button className="brand-icon" onClick={onToggle} aria-label="Mở rộng menu" title="Mở rộng menu" aria-expanded={false}>
            <Heart size={23} />
          </button>
        ) : (
          <span className="brand-icon"><Heart size={23} /></span>
        )}
        <div className="sidebar-label">
          <strong>UniCare</strong>
          <small>Y TẾ HỌC ĐƯỜNG</small>
        </div>
        {(!collapsed || mobile) && <button
          className="icon-button sidebar-toggle"
          aria-label={
            mobile
              ? "Đóng menu điều hướng"
              : collapsed
                ? "Mở rộng menu"
                : "Thu gọn menu"
          }
          onClick={onToggle}
        >
          {mobile ? <X size={19} /> : <Menu size={19} />}
        </button>}
      </div>
      <nav className="sidebar-nav" aria-label="Điều hướng chính">
        <p className="nav-label sidebar-label">{ROLE_LABELS[user?.role]}</p>
        {(navigation[user?.role] || []).map(({ to, label, icon: Icon, activePaths }) => {
          const shortLabel =
            user?.role === "BAN_QUAN_LY" && to === "/dashboard"
              ? "Điều hành"
              : SHORT_NAV_LABELS[to] || label.split(" ").slice(0, 2).join(" ");
          return (
            <NavLink
              key={to}
              to={to}
              aria-label={label}
              title={label}
              onClick={onNavigate}
              className={({ isActive }) =>
                `sidebar-link ${(isActive || activePaths?.includes(pathname)) ? "selected" : ""}`
              }
            >
              <Icon size={19} aria-hidden="true" />
              <span className="sidebar-label">{label}</span>
              <span className="unicare-dock-short-label" aria-hidden="true">{shortLabel}</span>
            </NavLink>
          );
        })}
      </nav>
      {(!collapsed || mobile) && SIDEBAR_CONTEXT[user?.role] && (() => {
        const { Icon: ContextIcon, title, subtitle } = SIDEBAR_CONTEXT[user.role];
        return (
          <div className="unicare-sidebar-card">
            <span className="unicare-sidebar-card-icon" aria-hidden="true">
              <ContextIcon size={17} />
            </span>
            <div>
              <strong>{title}</strong>
              <p>{subtitle}</p>
            </div>
          </div>
        );
      })()}
    </aside>
  );
}
