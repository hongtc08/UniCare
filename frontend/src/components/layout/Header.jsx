import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { ChevronDown, KeyRound, LogOut, Menu, User } from "lucide-react";
import { useAuth } from "../../hooks/useAuth";
import { ROLE_LABELS } from "../../config/roles";
import ChangePasswordModal from "../ChangePasswordModal";
import NotificationBellDropdown from "./NotificationBellDropdown";

export default function Header({ onOpenSidebar }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [panel, setPanel] = useState(null);
  const [changePasswordOpen, setChangePasswordOpen] = useState(false);
  const region = useRef(null);
  const trigger = useRef(null);
  const name = user?.fullName || user?.name || user?.username || "Người dùng";
  const isDoctor = user?.role === "NHAN_VIEN_Y_TE";
  const isStudent = user?.role === "SINH_VIEN";
  const displayName = name;

  const roleStyle = isStudent
    ? {
        avatarClass: "bg-gradient-to-br from-blue-500 to-indigo-600 text-white",
        badgeClass: "bg-blue-50 text-blue-700 border-blue-200/70",
        badgeLabel: "Sinh viên",
        code: user?.studentCode || user?.username || "",
      }
    : isDoctor
    ? {
        avatarClass: "bg-gradient-to-br from-emerald-500 to-teal-600 text-white",
        badgeClass: "bg-emerald-50 text-emerald-700 border-emerald-200/70",
        badgeLabel: "Chuyên gia",
        code: user?.staffCode || user?.username || "",
      }
    : {
        avatarClass: "bg-gradient-to-br from-indigo-500 to-violet-600 text-white",
        badgeClass: "bg-violet-50 text-violet-700 border-violet-200/70",
        badgeLabel: "Phòng CTSV",
        code: user?.username || "",
      };

  const initials = name
    .split(" ")
    .filter(Boolean)
    .slice(-2)
    .map((part) => part[0])
    .join("")
    .toUpperCase();

  useEffect(() => {
    function outside(event) {
      if (!region.current?.contains(event.target)) setPanel(null);
    }
    function escape(event) {
      if (event.key === "Escape") {
        setPanel(null);
        if (region.current?.contains(document.activeElement)) trigger.current?.focus();
      }
    }
    document.addEventListener("pointerdown", outside);
    document.addEventListener("keydown", escape);
    return () => {
      document.removeEventListener("pointerdown", outside);
      document.removeEventListener("keydown", escape);
    };
  }, []);

  function toggle(event, next) {
    trigger.current = event.currentTarget;
    setPanel((current) => (current === next ? null : next));
  }

  return (
    <>
      <header className="app-header">
        <div className="header-start">
          <button
            className="icon-button mobile-menu"
            aria-label="Mở menu điều hướng"
            onClick={onOpenSidebar}
          >
            <Menu size={21} />
          </button>
        </div>
        <div className="flex items-center gap-3 ml-auto relative" ref={region}>
          <NotificationBellDropdown
            isOpen={panel === "notifications"}
            onToggle={(event) => toggle(event, "notifications")}
            onClose={() => setPanel(null)}
          />
          <button
            type="button"
            className="flex items-center gap-3 pl-1.5 pr-3 py-1.5 rounded-2xl border border-transparent hover:border-slate-200/80 hover:bg-slate-50/90 transition-all cursor-pointer"
            aria-label="Menu cá nhân"
            aria-expanded={panel === "profile"}
            onClick={(event) => toggle(event, "profile")}
          >
            <span
              className={`w-9 h-9 rounded-xl font-bold text-xs shadow-xs ring-2 ring-white flex items-center justify-center shrink-0 ${roleStyle.avatarClass}`}
            >
              {initials}
            </span>
            <span className="hidden sm:flex flex-col text-left min-w-0">
              <strong className="text-sm font-semibold text-slate-900 leading-tight truncate">
                {displayName}
              </strong>
              <span className="flex items-center gap-1.5 mt-0.5">
                <span
                  className={`px-1.5 py-0.2 rounded-md text-[11px] font-semibold border leading-snug ${roleStyle.badgeClass}`}
                >
                  {roleStyle.badgeLabel}
                </span>
                {roleStyle.code && (
                  <span className="text-xs font-medium text-slate-500 tabular-nums truncate">
                    {roleStyle.code}
                  </span>
                )}
              </span>
            </span>
            <ChevronDown
              className={`w-4 h-4 text-slate-400 ml-1 shrink-0 transition-transform duration-200 ${
                panel === "profile" ? "rotate-180 text-slate-600" : ""
              }`}
            />
          </button>
          {panel === "profile" && (
            <div className="header-popover profile-popover">
              <div className="popover-identity">
                <strong>{name}</strong>
                <small>{ROLE_LABELS[user?.role]}</small>
              </div>
              <button
                onClick={() => {
                  setPanel(null);
                  navigate("/profile");
                }}
              >
                <User size={17} />
                Trang cá nhân
              </button>
              <button
                onClick={() => {
                  setPanel(null);
                  setChangePasswordOpen(true);
                }}
              >
                <KeyRound size={17} />
                Đổi mật khẩu
              </button>
              <button
                className="text-danger"
                onClick={() => {
                  logout();
                  navigate("/login");
                }}
              >
                <LogOut size={17} />
                Đăng xuất
              </button>
            </div>
          )}
        </div>
      </header>
      <ChangePasswordModal
        isOpen={changePasswordOpen}
        onClose={() => setChangePasswordOpen(false)}
      />
    </>
  );
}
