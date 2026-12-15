import {
  MapPin,
  User,
  Users,
  Coffee,
  Plus,
} from "lucide-react";
import { groupShiftsBySession } from "./shiftConfig";

/**
 * Thẻ gom nhóm 1 Buổi tư vấn của 1 Chuyên gia tâm lý trên lịch tuần.
 * VD: "ThS. Nguyễn A · Ca Sáng · Đã đặt 3/8 khung"
 */
function SessionGroupCard({ group, onSessionClick }) {
  const isFull =
    group.totalMaxSlots > 0 && group.totalBookedSlots >= group.totalMaxSlots;
  const isAfternoon = group.session === "AFTERNOON";
  const percentage =
    group.totalMaxSlots > 0
      ? Math.min(
          Math.round((group.totalBookedSlots / group.totalMaxSlots) * 100),
          100
        )
      : 0;

  const cardTheme = isFull
    ? "bg-gradient-to-br from-orange-100/75 via-orange-50/80 to-amber-50/90 border border-orange-300/70 hover:border-orange-400"
    : isAfternoon
      ? "bg-gradient-to-br from-blue-100/75 via-blue-50/80 to-indigo-50/90 border border-blue-300/70 hover:border-blue-400"
      : "bg-gradient-to-br from-emerald-100/75 via-emerald-50/80 to-teal-50/90 border border-emerald-300/70 hover:border-emerald-400";

  const pillText = isFull
    ? "text-orange-800"
    : isAfternoon
      ? "text-blue-800"
      : "text-emerald-800";

  const statusDot = isFull
    ? "bg-orange-500 ring-2 ring-orange-100"
    : isAfternoon
      ? "bg-blue-600 ring-2 ring-blue-100"
      : "bg-emerald-600 ring-2 ring-emerald-100";

  const barGradient = isFull
    ? "bg-gradient-to-r from-amber-500 to-orange-600"
    : isAfternoon
      ? "bg-blue-600"
      : "bg-emerald-600";

  const countColor = isFull
    ? "text-orange-700"
    : isAfternoon
      ? "text-blue-600"
      : "text-emerald-600";

  return (
    <div
      onClick={() => onSessionClick && onSessionClick(group)}
      className={`relative min-h-[120px] p-3 rounded-xl ${cardTheme} flex flex-col justify-between transition-all duration-200 cursor-pointer shadow-xs hover:shadow-md hover:-translate-y-0.5 select-none overflow-hidden`}
    >
      <div className="min-w-0">
        {/* Time Pill + Status Dot */}
        <div className="mb-2">
          <span className={`inline-flex items-center gap-1.5 px-2 py-0.5 rounded-md bg-white/95 shadow-xs border border-slate-200/70 text-xs font-semibold whitespace-nowrap tabular-nums ${pillText}`}>
            <span className={`w-2 h-2 rounded-full shrink-0 ${statusDot}`} />
            <span>{isAfternoon ? "13:00 – 17:00" : "07:30 – 11:30"}</span>
          </span>
        </div>

        {/* Tên Chuyên gia tâm lý — 1 dòng gọn gàng */}
        <div className="flex items-center gap-1.5 mb-1 min-w-0">
          <User className="w-3.5 h-3.5 text-slate-400 shrink-0" />
          <h4
            title={group.doctorName}
            className="text-sm font-bold text-slate-900 leading-snug whitespace-nowrap truncate"
          >
            {group.doctorName}
          </h4>
        </div>

        {/* Phòng tư vấn — 1 dòng truncate + title hover */}
        {group.roomLabel && (
          <div className="flex items-center gap-1.5 text-xs text-slate-600 mb-2 min-w-0">
            <MapPin className="w-3.5 h-3.5 text-slate-400 shrink-0" />
            <span title={group.roomLabel} className="truncate">
              {group.roomLabel}
            </span>
          </div>
        )}
      </div>

      {/* Tổng hợp khung 30 phút trong buổi */}
      <div className="pt-2 border-t border-slate-200/60 mt-auto">
        <div className="flex items-center justify-between gap-1 text-xs mb-1.5 tabular-nums">
          <div className="flex items-center gap-1 font-medium text-slate-500 whitespace-nowrap">
            <Users className="w-3.5 h-3.5 text-slate-400 shrink-0" />
            <span>Đã đặt</span>
          </div>
          <div className="flex items-center gap-1.5 shrink-0">
            {isFull && (
              <span className="px-1.5 py-0.5 rounded-md bg-orange-100 text-orange-700 text-xs font-semibold whitespace-nowrap shrink-0">
                Đã đầy
              </span>
            )}
            <span className={`font-bold whitespace-nowrap ${countColor}`}>
              {group.bookedShiftCount}/{group.totalSlotsCount}
            </span>
          </div>
        </div>

        <div className="w-full bg-slate-200/70 rounded-full h-1.5 overflow-hidden">
          <div
            className={`h-full transition-all duration-300 rounded-full ${barGradient}`}
            style={{ width: `${percentage}%` }}
          />
        </div>
      </div>
    </div>
  );
}

