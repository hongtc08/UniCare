import { useState, useMemo, useEffect, useCallback, useRef } from "react";
import { Plus, RefreshCw, Loader2 } from "lucide-react";
import ShiftFilters from "./ShiftFilters";
import ShiftCalendar from "./ShiftCalendar";
import ShiftDetailModal from "./ShiftDetailModal";
import Toast from "../common/Toast";
import shiftService from "../../services/shiftService";
import { DEFAULT_MAX_SLOTS, groupShiftsBySession } from "./shiftConfig";

function getMonday(date) {
  const d = new Date(date);
  const day = d.getDay();
  const diff = d.getDate() - day + (day === 0 ? -6 : 1);
  return new Date(d.setDate(diff));
}

function formatDateToISO(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

/**
 * Hàm map Shift từ API response của Backend về cấu trúc UI Component
 */
function mapBackendShiftToUI(shift) {
  const startTime = shift.startTime ? shift.startTime.substring(0, 5) : "07:30";
  const endTime = shift.endTime ? shift.endTime.substring(0, 5) : "08:00";
  const startHour = parseInt(startTime.split(":")[0], 10);
  const shiftSlot = startHour < 12 ? "MORNING" : "AFTERNOON";

  return {
    id: shift.id,
    date: shift.shiftDate || shift.date,
    startTime,
    endTime,
    shiftSlot,
    staffId: shift.staffId ?? shift.doctorId,
    doctorId: shift.doctorId ?? shift.staffId,
    doctorName: shift.doctorName || "Chuyên gia tâm lý",
    staffCode: shift.staffCode || "",
    shiftType: shift.shiftType ?? shift.serviceType ?? "TU_VAN_TAM_LY",
    serviceType: shift.serviceType ?? shift.shiftType ?? "TU_VAN_TAM_LY",
    room: shift.room || "",
    bookedSlots: shift.bookedSlots ?? shift.bookedQuantity ?? shift.bookedCount ?? 0,
    bookedCount: shift.bookedSlots ?? shift.bookedQuantity ?? shift.bookedCount ?? 0,
    maxSlots: shift.maxSlots ?? shift.maxQuantity ?? shift.maxCapacity ?? DEFAULT_MAX_SLOTS,
    maxCapacity:
      shift.maxSlots ?? shift.maxQuantity ?? shift.maxCapacity ?? DEFAULT_MAX_SLOTS,
    status: shift.status || "OPEN",
  };
}

/**
 * ShiftManagementView - Quản lý Lịch trực & Mở Ca tư vấn 30 phút tuần (UC-11)
 */
export default function ShiftManagementView({
  userRole = "ADMIN",
  currentUserId,
  currentUserName = "Chuyên gia tâm lý",
  onShiftSelect,
}) {
  const isAdmin = userRole === "ADMIN" || userRole === "BAN_QUAN_LY";
  const isDoctor = !isAdmin;

  // State bộ lọc
  const [selectedDate, setSelectedDate] = useState(() => formatDateToISO(new Date()));
  const [selectedDoctor, setSelectedDoctor] = useState("ALL");
  const [selectedService, setSelectedService] = useState("ALL");
  const [selectedRoom, setSelectedRoom] = useState("ALL");

  // Danh sách Chuyên gia tâm lý từ BE
  const [doctorList, setDoctorList] = useState([]);

  // Danh sách ca tư vấn & Trạng thái tải
  const [shifts, setShifts] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [toast, setToast] = useState(null);

  // State Modal
  const [modalState, setModalState] = useState({
    isOpen: false,
    mode: "CREATE", // 'CREATE' | 'SESSION_DETAIL'
    selectedSessionKey: null,
    selectedDayForCreate: "",
    selectedSlotForCreate: "MORNING",
  });

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => {
      setToast((prev) => (prev?.message === message ? null : prev));
    }, 4000);
  }, []);

  // Tải danh sách Chuyên gia tâm lý từ GET /api/shifts/doctors
  useEffect(() => {
    let ignore = false;
    const loadDoctors = async () => {
      try {
        const res = await shiftService.getDoctors();
        const raw = res?.data || res || [];
        if (Array.isArray(raw) && raw.length > 0 && !ignore) {
          const mapped = raw.map((d) => ({
            id: d.id,
            name: d.name || d.fullName || d.username,
            fullName: d.fullName || d.name || d.username,
            specialty: d.specialty || "",
            title: d.title || "",
          }));
          setDoctorList(mapped);
        }
      } catch (err) {
        console.warn("Không thể tải danh sách chuyên gia tâm lý từ BE:", err);
      }
    };
    loadDoctors();
    return () => {
      ignore = true;
    };
  }, []);

  const currentDoctor = useMemo(() => {
    return (
      doctorList.find((d) => String(d.id) === String(currentUserId)) || {
        id: currentUserId,
        name: currentUserName || "Chuyên gia tâm lý",
      }
    );
  }, [doctorList, currentUserId, currentUserName]);

  const weekDays = useMemo(() => {
    const monday = getMonday(new Date(selectedDate));
    const dayNames = ["Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "CN"];
    const todayStr = formatDateToISO(new Date());

    return Array.from({ length: 7 }).map((_, index) => {
      const current = new Date(monday);
      current.setDate(monday.getDate() + index);
      const dateStr = formatDateToISO(current);

      return {
        date: dateStr,
        dayName: dayNames[index],
        dayNumber: current.getDate(),
        formattedDate: `${current.getDate()}/${current.getMonth() + 1}`,
        isToday: dateStr === todayStr,
      };
    });
  }, [selectedDate]);

  const weekRange = useMemo(() => {
    if (weekDays.length < 7) return { fromDate: null, toDate: null, label: "" };
    return {
      fromDate: weekDays[0].date,
      toDate: weekDays[6].date,
      label: `Tuần từ ${weekDays[0].formattedDate} đến ${weekDays[6].formattedDate}`,
    };
  }, [weekDays]);

  const fetchShifts = useCallback(async () => {
    if (!weekRange.fromDate || !weekRange.toDate) return;

    try {
      setIsLoading(true);

      const params = {
        fromDate: weekRange.fromDate,
        toDate: weekRange.toDate,
      };

      if (isDoctor && currentUserId && !isNaN(Number(currentUserId))) {
        params.doctorId = Number(currentUserId);
      } else if (isAdmin && selectedDoctor !== "ALL" && !isNaN(Number(selectedDoctor))) {
        params.doctorId = Number(selectedDoctor);
      }

      if (selectedService !== "ALL") {
        params.serviceType = selectedService;
      }

      if (selectedRoom !== "ALL") {
        params.room = selectedRoom;
      }

      const res = await shiftService.getShifts(params);
      const rawList = res?.data || res || [];

      if (Array.isArray(rawList)) {
        setShifts(rawList.map(mapBackendShiftToUI));
      }
    } catch (err) {
      console.warn("Không thể tải dữ liệu ca tư vấn từ BE:", err);
    } finally {
      setIsLoading(false);
    }
  }, [
    weekRange.fromDate,
    weekRange.toDate,
    isDoctor,
    currentUserId,
    isAdmin,
    selectedDoctor,
    selectedService,
    selectedRoom,
  ]);

  const fetchShiftsRef = useRef(fetchShifts);
  useEffect(() => {
    fetchShiftsRef.current = fetchShifts;
  }, [fetchShifts]);

  useEffect(() => {
    let ignore = false;
    const load = async () => {
      if (!ignore) {
        await fetchShiftsRef.current();
      }
    };
    load();
    return () => {
      ignore = true;
    };
  }, [selectedDate, selectedDoctor, selectedService, selectedRoom]);

  const filteredShifts = useMemo(() => {
    return shifts.filter((shift) => {
      if (isDoctor && currentUserId && !isNaN(Number(currentUserId))) {
        if (
          String(shift.doctorId) !== String(currentUserId) &&
          String(shift.staffId) !== String(currentUserId)
        ) {
          return false;
        }
      }
      if (selectedRoom !== "ALL" && shift.room !== selectedRoom) {
        return false;
      }
      return true;
    });
  }, [shifts, isDoctor, currentUserId, selectedRoom]);

  const activeSessionGroup = useMemo(() => {
    if (!modalState.selectedSessionKey) return null;
    const groups = groupShiftsBySession(filteredShifts);
    return groups.find((g) => g.key === modalState.selectedSessionKey) || null;
  }, [filteredShifts, modalState.selectedSessionKey]);

  const handlePrevWeek = () => {
    const d = new Date(selectedDate);
    d.setDate(d.getDate() - 7);
    setSelectedDate(formatDateToISO(d));
  };

  const handleNextWeek = () => {
    const d = new Date(selectedDate);
    d.setDate(d.getDate() + 7);
    setSelectedDate(formatDateToISO(d));
  };

  const handleToday = () => {
    setSelectedDate(formatDateToISO(new Date()));
  };

  const handleResetFilters = () => {
    setSelectedDoctor("ALL");
    setSelectedService("ALL");
    setSelectedRoom("ALL");
  };

  const handleSessionClick = (group) => {
    setModalState({
      isOpen: true,
      mode: "SESSION_DETAIL",
      selectedSessionKey: group.key,
      selectedDayForCreate: group.date,
      selectedSlotForCreate: group.session,
    });
    if (onShiftSelect) onShiftSelect(group);
  };

  const handleOpenCreateModal = () => {
    setModalState({
      isOpen: true,
      mode: "CREATE",
      selectedSessionKey: null,
      selectedDayForCreate: selectedDate,
      selectedSlotForCreate: "MORNING",
    });
  };

  const handleAddShiftAtCell = (dateStr, slotKey) => {
    setModalState({
      isOpen: true,
      mode: "CREATE",
      selectedSessionKey: null,
      selectedDayForCreate: dateStr,
      selectedSlotForCreate: slotKey,
    });
  };

  const handleCreateBulkShifts = async (payload) => {
    try {
      const res = await shiftService.createBulkShifts(payload);
      const createdData = res?.data || res;
      const count = Array.isArray(createdData) ? createdData.length : "";
      showToast(
        count
          ? `Đã mở thành công ${count} khung giờ tư vấn 30 phút!`
          : "Mở khung giờ tư vấn thành công!",
        "success"
      );
      await fetchShifts();
      return createdData;
    } catch (err) {
      const beMsg =
        err.response?.data?.message ||
        err.response?.data?.error ||
        "Mở khung giờ tư vấn thất bại.";
      showToast(beMsg, "error");
      throw err;
    }
  };

  const handleUpdateShift = async (id, payload) => {
    try {
      const res = await shiftService.updateShift(id, payload);
      const updatedData = res?.data || res;
      showToast("Cập nhật khung giờ tư vấn thành công!", "success");
      await fetchShifts();
      return updatedData;
    } catch (err) {
      const beMsg =
        err.response?.data?.message ||
        err.response?.data?.error ||
        "Cập nhật khung giờ tư vấn thất bại.";
      showToast(beMsg, "error");
      throw err;
    }
  };

  const handleDeleteShift = async (id) => {
    try {
      await shiftService.deleteShift(id);
      showToast("Đã xóa khung giờ tư vấn thành công!", "success");
      await fetchShifts();
    } catch (err) {
      const beMsg =
        err.response?.data?.message ||
        err.response?.data?.error ||
        "Xóa khung giờ tư vấn thất bại.";
      showToast(beMsg, "error");
      throw err;
    }
  };

  return (
    <div className="w-full max-w-[1440px] mx-auto relative">
      <Toast toast={toast} onClose={() => setToast(null)} />

      {/* 1. Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 mb-5">
        <div>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold text-slate-900 tracking-tight">
              Lịch trực tư vấn
            </h1>
            {isLoading && (
              <div className="flex items-center gap-1.5 text-xs font-medium text-blue-700 bg-blue-50 border border-blue-200/80 px-2.5 py-1 rounded-full">
                <Loader2 className="w-3.5 h-3.5 animate-spin" />
                <span>Đang đồng bộ...</span>
              </div>
            )}
          </div>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Quản lý lịch trực và mở khung giờ tư vấn tâm lý 30 phút theo tuần.
          </p>
        </div>

        <div className="flex items-center gap-2 self-start sm:self-auto">
          <button
            type="button"
            onClick={fetchShifts}
            disabled={isLoading}
            className="h-10 px-3.5 text-xs font-semibold text-slate-700 bg-white hover:bg-slate-50 rounded-xl border border-slate-200/90 shadow-xs transition-colors inline-flex items-center gap-1.5 disabled:opacity-50"
            title="Làm mới lịch trực"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? "animate-spin text-blue-600" : ""}`} />
            <span>Làm mới</span>
          </button>

          {(isAdmin || isDoctor) && (
            <button
              type="button"
              onClick={handleOpenCreateModal}
              className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta transition-all duration-200 shrink-0"
            >
              <Plus className="w-4 h-4" />
              <span>Mở ca tư vấn</span>
            </button>
          )}
        </div>
      </div>

      {/* 2. Bộ lọc */}
      <ShiftFilters
        selectedDate={selectedDate}
        onDateChange={setSelectedDate}
        selectedDoctor={selectedDoctor}
        onDoctorChange={setSelectedDoctor}
        selectedService={selectedService}
        onServiceChange={setSelectedService}
        selectedRoom={selectedRoom}
        onRoomChange={setSelectedRoom}
        doctors={doctorList}
        shifts={shifts}
        userRole={userRole}
        currentDoctorName={currentDoctor.name}
        onResetFilters={handleResetFilters}
        onPrevWeek={handlePrevWeek}
        onNextWeek={handleNextWeek}
        onToday={handleToday}
        weekRangeLabel={weekRange.label}
      />

      {/* 3. Lịch gom nhóm theo Buổi */}
      <ShiftCalendar
        weekDays={weekDays}
        shifts={filteredShifts}
        isLoading={isLoading}
        onSessionClick={handleSessionClick}
        onAddShiftClick={handleAddShiftAtCell}
        isAdmin={isAdmin}
        canCreateShift={isAdmin || isDoctor}
      />

      {/* 4. Modal Mở ca 30p / Chi tiết buổi */}
      <ShiftDetailModal
        key={`${modalState.mode}-${modalState.selectedSessionKey || "new"}-${modalState.selectedDayForCreate}-${modalState.selectedSlotForCreate}`}
        isOpen={modalState.isOpen}
        onClose={() => setModalState((prev) => ({ ...prev, isOpen: false }))}
        mode={modalState.mode}
        sessionGroup={activeSessionGroup}
        doctors={doctorList}
        onCreateBulkShifts={handleCreateBulkShifts}
        onUpdateShift={handleUpdateShift}
        onDeleteShift={handleDeleteShift}
        onSwitchToCreate={(dateStr, slotKey) =>
          setModalState({
            isOpen: true,
            mode: "CREATE",
            selectedSessionKey: null,
            selectedDayForCreate: dateStr,
            selectedSlotForCreate: slotKey,
          })
        }
        selectedDayForCreate={modalState.selectedDayForCreate}
        selectedSlotForCreate={modalState.selectedSlotForCreate}
        userRole={userRole}
        currentUserId={currentUserId}
        currentUserName={currentUserName}
      />
    </div>
  );
}
