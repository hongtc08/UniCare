/**
 * Cấu hình hệ thống lịch trực & ca tư vấn tâm lý theo khung 30 phút (v2.2).
 */

export const DEFAULT_MAX_SLOTS = 1;

export const CLINIC_ROOMS = [
  "P.102 - Phòng tư vấn tâm lý",
  "P.103 - Phòng tư vấn tâm lý 2",
  "P.104 - Phòng tham vấn nhóm",
];

// 8 khung giờ chuẩn 30 phút cho Ca Sáng (07:30 - 11:30)
export const MORNING_30M_SLOTS = [
  { key: "07:30-08:00", startTime: "07:30", endTime: "08:00", label: "07:30 – 08:00" },
  { key: "08:00-08:30", startTime: "08:00", endTime: "08:30", label: "08:00 – 08:30" },
  { key: "08:30-09:00", startTime: "08:30", endTime: "09:00", label: "08:30 – 09:00" },
  { key: "09:00-09:30", startTime: "09:00", endTime: "09:30", label: "09:00 – 09:30" },
  { key: "09:30-10:00", startTime: "09:30", endTime: "10:00", label: "09:30 – 10:00" },
  { key: "10:00-10:30", startTime: "10:00", endTime: "10:30", label: "10:00 – 10:30" },
  { key: "10:30-11:00", startTime: "10:30", endTime: "11:00", label: "10:30 – 11:00" },
  { key: "11:00-11:30", startTime: "11:00", endTime: "11:30", label: "11:00 – 11:30" },
];

// 8 khung giờ chuẩn 30 phút cho Ca Chiều (13:00 - 17:00)
export const AFTERNOON_30M_SLOTS = [
  { key: "13:00-13:30", startTime: "13:00", endTime: "13:30", label: "13:00 – 13:30" },
  { key: "13:30-14:00", startTime: "13:30", endTime: "14:00", label: "13:30 – 14:00" },
  { key: "14:00-14:30", startTime: "14:00", endTime: "14:30", label: "14:00 – 14:30" },
  { key: "14:30-15:00", startTime: "14:30", endTime: "15:00", label: "14:30 – 15:00" },
  { key: "15:00-15:30", startTime: "15:00", endTime: "15:30", label: "15:00 – 15:30" },
  { key: "15:30-16:00", startTime: "15:30", endTime: "16:00", label: "15:30 – 16:00" },
  { key: "16:00-16:30", startTime: "16:00", endTime: "16:30", label: "16:00 – 16:30" },
  { key: "16:30-17:00", startTime: "16:30", endTime: "17:00", label: "16:30 – 17:00" },
];

export const ALL_30M_SLOTS = [...MORNING_30M_SLOTS, ...AFTERNOON_30M_SLOTS];

export const SHIFT_SLOTS = {
  MORNING: {
    key: "MORNING",
    label: "Ca Sáng (07:30 - 11:30)",
    startTime: "07:30",
    endTime: "11:30",
    slots: MORNING_30M_SLOTS,
  },
  AFTERNOON: {
    key: "AFTERNOON",
    label: "Ca Chiều (13:00 - 17:00)",
    startTime: "13:00",
    endTime: "17:00",
    slots: AFTERNOON_30M_SLOTS,
  },
};

export const SERVICE_CONFIG = {
  TU_VAN_TAM_LY: {
    label: "Tư vấn Tâm lý",
    badge: "Tâm lý",
    color: "bg-purple-50 text-purple-700 border-purple-200/80 hover:border-purple-300",
    defaultRoom: "P.102 - Phòng tư vấn tâm lý",
  },
};

export const SERVICE_TYPES = SERVICE_CONFIG;

/**
 * Gom nhóm danh sách khung giờ 30 phút theo (doctorId + date + session)
 * để ShiftCalendar hiển thị gọn 1 thẻ/buổi/chuyên gia.
 */
export function groupShiftsBySession(shifts = []) {
  const groupsMap = new Map();

  shifts.forEach((shift) => {
    if (!shift) return;
    const date = shift.date || shift.shiftDate || "";
    const startHHMM = String(shift.startTime || "07:30").slice(0, 5);
    const startHour = parseInt(startHHMM.split(":")[0], 10);
    const session =
      shift.shiftSlot === "MORNING" || shift.shiftSlot === "AFTERNOON"
        ? shift.shiftSlot
        : !Number.isNaN(startHour) && startHour < 12
        ? "MORNING"
        : "AFTERNOON";
    const doctorId = shift.doctorId ?? shift.staffId ?? "UNKNOWN";
    const key = `${doctorId}|${date}|${session}`;

    if (!groupsMap.has(key)) {
      groupsMap.set(key, {
        key,
        doctorId,
        doctorName: shift.doctorName || "Chuyên gia tâm lý",
        staffCode: shift.staffCode || "",
        date,
        session,
        shifts: [],
        rooms: new Set(),
        totalBookedSlots: 0,
        totalMaxSlots: 0,
        bookedShiftCount: 0,
      });
    }

    const group = groupsMap.get(key);
    const booked = Number(shift.bookedCount ?? shift.bookedSlots ?? 0);
    const max = Number(shift.maxCapacity ?? shift.maxSlots ?? DEFAULT_MAX_SLOTS);
    group.shifts.push(shift);
    if (shift.room) group.rooms.add(shift.room);
    group.totalBookedSlots += booked;
    group.totalMaxSlots += max;
    if (booked > 0) group.bookedShiftCount += 1;
  });

  return Array.from(groupsMap.values()).map((g) => {
    const sortedShifts = [...g.shifts].sort((a, b) =>
      String(a.startTime || "").localeCompare(String(b.startTime || ""))
    );
    const roomList = Array.from(g.rooms);
    return {
      ...g,
      shifts: sortedShifts,
      roomLabel:
        roomList.length === 1
          ? roomList[0]
          : roomList.length > 1
          ? `${roomList[0]} (+${roomList.length - 1})`
          : "",
      totalSlotsCount: sortedShifts.length,
    };
  });
}
