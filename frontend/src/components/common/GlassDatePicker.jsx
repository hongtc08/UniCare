import {
  useCallback,
  useEffect,
  useId,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { createPortal } from "react-dom";
import { CalendarDays, ChevronDown, ChevronLeft, ChevronRight, X } from "lucide-react";
import { todayInVietnam } from "../../utils/appointments";

const WEEKDAY_LABELS = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"];
const MONTH_LABELS = [
  "Tháng 1",
  "Tháng 2",
  "Tháng 3",
  "Tháng 4",
  "Tháng 5",
  "Tháng 6",
  "Tháng 7",
  "Tháng 8",
  "Tháng 9",
  "Tháng 10",
  "Tháng 11",
  "Tháng 12",
];

const MIN_YEAR = 1940;
const YEAR_PAGE_SIZE = 12;

function parseIsoDate(iso) {
  if (typeof iso !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(iso)) {
    return null;
  }
  const [year, month, day] = iso.split("-").map(Number);
  if (month < 1 || month > 12 || day < 1 || day > 31) {
    return null;
  }
  const check = new Date(year, month - 1, day);
  if (
    check.getFullYear() !== year ||
    check.getMonth() !== month - 1 ||
    check.getDate() !== day
  ) {
    return null;
  }
  return { year, month, day };
}

function toIsoDate(year, month, day) {
  const m = String(month).padStart(2, "0");
  const d = String(day).padStart(2, "0");
  return `${year}-${m}-${d}`;
}

function formatVietnameseDate(iso) {
  const parsed = parseIsoDate(iso);
  if (!parsed) return "";
  return `${String(parsed.day).padStart(2, "0")}/${String(parsed.month).padStart(2, "0")}/${parsed.year}`;
}

function buildCalendarDays(viewYear, viewMonth) {
  const firstWeekday = new Date(viewYear, viewMonth - 1, 1).getDay();
  const mondayOffset = (firstWeekday + 6) % 7;
  const cells = [];

  for (let i = 0; i < 42; i += 1) {
    const dayDate = new Date(viewYear, viewMonth - 1, 1 - mondayOffset + i);
    const y = dayDate.getFullYear();
    const m = dayDate.getMonth() + 1;
    const d = dayDate.getDate();
    cells.push({
      iso: toIsoDate(y, m, d),
      day: d,
      inCurrentMonth: y === viewYear && m === viewMonth,
    });
  }
  return cells;
}

function isDateDisabled(iso, minIso, maxIso) {
  if (minIso && iso < minIso) return true;
  if (maxIso && iso > maxIso) return true;
  return false;
}

function positionDatePopover(triggerEl, popoverEl) {
  if (!triggerEl || !popoverEl) return;
  const rect = triggerEl.getBoundingClientRect();
  const vw = window.innerWidth;
  const vh = window.innerHeight;
  const gap = 6;
  const margin = 8;

  const width = Math.min(296, vw - margin * 2);
  popoverEl.style.width = `${width}px`;

  const popoverHeight = popoverEl.offsetHeight || 340;
  const spaceBelow = vh - rect.bottom - gap - margin;
  const spaceAbove = rect.top - gap - margin;
  const openUpward = spaceBelow < popoverHeight && spaceAbove > spaceBelow;

  const clampedLeft = Math.max(margin, Math.min(rect.left, vw - width - margin));
  popoverEl.style.left = `${clampedLeft}px`;
  if (openUpward) {
    popoverEl.style.top = "auto";
    popoverEl.style.bottom = `${vh - rect.top + gap}px`;
  } else {
    popoverEl.style.bottom = "auto";
    popoverEl.style.top = `${rect.bottom + gap}px`;
  }
}

function yearPageFor(year) {
  return Math.floor((year - MIN_YEAR) / YEAR_PAGE_SIZE) * YEAR_PAGE_SIZE + MIN_YEAR;
}

export default function GlassDatePicker({
  id,
  name,
  value = "",
  min = "",
  max = "",
  onChange,
  disabled = false,
  required = false,
  placeholder = "Chọn ngày",
  className = "",
  "aria-label": ariaLabel,
  "aria-invalid": ariaInvalid,
  "aria-describedby": ariaDescribedBy,
}) {
  const generatedId = useId();
  const dialogId = `${generatedId}-calendar`;
  const rootRef = useRef(null);
  const triggerRef = useRef(null);
  const popoverRef = useRef(null);

  const todayIso = useMemo(() => todayInVietnam(), []);
  const maxYear = useMemo(() => {
    const todayParsed = parseIsoDate(todayIso);
    return (todayParsed?.year ?? new Date().getFullYear()) + 15;
  }, [todayIso]);

  const parsedValue = useMemo(() => parseIsoDate(value), [value]);
  const initialRefDate = useMemo(
    () => parsedValue || parseIsoDate(min) || parseIsoDate(todayIso) || { year: 2026, month: 1, day: 1 },
    [parsedValue, min, todayIso],
  );

  const [open, setOpen] = useState(false);
  const [viewMode, setViewMode] = useState("days");
  const [viewYear, setViewYear] = useState(initialRefDate.year);
  const [viewMonth, setViewMonth] = useState(initialRefDate.month);
  const [yearPageStart, setYearPageStart] = useState(() => yearPageFor(initialRefDate.year));

  const formattedValue = formatVietnameseDate(value);
  const canClear = !required && Boolean(value) && !disabled;
  const todayDisabled = isDateDisabled(todayIso, min, max);

  const emitChange = useCallback(
    (nextIso) => {
      onChange?.({ target: { value: nextIso, name } });
    },
    [name, onChange],
  );

  const closePopover = useCallback((restoreFocus = false) => {
    setOpen(false);
    setViewMode("days");
    if (restoreFocus) {
      triggerRef.current?.focus();
    }
  }, []);

  const openPopover = useCallback(() => {
    if (disabled) return;
    const base =
      parseIsoDate(value) ||
      parseIsoDate(todayIso) ||
      parseIsoDate(min) ||
      { year: 2026, month: 1, day: 1 };
    setViewYear(base.year);
    setViewMonth(base.month);
    setYearPageStart(yearPageFor(base.year));
    setViewMode("days");
    setOpen(true);
  }, [disabled, min, todayIso, value]);

  useLayoutEffect(() => {
    if (!open || disabled) return undefined;
    const popoverEl = popoverRef.current;
    const triggerEl = triggerRef.current;
    if (!popoverEl || !triggerEl) return undefined;

    if (typeof popoverEl.showPopover === "function") {
      try {
        if (!popoverEl.matches(":popover-open")) {
          popoverEl.showPopover();
        }
      } catch {
        // Fallback to fixed z-index positioning if top-layer popover API is unavailable.
      }
    }

    const update = () => positionDatePopover(triggerEl, popoverEl);
    update();
    window.addEventListener("resize", update);
    window.addEventListener("scroll", update, true);

    return () => {
      window.removeEventListener("resize", update);
      window.removeEventListener("scroll", update, true);
      if (typeof popoverEl.hidePopover === "function") {
        try {
          if (popoverEl.matches(":popover-open")) {
            popoverEl.hidePopover();
          }
        } catch {
          // Ignore teardown errors when node is detaching.
        }
      }
    };
  }, [open, disabled, viewMode, viewYear, viewMonth]);

  useEffect(() => {
    if (!open) return undefined;
    const handlePointerDown = (event) => {
      if (
        rootRef.current?.contains(event.target) ||
        popoverRef.current?.contains(event.target)
      ) {
        return;
      }
      closePopover(false);
    };
    const handleKeyDown = (event) => {
      if (event.key === "Escape") {
        event.preventDefault();
        event.stopPropagation();
        closePopover(true);
      }
    };
    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [open, closePopover]);

  const calendarDays = useMemo(
    () => buildCalendarDays(viewYear, viewMonth),
    [viewYear, viewMonth],
  );

  const yearsOnPage = useMemo(() => {
    const list = [];
    for (let y = yearPageStart; y < yearPageStart + YEAR_PAGE_SIZE; y += 1) {
      if (y >= MIN_YEAR && y <= maxYear) {
        list.push(y);
      }
    }
    return list;
  }, [yearPageStart, maxYear]);

  const handlePrev = () => {
    if (viewMode === "years") {
      setYearPageStart((prev) => Math.max(MIN_YEAR, prev - YEAR_PAGE_SIZE));
      return;
    }
    if (viewMode === "months") {
      setViewYear((prev) => Math.max(MIN_YEAR, prev - 1));
      return;
    }
    if (viewMonth === 1) {
      if (viewYear > MIN_YEAR) {
        setViewYear((y) => y - 1);
        setViewMonth(12);
      }
    } else {
      setViewMonth((m) => m - 1);
    }
  };

  const handleNext = () => {
    if (viewMode === "years") {
      setYearPageStart((prev) =>
        prev + YEAR_PAGE_SIZE <= maxYear ? prev + YEAR_PAGE_SIZE : prev,
      );
      return;
    }
    if (viewMode === "months") {
      setViewYear((prev) => Math.min(maxYear, prev + 1));
      return;
    }
    if (viewMonth === 12) {
      if (viewYear < maxYear) {
        setViewYear((y) => y + 1);
        setViewMonth(1);
      }
    } else {
      setViewMonth((m) => m + 1);
    }
  };

  const handleSelectDay = (iso) => {
    if (isDateDisabled(iso, min, max)) return;
    emitChange(iso);
    closePopover(true);
  };

  const handleSelectToday = () => {
    if (todayDisabled) return;
    emitChange(todayIso);
    closePopover(true);
  };

  const handleClear = (event) => {
    event.preventDefault();
    event.stopPropagation();
    emitChange("");
    if (open) {
      closePopover(true);
    }
  };

  return (
    <div ref={rootRef} className="glass-date-root">
      <button
        ref={triggerRef}
        type="button"
        id={id}
        disabled={disabled}
        aria-haspopup="dialog"
        aria-expanded={open}
        aria-controls={open ? dialogId : undefined}
        aria-label={ariaLabel}
        aria-invalid={ariaInvalid}
        aria-describedby={ariaDescribedBy}
        className={`glass-date-trigger${open ? " is-open" : ""}${canClear ? " has-clear" : ""}${className ? ` ${className}` : ""}`}
        onClick={() => {
          if (open) closePopover(false);
          else openPopover();
        }}
      >
        <CalendarDays size={15} className="glass-control-leading-icon" aria-hidden="true" />
        <span className={`glass-date-value${formattedValue ? "" : " is-placeholder"}`}>
          {formattedValue || placeholder}
        </span>
        {!canClear && (
          <ChevronDown
            size={14}
            className={`glass-select-chevron${open ? " is-open" : ""}`}
            aria-hidden="true"
          />
        )}
      </button>

      {canClear && (
        <button
          type="button"
          className="glass-date-clear"
          aria-label="Xóa ngày đã chọn"
          onClick={handleClear}
        >
          <X size={13} aria-hidden="true" />
        </button>
      )}

      {required && (
        <input
          className="sr-only"
          tabIndex={-1}
          aria-hidden="true"
          required
          value={value ?? ""}
          onChange={() => {}}
        />
      )}

      {open &&
        !disabled &&
        createPortal(
          <div
            ref={popoverRef}
            id={dialogId}
            role="dialog"
            aria-label={ariaLabel || "Chọn ngày"}
            popover="manual"
            className="glass-date-popover"
          >
            <div className="glass-date-header">
              <button
                type="button"
                className="glass-date-nav-btn"
                aria-label={viewMode === "years" ? "Trang năm trước" : "Tháng trước"}
                onClick={handlePrev}
              >
                <ChevronLeft size={16} aria-hidden="true" />
              </button>

              <div className="glass-date-header-pills">
                <button
                  type="button"
                  className={`glass-date-pill${viewMode === "months" ? " is-active" : ""}`}
                  aria-pressed={viewMode === "months"}
                  onClick={() =>
                    setViewMode((prev) => (prev === "months" ? "days" : "months"))
                  }
                >
                  {MONTH_LABELS[viewMonth - 1]}
                </button>
                <button
                  type="button"
                  className={`glass-date-pill${viewMode === "years" ? " is-active" : ""}`}
                  aria-pressed={viewMode === "years"}
                  onClick={() => {
                    if (viewMode === "years") {
                      setViewMode("days");
                    } else {
                      setYearPageStart(yearPageFor(viewYear));
                      setViewMode("years");
                    }
                  }}
                >
                  {viewYear}
                </button>
              </div>

              <button
                type="button"
                className="glass-date-nav-btn"
                aria-label={viewMode === "years" ? "Trang năm sau" : "Tháng sau"}
                onClick={handleNext}
              >
                <ChevronRight size={16} aria-hidden="true" />
              </button>
            </div>

            {viewMode === "days" && (
              <>
                <div className="glass-date-weekdays" aria-hidden="true">
                  {WEEKDAY_LABELS.map((label) => (
                    <span key={label}>{label}</span>
                  ))}
                </div>
                <div className="glass-date-grid">
                  {calendarDays.map((cell) => {
                    const isSelected = value === cell.iso;
                    const isToday = todayIso === cell.iso;
                    const cellDisabled = isDateDisabled(cell.iso, min, max);
                    return (
                      <button
                        key={cell.iso}
                        type="button"
                        disabled={cellDisabled}
                        aria-pressed={isSelected}
                        aria-label={formatVietnameseDate(cell.iso)}
                        className={`glass-date-cell${cell.inCurrentMonth ? "" : " is-outside"}${isToday ? " is-today" : ""}${isSelected ? " is-selected" : ""}`}
                        onClick={() => handleSelectDay(cell.iso)}
                      >
                        {cell.day}
                      </button>
                    );
                  })}
                </div>
              </>
            )}

            {viewMode === "months" && (
              <div className="glass-date-picker-grid">
                {MONTH_LABELS.map((label, idx) => {
                  const monthNum = idx + 1;
                  const isActive = monthNum === viewMonth;
                  return (
                    <button
                      key={label}
                      type="button"
                      className={`glass-date-picker-item${isActive ? " is-selected" : ""}`}
                      onClick={() => {
                        setViewMonth(monthNum);
                        setViewMode("days");
                      }}
                    >
                      {label}
                    </button>
                  );
                })}
              </div>
            )}

            {viewMode === "years" && (
              <div className="glass-date-picker-grid">
                {yearsOnPage.map((year) => {
                  const isActive = year === viewYear;
                  return (
                    <button
                      key={year}
                      type="button"
                      className={`glass-date-picker-item${isActive ? " is-selected" : ""}`}
                      onClick={() => {
                        setViewYear(year);
                        setViewMode("days");
                      }}
                    >
                      {year}
                    </button>
                  );
                })}
              </div>
            )}

            <div className="glass-date-footer">
              <button
                type="button"
                className="glass-date-footer-btn is-primary"
                disabled={todayDisabled}
                onClick={handleSelectToday}
              >
                Hôm nay
              </button>
              <div className="glass-date-footer-right">
                {canClear && (
                  <button
                    type="button"
                    className="glass-date-footer-btn"
                    onClick={handleClear}
                  >
                    Xóa
                  </button>
                )}
                <button
                  type="button"
                  className="glass-date-footer-btn"
                  onClick={() => closePopover(true)}
                >
                  Đóng
                </button>
              </div>
            </div>
          </div>,
          document.body,
        )}
    </div>
  );
}
