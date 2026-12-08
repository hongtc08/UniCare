import {
  Clock,
  MapPin,
  User,
  Users,
  Coffee,
  Brain,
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
  const percentage =
    group.totalMaxSlots > 0
      ? Math.min(
          Math.round((group.totalBookedSlots / group.totalMaxSlots) * 100),
          100
        )
      : 0;

  return (
    <div
      onClick={() => onSessionClick && onSessionClick(group)}
      className="relative min-h-[120px] p-3 rounded-xl border bg-purple-50/70 border-purple-200/90 text-purple-950 hover:border-purple-300 flex flex-col justify-between transition-all duration-200 cursor-pointer shadow-xs hover:shadow-md hover:-translate-y-0.5 select-none overflow-hidden"
    >
      <div>
        <div className="flex flex-wrap items-center justify-between gap-1.5 mb-2">
          <div className="flex items-center gap-1 text-xs font-semibold text-slate-700 whitespace-nowrap">
            <Clock className="w-3.5 h-3.5 text-slate-400 shrink-0" />
            <span>
              {group.session === "AFTERNOON" ? "13:00 – 17:00" : "07:30 – 11:30"}
            </span>
          </div>

          <span className="inline-flex items-center gap-1 px-2 py-0.5 text-[11px] font-semibold rounded-md bg-purple-100/90 text-purple-700 border border-purple-200 whitespace-nowrap">
            <Brain className="w-3 h-3 shrink-0" />
            <span>Tâm lý</span>
          </span>
        </div>

        {/* Tên Chuyên gia tâm lý */}
        <div className="flex items-start gap-1.5 mb-1.5">
          <User className="w-4 h-4 text-slate-500 shrink-0 mt-0.5" />
          <h4 className="text-sm font-semibold text-slate-800 leading-snug whitespace-normal break-words">
            {group.doctorName}
          </h4>
        </div>

        {/* Phòng tư vấn */}
        {group.roomLabel && (
          <div className="flex items-start gap-1.5 text-xs text-slate-500 mb-2 whitespace-normal break-words">
            <MapPin className="w-3.5 h-3.5 text-slate-400 shrink-0 mt-0.5" />
            <span className="leading-snug">{group.roomLabel}</span>
          </div>
        )}
      </div>

      {/* Tổng hợp khung 30 phút trong buổi */}
      <div className="pt-2 border-t border-slate-200/60 mt-auto">
        <div className="flex items-center justify-between text-xs font-medium text-slate-600 mb-1.5">
          <div className="flex items-center gap-1.5 whitespace-nowrap">
            <Users className="w-3.5 h-3.5 text-slate-400 shrink-0" />
            <span>Đã đặt:</span>
            <span
              className={`font-bold px-1.5 py-0.2 rounded ${
                isFull
                  ? "bg-red-100 text-red-700"
                  : "bg-emerald-100 text-emerald-800"
              }`}
            >
              {group.bookedShiftCount}/{group.totalSlotsCount} khung
            </span>
          </div>
        </div>

        <div className="w-full bg-slate-200/80 rounded-full h-1.5 overflow-hidden">
          <div
            className={`h-full transition-all duration-300 rounded-full ${
              isFull ? "bg-red-500" : "bg-emerald-500"
            }`}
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
  onSessionClick,
  onAddShiftClick,
  isAdmin = false,
  canCreateShift,
}) {
  const canCreate = canCreateShift ?? isAdmin;
  const sessionGroups = groupShiftsBySession(shifts);

  return (
    <div className="bg-white rounded-xl border border-slate-200 shadow-xs overflow-hidden">
      <div className="w-full overflow-x-auto">
        <div className="min-w-[1280px] grid grid-cols-[110px_repeat(7,minmax(165px,1fr))]">
          {/* 1. HÀNG HEADER NGÀY */}
          <div className="sticky left-0 z-20 bg-slate-100 border-r border-b border-slate-200 p-3 text-center flex flex-col items-center justify-center shadow-[4px_0_8px_-2px_rgba(0,0,0,0.06)]">
            <span className="text-xs uppercase tracking-wider font-bold text-slate-500 whitespace-nowrap">
              Khung giờ
            </span>
          </div>

          {weekDays.map((day) => (
            <div
              key={day.date}
              className={`p-3 text-center border-r border-b border-slate-200 last:border-r-0 transition-colors bg-slate-50 ${
                day.isToday ? "bg-blue-50/80" : ""
              }`}
            >
              <div className="text-sm font-medium text-slate-600 uppercase tracking-tight">
                {day.dayName}
              </div>

              <div
                className={`inline-flex items-center justify-center w-8 h-8 rounded-full text-lg font-bold mt-1 ${
                  day.isToday
                    ? "bg-blue-600 text-white shadow-xs"
                    : "text-slate-800"
                }`}
              >
                {day.dayNumber}
              </div>

              <div className="text-xs text-slate-400 mt-0.5 font-medium">
                {day.formattedDate}
              </div>
            </div>
          ))}

          {/* 2. KHỐI 1: CA SÁNG (07:30 - 11:30) */}
          <div className="sticky left-0 z-10 bg-slate-50/95 border-r border-b border-slate-200 p-3.5 flex flex-col items-center justify-center text-center shadow-[4px_0_8px_-2px_rgba(0,0,0,0.06)]">
            <span className="text-sm font-semibold text-slate-800">07:30</span>
            <span className="text-xs text-slate-400 my-0.5">đến</span>
            <span className="text-sm font-semibold text-slate-800">11:30</span>
            <span className="mt-2 text-xs font-semibold text-blue-700 bg-blue-100/90 px-2 py-0.5 rounded-md whitespace-nowrap">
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
                  day.isToday ? "bg-blue-50/20" : "bg-white"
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
                    className="w-full py-2 px-2 text-xs font-medium text-slate-400 hover:text-blue-600 hover:bg-blue-50/80 border border-dashed border-slate-200 hover:border-blue-300 rounded-lg transition-all flex items-center justify-center gap-1 group mt-auto"
                    title="Mở khung giờ tư vấn cho ca sáng"
                  >
                    <Plus className="w-3.5 h-3.5 transition-transform group-hover:scale-110 shrink-0" />
                    <span className="whitespace-nowrap">
                      {morningGroups.length === 0 ? "Mở ca sáng" : "+ Thêm ca"}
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
          <div className="sticky left-0 z-10 bg-slate-100 border-r border-b border-dashed border-slate-200 p-2.5 flex flex-col items-center justify-center text-center shadow-[4px_0_8px_-2px_rgba(0,0,0,0.06)]">
            <span className="text-xs font-semibold text-slate-600 whitespace-nowrap">
              11:30 - 13:00
            </span>
          </div>

          <div className="col-span-7 p-2.5 bg-slate-100/70 border-b border-dashed border-slate-200 flex items-center justify-center gap-2 text-xs font-medium text-slate-500 italic">
            <Coffee className="w-4 h-4 text-slate-400 shrink-0" />
            <span>Khoảng nghỉ trưa (Không tiếp nhận lịch tư vấn)</span>
          </div>

          {/* 4. KHỐI 3: CA CHIỀU (13:00 - 17:00) */}
          <div className="sticky left-0 z-10 bg-slate-50/95 border-r border-slate-200 p-3.5 flex flex-col items-center justify-center text-center shadow-[4px_0_8px_-2px_rgba(0,0,0,0.06)]">
            <span className="text-sm font-semibold text-slate-800">13:00</span>
            <span className="text-xs text-slate-400 my-0.5">đến</span>
            <span className="text-sm font-semibold text-slate-800">17:00</span>
            <span className="mt-2 text-xs font-semibold text-amber-700 bg-amber-100/90 px-2 py-0.5 rounded-md whitespace-nowrap">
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
                  day.isToday ? "bg-blue-50/20" : "bg-white"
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
                    className="w-full py-2 px-2 text-xs font-medium text-slate-400 hover:text-amber-600 hover:bg-amber-50/80 border border-dashed border-slate-200 hover:border-amber-300 rounded-lg transition-all flex items-center justify-center gap-1 group mt-auto"
                    title="Mở khung giờ tư vấn cho ca chiều"
                  >
                    <Plus className="w-3.5 h-3.5 transition-transform group-hover:scale-110 shrink-0" />
                    <span className="whitespace-nowrap">
                      {afternoonGroups.length === 0 ? "Mở ca chiều" : "+ Thêm ca"}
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
    </div>
  );
}
