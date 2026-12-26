import { useEffect, useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { useLocation, useNavigate } from "react-router-dom";
import {
  Activity,
  Bell,
  BookOpen,
  CalendarCheck,
  CalendarPlus,
  ClipboardCheck,
  ClipboardList,
  FileSpreadsheet,
  KeyRound,
  Megaphone,
  NotebookPen,
  Search,
  Stethoscope,
  TrendingUp,
  User,
  Users,
  X,
} from "lucide-react";
import { useAuth } from "../../hooks/useAuth";
import { navigation } from "../../config/navigation";
import { normalizeSearch } from "../../utils/search";
import { handbookApi } from "../../api/handbookApi";
import { appointmentApi } from "../../api/appointmentApi";
import { adminApi } from "../../api/adminApi";

const ROLE_QUICK_ACTIONS = {
  SINH_VIEN: [
    {
      id: "action-journal",
      label: "Ghi nhật ký tâm trạng hôm nay",
      meta: "Mở thẳng tab Nhật ký",
      icon: NotebookPen,
      to: "/mental-health?tab=journal",
      searchTerms: "nhat ky tam trang cam xuc hom nay mood journal",
    },
    {
      id: "action-dass",
      label: "Làm bài đánh giá DASS-21",
      meta: "Sàng lọc trầm cảm, lo âu, căng thẳng",
      icon: Activity,
      to: "/mental-health?tab=assessment",
      searchTerms: "test dass 21 danh gia tam ly cang thang lo au",
    },
    {
      id: "action-trend",
      label: "Xem biểu đồ xu hướng tinh thần",
      meta: "Lịch sử các lần đánh giá",
      icon: TrendingUp,
      to: "/mental-health?tab=history",
      searchTerms: "bieu do xu huong lich su dass",
    },
    {
      id: "action-book",
      label: "Đặt lịch tư vấn tâm lý mới",
      meta: "Chọn ngày và chuyên gia",
      icon: CalendarPlus,
      to: "/lich-kham",
      searchTerms: "dat lich hen tu van chuyen gia bac si",
    },
    {
      id: "action-profile",
      label: "Cập nhật hồ sơ sức khỏe & BHYT",
      meta: "Chỉ số BMI và thẻ bảo hiểm",
      icon: User,
      to: "/profile",
      searchTerms: "cap nhat bhyt bao hiem bmi chieu cao can nang ho so",
    },
  ],
  NHAN_VIEN_Y_TE: [
    {
      id: "action-doctor-today",
      label: "Xem lịch tư vấn hôm nay",
      meta: "Danh sách sinh viên đã đặt",
      icon: CalendarCheck,
      to: "/medical-list",
      searchTerms: "lich tu van hom nay sinh vien kham",
    },
    {
      id: "action-shifts",
      label: "Mở / quản lý ca trực",
      meta: "Cấu hình khung giờ tư vấn",
      icon: CalendarPlus,
      to: "/shifts",
      searchTerms: "mo ca truc lich truc khung gio",
    },
    {
      id: "action-records",
      label: "Tra cứu hồ sơ bệnh án",
      meta: "Phiếu tư vấn đã lưu",
      icon: Stethoscope,
      to: "/medical-records",
      searchTerms: "ho so benh an phieu tu van tra cuu",
    },
    {
      id: "action-doctor-handbook",
      label: "Soạn bài cẩm nang sức khỏe",
      meta: "Gửi Phòng CTSV duyệt xuất bản",
      icon: BookOpen,
      to: "/health-knowledge?tab=mine",
      searchTerms: "soan viet bai cam nang suc khoe gui duyet ctsv",
    },
  ],
  BAN_QUAN_LY: [
    {
      id: "action-import",
      label: "Quản lý & Import Excel tài khoản",
      meta: "Thêm nhanh danh sách sinh viên",
      icon: FileSpreadsheet,
      to: "/admin/accounts",
      searchTerms: "import excel sinh vien tai khoan tao moi",
    },
    {
      id: "action-counseling-review",
      label: "Duyệt kết quả tư vấn",
      meta: "Theo dõi báo cáo từ chuyên gia",
      icon: ClipboardCheck,
      to: "/admin/counseling-results",
      searchTerms: "duyet ket qua tu van ctsv",
    },
    {
      id: "action-admin-appointments",
      label: "Quản lý lịch hẹn toàn trường",
      meta: "Xem, lọc và điều phối lịch",
      icon: CalendarCheck,
      to: "/admin/appointments",
      searchTerms: "quan ly lich hen toan truong",
    },
    {
      id: "action-admin-notify",
      label: "Gửi thông báo & duyệt cẩm nang",
      meta: "Phát thông báo toàn trường",
      icon: Megaphone,
      to: "/admin/notifications",
      searchTerms: "gui thong bao duyet cam nang",
    },
  ],
};

const TOPIC_LABELS = {
  STRESS_MANAGEMENT: "Quản lý căng thẳng",
  RELAXATION: "Thư giãn",
  SLEEP_HYGIENE: "Cải thiện giấc ngủ",
  ANXIETY_COPING: "Đối phó lo âu",
  EMOTION_BALANCE: "Cân bằng cảm xúc",
};

const STATUS_LABELS = {
  PENDING: "Chờ xác nhận",
  CONFIRMED: "Đã xác nhận",
  COMPLETED: "Đã hoàn thành",
  CANCELED: "Đã hủy",
  CANCELLED: "Đã hủy",
  NO_SHOW: "Vắng mặt",
};

const ACCOUNT_ROLE_LABELS = {
  SINH_VIEN: "Sinh viên",
  NHAN_VIEN_Y_TE: "Chuyên gia",
  BAN_QUAN_LY: "Phòng CTSV",
};

function getPageItems(role) {
  const base = (navigation[role] || []).map((item) => ({
    id: `page-${item.to}`,
    to: item.to,
    label: item.label,
    icon: item.icon,
    searchTerms: item.searchTerms || "",
  }));

  const extras = [];
  if (role === "SINH_VIEN") {
    extras.push(
      {
        id: "page-/lich-hen-cua-toi",
        to: "/lich-hen-cua-toi",
        label: "Lịch hẹn của tôi",
        icon: CalendarCheck,
        searchTerms: "doi lich huy lich sap toi",
      },
      {
        id: "page-/lich-su-kham",
        to: "/lich-su-kham",
        label: "Lịch sử tư vấn",
        icon: ClipboardList,
        searchTerms: "ket qua phieu tu van chuyen sau",
      },
    );
  }
  if (role === "NHAN_VIEN_Y_TE" || role === "BAN_QUAN_LY") {
    extras.push({
      id: "page-/profile",
      to: "/profile",
      label: "Trang cá nhân",
      icon: User,
      searchTerms: "doi mat khau tai khoan",
    });
  }
  extras.push({
    id: "page-/notifications",
    to: "/notifications",
    label: "Thông báo",
    icon: Bell,
    searchTerms: "chuong nhac lich toan truong",
  });

  const seen = new Set();
  return [...base, ...extras].filter((item) => {
    if (seen.has(item.to)) return false;
    seen.add(item.to);
    return true;
  });
}

export default function CommandPalette({ isOpen, onClose, onOpenChangePassword }) {
  const { user } = useAuth();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const role = user?.role;

  const [query, setQuery] = useState("");
  const [activeIndex, setActiveIndex] = useState(0);
  const [handbooks, setHandbooks] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [accounts, setAccounts] = useState([]);
  const [loading, setLoading] = useState(false);

  const inputRef = useRef(null);
  const itemRefs = useRef([]);

  useEffect(() => {
    if (!isOpen) return undefined;

    const controller = new AbortController();
    let cancelled = false;

    const frame = requestAnimationFrame(() => {
      setQuery("");
      setActiveIndex(0);
      inputRef.current?.focus();
    });

    const loadData = async () => {
      setLoading(true);
      const tasks = [
        handbookApi
          .list({}, controller.signal)
          .then((data) => {
            if (!cancelled && Array.isArray(data)) setHandbooks(data);
          })
          .catch(() => {}),
      ];

      if (role === "SINH_VIEN") {
        tasks.push(
          appointmentApi
            .mine(controller.signal)
            .then((data) => {
              if (!cancelled && Array.isArray(data)) setAppointments(data);
            })
            .catch(() => {}),
        );
      } else if (role === "BAN_QUAN_LY") {
        tasks.push(
          adminApi
            .list("accounts")
            .then((data) => {
              if (!cancelled && Array.isArray(data)) setAccounts(data);
            })
            .catch(() => {}),
        );
      }

      await Promise.allSettled(tasks);
      if (!cancelled) setLoading(false);
    };

    loadData();

    return () => {
      cancelled = true;
      cancelAnimationFrame(frame);
      controller.abort();
    };
  }, [isOpen, role]);

  const groups = useMemo(() => {
    const q = normalizeSearch(query);
    const result = [];

    const passwordAction = {
      id: "action-password",
      label: "Đổi mật khẩu tài khoản",
      meta: "Mở hộp thoại bảo mật",
      icon: KeyRound,
      searchTerms: "doi mat khau bao mat password",
      run: () => {
        onClose();
        onOpenChangePassword();
      },
    };

    const rawActions = [
      ...(ROLE_QUICK_ACTIONS[role] || []).map((action) => ({
        ...action,
        run: () => {
          onClose();
          navigate(action.to);
        },
      })),
      passwordAction,
    ];

    const matchedActions = q
      ? rawActions.filter((item) =>
          normalizeSearch(`${item.label} ${item.meta} ${item.searchTerms}`).includes(q),
        )
      : rawActions;

    if (matchedActions.length > 0) {
      result.push({ key: "actions", title: "Hành động nhanh", items: matchedActions });
    }

    const matchedHandbooks = (
      q
        ? handbooks.filter((article) =>
            normalizeSearch(
              `${article.title || ""} ${TOPIC_LABELS[article.topic] || ""} ${article.topic || ""}`,
            ).includes(q),
          )
        : handbooks
    )
      .slice(0, q ? 4 : 3)
      .map((article) => ({
        id: `handbook-${article.id}`,
        label: article.title,
        meta: TOPIC_LABELS[article.topic] || "Cẩm nang sức khỏe",
        icon: BookOpen,
        run: () => {
          onClose();
          navigate("/health-knowledge");
        },
      }));

    if (matchedHandbooks.length > 0) {
      result.push({ key: "handbooks", title: "Cẩm nang sức khỏe", items: matchedHandbooks });
    }

    if (role === "SINH_VIEN") {
      const matchedAppointments = (
        q
          ? appointments.filter((appt) => {
              const haystack = [
                appt.doctorName,
                appt.psychologistName,
                appt.shiftDate,
                appt.appointmentDate,
                appt.code,
                appt.confirmationCode,
                appt.reasonSymptoms,
                STATUS_LABELS[appt.status] || appt.status,
              ]
                .filter(Boolean)
                .join(" ");
              return normalizeSearch(haystack).includes(q);
            })
          : appointments
      )
        .slice(0, q ? 4 : 2)
        .map((appt) => {
          const doctor = appt.doctorName || appt.psychologistName || "Chuyên gia tâm lý";
          const date = appt.shiftDate || appt.appointmentDate || "";
          const time = appt.startTime ? String(appt.startTime).slice(0, 5) : "";
          const status = STATUS_LABELS[appt.status] || appt.status || "";
          const code = appt.confirmationCode || appt.code || "";
          const meta = [date, time, status, code].filter(Boolean).join(" · ");
          return {
            id: `appt-${appt.id}`,
            label: `Lịch hẹn với ${doctor}`,
            meta: meta || "Xem chi tiết lịch hẹn",
            icon: CalendarCheck,
            run: () => {
              onClose();
              navigate("/lich-hen-cua-toi");
            },
          };
        });

      if (matchedAppointments.length > 0) {
        result.push({ key: "appointments", title: "Lịch hẹn của tôi", items: matchedAppointments });
      }
    }

    if (role === "BAN_QUAN_LY") {
      const matchedAccounts = (
        q
          ? accounts.filter((acc) =>
              normalizeSearch(`${acc.fullName || ""} ${acc.username || ""} ${acc.email || ""}`).includes(q),
            )
          : accounts
      )
        .slice(0, q ? 4 : 2)
        .map((acc) => ({
          id: `acc-${acc.id}`,
          label: acc.fullName || acc.username,
          meta: [acc.username, ACCOUNT_ROLE_LABELS[acc.role] || acc.role, acc.email]
            .filter(Boolean)
            .join(" · "),
          icon: Users,
          run: () => {
            onClose();
            navigate("/admin/accounts");
          },
        }));

      if (matchedAccounts.length > 0) {
        result.push({ key: "accounts", title: "Tài khoản & Sinh viên", items: matchedAccounts });
      }
    }

    const pages = getPageItems(role);
    const matchedPages = q
      ? pages.filter((item) => normalizeSearch(`${item.label} ${item.searchTerms}`).includes(q))
      : pages;

    if (matchedPages.length > 0) {
      result.push({
        key: "pages",
        title: "Điều hướng trang",
        items: matchedPages.map((item) => ({
          ...item,
          meta: pathname === item.to ? "Đang mở" : undefined,
          run: () => {
            onClose();
            navigate(item.to);
          },
        })),
      });
    }

    return result;
  }, [query, role, handbooks, appointments, accounts, pathname, navigate, onClose, onOpenChangePassword]);

  const flatItems = useMemo(() => groups.flatMap((group) => group.items), [groups]);
  const safeActiveIndex = flatItems.length > 0 ? Math.min(activeIndex, flatItems.length - 1) : 0;

  useEffect(() => {
    if (!isOpen) return;
    itemRefs.current[safeActiveIndex]?.scrollIntoView({ block: "nearest" });
  }, [isOpen, safeActiveIndex]);

  useEffect(() => {
    if (!isOpen) return undefined;
    const onKeyDown = (event) => {
      if (event.key === "Escape") {
        event.preventDefault();
        onClose();
      } else if (event.key === "ArrowDown") {
        event.preventDefault();
        setActiveIndex((current) =>
          flatItems.length === 0 ? 0 : (current + 1) % flatItems.length,
        );
      } else if (event.key === "ArrowUp") {
        event.preventDefault();
        setActiveIndex((current) =>
          flatItems.length === 0 ? 0 : (current - 1 + flatItems.length) % flatItems.length,
        );
      } else if (event.key === "Enter") {
        const chosen = flatItems[safeActiveIndex];
        if (chosen) {
          event.preventDefault();
          chosen.run();
        }
      }
    };
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [isOpen, flatItems, safeActiveIndex, onClose]);

  if (!isOpen) return null;

  let runningIndex = 0;

  return createPortal(
    <div
      className="unicare-command-backdrop"
      role="presentation"
      onPointerDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div
        className="unicare-command-modal"
        role="dialog"
        aria-modal="true"
        aria-label="Tìm nhanh hành động và nội dung"
      >
        <div className="unicare-command-input-wrap">
          <Search size={18} aria-hidden="true" />
          <input
            ref={inputRef}
            type="search"
            value={query}
            onChange={(event) => {
              setQuery(event.target.value);
              setActiveIndex(0);
            }}
            placeholder="Tìm hành động, bài cẩm nang, lịch hẹn, trang…"
            aria-label="Tìm hành động, bài cẩm nang, lịch hẹn, trang"
          />
          {loading && <span className="unicare-command-loading">Đang tải…</span>}
          <button
            type="button"
            className="unicare-command-close"
            aria-label="Đóng tìm nhanh"
            onClick={onClose}
          >
            <X size={16} aria-hidden="true" />
          </button>
        </div>

        <div className="unicare-command-list" role="listbox" aria-label="Kết quả tìm nhanh">
          {flatItems.length === 0 ? (
            <p className="unicare-command-empty">
              Không tìm thấy hành động, bài viết hay trang phù hợp với &ldquo;{query.trim()}&rdquo;.
            </p>
          ) : (
            groups.map((group) => (
              <div key={group.key} className="unicare-command-group">
                <div className="unicare-command-group-title">{group.title}</div>
                {group.items.map((item) => {
                  const idx = runningIndex++;
                  const isActive = idx === safeActiveIndex;
                  const ItemIcon = item.icon;
                  return (
                    <button
                      key={item.id}
                      ref={(el) => {
                        itemRefs.current[idx] = el;
                      }}
                      type="button"
                      role="option"
                      aria-selected={isActive}
                      className="unicare-command-item"
                      onMouseEnter={() => setActiveIndex(idx)}
                      onClick={item.run}
                    >
                      <span className="unicare-command-item-icon" aria-hidden="true">
                        {ItemIcon && <ItemIcon size={16} />}
                      </span>
                      <span className="unicare-command-item-copy">
                        <span className="unicare-command-item-label">{item.label}</span>
                        {item.meta && (
                          <span className="unicare-command-item-meta">{item.meta}</span>
                        )}
                      </span>
                    </button>
                  );
                })}
              </div>
            ))
          )}
        </div>

        <div className="unicare-command-footer" aria-hidden="true">
          <span><kbd>↑↓</kbd> Di chuyển</span>
          <span><kbd>Enter</kbd> Chọn</span>
          <span><kbd>Esc</kbd> Đóng</span>
        </div>
      </div>
    </div>,
    document.body,
  );
}