/**
 * Component ShiftCalendar — Gom nhóm hiển thị theo (Chuyên gia + Ngày + Buổi Sáng/Chiều).
 */
export default function ShiftCalendar({
  weekDays = [],
  shifts = [],
  isLoading = false,
  onSessionClick,
  onAddShiftClick,
  isAdmin = false,
  canCreateShift,
}) {
  const canCreate = canCreateShift ?? isAdmin;
  const sessionGroups = groupShiftsBySession(shifts);

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
      {isLoading ? (
        <div className="p-6 grid grid-cols-7 gap-3 animate-pulse">
          {Array.from({ length: 14 }).map((_, idx) => (
            <div key={idx} className="h-32 rounded-xl bg-slate-100" />
          ))}
        </div>
      ) : (
      <div className="w-full overflow-x-auto rounded-2xl">
        <div className="min-w-[1120px] grid grid-cols-[112px_repeat(7,minmax(140px,1fr))]">
          {/* 1. HÀNG HEADER NGÀY */}
          <div className="sticky left-0 z-20 bg-slate-100/95 backdrop-blur-xs border-r border-b border-slate-200 p-3 text-center flex flex-col items-center justify-center shadow-[4px_0_8px_-2px_rgba(0,0,0,0.04)]">
            <span className="text-xs uppercase tracking-wider font-bold text-slate-500 whitespace-nowrap">
              Buổi trực
            </span>
          </div>

          {weekDays.map((day) => (
            <div
              key={day.date}
              className={`p-3 text-center border-r border-b border-slate-200 last:border-r-0 transition-colors ${
                day.isToday ? "bg-blue-100/75" : "bg-[#F1F5F9]"
              }`}
            >
              <div className={`text-xs font-semibold uppercase tracking-tight ${day.isToday ? "text-blue-600" : "text-slate-500"}`}>
                {day.dayName}
              </div>

              <div
                className={`inline-flex items-center justify-center w-8 h-8 rounded-full text-sm font-bold mt-1 tabular-nums ${
                  day.isToday
                    ? "bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] text-white shadow-md shadow-blue-500/25"
                    : "text-slate-800"
                }`}
              >
                {day.dayNumber}
              </div>

              <div className="text-xs text-slate-500 mt-0.5 font-medium tabular-nums">
                {day.formattedDate}
              </div>
            </div>
          ))}

          {/* 2. KHỐI 1: CA SÁNG (07:30 - 11:30) */}
          <div className="sticky left-0 z-10 bg-slate-50/95 border-r border-b border-slate-200 p-3.5 flex flex-col items-center justify-center text-center shadow-[4px_0_8px_-2px_rgba(0,0,0,0.06)]">
            <span className="text-sm font-semibold text-slate-800">07:30</span>
            <span className="text-xs text-slate-400 my-0.5">đến</span>
            <span className="text-sm font-semibold text-slate-800">11:30</span>
            <span className="mt-2 text-xs font-semibold text-emerald-700 bg-emerald-100 px-2.5 py-0.5 rounded-md whitespace-nowrap">
              Ca Sáng
            </span>
          </div>

          {weekDays.map((day) => {
            const morningGroups = sessionGroups.filter(
              (g) => g.date === day.date && g.session === "MORNING"
            );

            return (
              <div
                key={`morning-${day.date}`}
                className={`p-2.5 border-r border-b border-slate-200 last:border-r-0 flex flex-col gap-2 min-h-[190px] ${
                  day.isToday ? "bg-blue-50/35" : "bg-white"
                }`}
              >
                {morningGroups.map((group) => (
                  <SessionGroupCard
                    key={group.key}
                    group={group}
                    onSessionClick={onSessionClick}
                  />
                ))}

                {canCreate && (
                  <button
                    type="button"
                    onClick={() =>
                      onAddShiftClick && onAddShiftClick(day.date, "MORNING")
                    }
                    className="w-full min-h-[38px] py-1.5 px-2 text-[13px] font-medium text-slate-600 hover:text-blue-600 hover:bg-blue-50 border border-dashed border-slate-300 hover:border-blue-400 rounded-lg transition-all duration-200 flex items-center justify-center gap-1 group mt-auto"
                    title="Mở khung giờ tư vấn cho ca sáng"
                  >
                    <Plus className="w-3.5 h-3.5 transition-transform group-hover:scale-110 shrink-0" />
                    <span className="whitespace-nowrap">
                      {morningGroups.length === 0 ? "Mở ca sáng" : "Thêm ca"}
                    </span>
                  </button>
                )}

                {!canCreate && morningGroups.length === 0 && (
                  <div className="flex-1 flex items-center justify-center text-xs text-slate-300">
                    --
                  </div>
                )}
              </div>
            );
          })}

          {/* 3. KHỐI 2: KHOẢNG NGHỈ TRƯA (11:30 - 13:00) */}
          <div className="sticky left-0 z-10 bg-amber-50/80 border-r border-y border-amber-100/80 p-2.5 flex flex-col items-center justify-center text-center shadow-[4px_0_8px_-2px_rgba(0,0,0,0.04)]">
            <span className="text-xs font-semibold text-amber-700/90 whitespace-nowrap tabular-nums">
              11:30 - 13:00
            </span>
          </div>

          <div className="col-span-7 p-2.5 bg-amber-50/60 border-y border-amber-100/80 flex items-center justify-center gap-2 text-xs font-medium text-amber-700/90">
            <Coffee className="w-4 h-4 text-amber-600/80 shrink-0" />
            <span>Khoảng nghỉ trưa (Không tiếp nhận lịch tư vấn)</span>
          </div>

          {/* 4. KHỐI 3: CA CHIỀU (13:00 - 17:00) */}
          <div className="sticky left-0 z-10 bg-slate-50/95 border-r border-slate-200 p-3.5 flex flex-col items-center justify-center text-center shadow-[4px_0_8px_-2px_rgba(0,0,0,0.06)]">
            <span className="text-sm font-semibold text-slate-800">13:00</span>
            <span className="text-xs text-slate-400 my-0.5">đến</span>
            <span className="text-sm font-semibold text-slate-800">17:00</span>
            <span className="mt-2 text-xs font-semibold text-blue-700 bg-blue-100 px-2.5 py-0.5 rounded-md whitespace-nowrap">
              Ca Chiều
            </span>
          </div>

          {weekDays.map((day) => {
            const afternoonGroups = sessionGroups.filter(
              (g) => g.date === day.date && g.session === "AFTERNOON"
            );

            return (
              <div
                key={`afternoon-${day.date}`}
                className={`p-2.5 border-r border-slate-200 last:border-r-0 flex flex-col gap-2 min-h-[190px] ${
                  day.isToday ? "bg-blue-50/35" : "bg-white"
                }`}
              >
                {afternoonGroups.map((group) => (
                  <SessionGroupCard
                    key={group.key}
                    group={group}
                    onSessionClick={onSessionClick}
                  />
                ))}

                {canCreate && (
                  <button
                    type="button"
                    onClick={() =>
                      onAddShiftClick && onAddShiftClick(day.date, "AFTERNOON")
                    }
                    className="w-full min-h-[38px] py-1.5 px-2 text-[13px] font-medium text-slate-600 hover:text-blue-600 hover:bg-blue-50 border border-dashed border-slate-300 hover:border-blue-400 rounded-lg transition-all duration-200 flex items-center justify-center gap-1 group mt-auto"
                    title="Mở khung giờ tư vấn cho ca chiều"
                  >
                    <Plus className="w-3.5 h-3.5 transition-transform group-hover:scale-110 shrink-0" />
                    <span className="whitespace-nowrap">
                      {afternoonGroups.length === 0 ? "Mở ca chiều" : "Thêm ca"}
                    </span>
                  </button>
                )}

                {!canCreate && afternoonGroups.length === 0 && (
                  <div className="flex-1 flex items-center justify-center text-xs text-slate-300">
                    --
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
      )}
    </div>
  );
}
