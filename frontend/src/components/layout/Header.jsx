import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Bell, ChevronDown, KeyRound, LogOut, Menu, Search, User } from "lucide-react";
import { useAuth } from "../../hooks/useAuth";
import { ROLE_LABELS } from "../../config/roles";
import { navigation } from "../../config/navigation";
import { normalizeSearch } from "../../utils/search";
import ChangePasswordModal from "../ChangePasswordModal";

export default function Header({ onOpenSidebar }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [panel, setPanel] = useState(null);
  const [changePasswordOpen, setChangePasswordOpen] = useState(false);
  const [query, setQuery] = useState("");
  const [searchOpen, setSearchOpen] = useState(false);
  const searchRegion = useRef(null);
  const searchInput = useRef(null);
  const searchResults = (navigation[user?.role] || []).filter((item) => normalizeSearch([item.label, item.searchTerms].filter(Boolean).join(" ")).includes(normalizeSearch(query.trim())));
  const region = useRef(null);
  const trigger = useRef(null);
  const name = user?.fullName || user?.name || user?.username || "Người dùng";
  const isDoctor = user?.role === "NHAN_VIEN_Y_TE";
  const isStudent = user?.role === "SINH_VIEN";
  const doctorName = name.startsWith("BS") || name.startsWith("Bác sĩ") ? name : `BS. ${name}`;
  const displayName = isDoctor ? doctorName : name;
  const userSubtitle = isDoctor
    ? `${user?.specialty || "Bác sĩ Đa khoa"} · Mã NV: ${user?.staffCode || user?.username || "NV001"}`
    : isStudent
    ? `Sinh viên · Mã ${user?.studentCode || user?.username || "20240182"}`
    : `${ROLE_LABELS[user?.role] || "Quản trị viên"} · ${user?.username}`;

  const initials = name
    .split(" ")
    .filter(Boolean)
    .slice(-2)
    .map((part) => part[0])
    .join("");

  useEffect(() => {
    function outside(event) {
      if (!region.current?.contains(event.target)) setPanel(null);
      if (!searchRegion.current?.contains(event.target)) setSearchOpen(false);
    }
    function escape(event) {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "k") {
        event.preventDefault();
        searchInput.current?.focus();
        setSearchOpen(true);
      }
      if (event.key === "Escape") {
        setSearchOpen(false);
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
          <div className="header-search" ref={searchRegion} onBlur={(event) => {
            if (!event.currentTarget.contains(event.relatedTarget)) setSearchOpen(false);
          }}>
            <form role="search" onSubmit={(event) => {
              event.preventDefault();
              if (searchResults.length) {
                navigate(searchResults[0].to);
                setSearchOpen(false);
                searchInput.current?.blur();
              }
            }}>
              <Search size={17} aria-hidden="true" />
              <input ref={searchInput} aria-label="Tìm kiếm chức năng" placeholder={isStudent ? "Tìm bài viết sức khỏe, lịch hẹn của tôi..." : "Tìm sinh viên, hồ sơ, lịch khám..."} value={query}
                onFocus={() => setSearchOpen(true)} onChange={(event) => { setQuery(event.target.value); setSearchOpen(true); }}
                aria-expanded={searchOpen} aria-controls="header-search-results" />
              <kbd title="Ctrl K hoặc Command K">⌘ K</kbd>
            </form>
            {searchOpen && <div className="header-search-results" id="header-search-results">
              <p>Tìm nhanh chức năng</p>
              {searchResults.map(({ to, label, icon: Icon }) => <button key={to} type="button" onClick={() => {
                navigate(to); setSearchOpen(false); setQuery(""); searchInput.current?.focus(); setSearchOpen(false);
              }}><Icon size={17} />{label}</button>)}
              {!searchResults.length && <p>Không tìm thấy chức năng phù hợp.</p>}
            </div>}
          </div>
        </div>
        <div className="header-actions" ref={region}>
          <button
            className="icon-button"
            aria-label="Thông báo"
            aria-expanded={panel === "notifications"}
            onClick={(event) => toggle(event, "notifications")}
          >
            <Bell size={20} />
          </button>
          <span className="header-divider" />
          <button
            className="profile-trigger"
            aria-label="Menu cá nhân"
            aria-expanded={panel === "profile"}
            onClick={(event) => toggle(event, "profile")}
          >
            <span className="avatar">{initials}</span>
            <span className="profile-copy">
              <strong>{displayName}</strong>
              <small>{userSubtitle}</small>
            </span>
            <ChevronDown size={15} />
          </button>
          {panel === "notifications" && (
            <section
              className="header-popover notification-popover"
              aria-label="Thông báo"
            >
              <h2>Thông báo</h2>
              <Bell size={25} />
              <p>Chưa có thông báo để hiển thị.</p>
              <small>Thông báo sẽ xuất hiện khi dịch vụ được kết nối.</small>
            </section>
          )}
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
