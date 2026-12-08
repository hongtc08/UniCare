import test from "node:test";
import assert from "node:assert/strict";
import {
  DEFAULT_MAX_SLOTS,
  MORNING_30M_SLOTS,
  AFTERNOON_30M_SLOTS,
  ALL_30M_SLOTS,
  SERVICE_CONFIG,
  groupShiftsBySession,
} from "../src/components/shifts/shiftConfig.js";

test("shiftConfig defines 8 morning slots (07:30-11:30) and 8 afternoon slots (13:00-17:00)", () => {
  assert.equal(DEFAULT_MAX_SLOTS, 1);
  assert.equal(MORNING_30M_SLOTS.length, 8);
  assert.equal(MORNING_30M_SLOTS[0].startTime, "07:30");
  assert.equal(MORNING_30M_SLOTS[7].endTime, "11:30");

  assert.equal(AFTERNOON_30M_SLOTS.length, 8);
  assert.equal(AFTERNOON_30M_SLOTS[0].startTime, "13:00");
  assert.equal(AFTERNOON_30M_SLOTS[7].endTime, "17:00");

  assert.equal(ALL_30M_SLOTS.length, 16);
  assert.equal(SERVICE_CONFIG.KHAM_DA_KHOA, undefined);
  assert.ok(SERVICE_CONFIG.TU_VAN_TAM_LY);
});

test("groupShiftsBySession groups 30-min slots by (doctorId + date + session) and sorts by startTime", () => {
  const shifts = [
    {
      id: 2,
      doctorId: 10,
      doctorName: "ThS. Nguyễn A",
      date: "2026-12-15",
      startTime: "08:30",
      endTime: "09:00",
      room: "P.102",
      bookedCount: 1,
      maxCapacity: 1,
    },
    {
      id: 1,
      doctorId: 10,
      doctorName: "ThS. Nguyễn A",
      date: "2026-12-15",
      startTime: "07:30",
      endTime: "08:00",
      room: "P.102",
      bookedCount: 0,
      maxCapacity: 1,
    },
    {
      id: 3,
      doctorId: 10,
      doctorName: "ThS. Nguyễn A",
      date: "2026-12-15",
      startTime: "13:00",
      endTime: "13:30",
      room: "P.102",
      bookedCount: 0,
      maxCapacity: 1,
    },
  ];

  const groups = groupShiftsBySession(shifts);
  assert.equal(groups.length, 2);

  const morning = groups.find((g) => g.session === "MORNING");
  assert.ok(morning);
  assert.equal(morning.totalSlotsCount, 2);
  assert.equal(morning.bookedShiftCount, 1);
  assert.equal(morning.shifts[0].startTime, "07:30");
  assert.equal(morning.shifts[1].startTime, "08:30");

  const afternoon = groups.find((g) => g.session === "AFTERNOON");
  assert.ok(afternoon);
  assert.equal(afternoon.totalSlotsCount, 1);
  assert.equal(afternoon.bookedShiftCount, 0);
});
