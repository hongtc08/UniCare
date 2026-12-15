import { useState } from "react";
import { createPortal } from "react-dom";
import {
  X,
  Calendar,
  Clock,
  AlertTriangle,
  Trash2,
  Edit3,
  Loader2,
  Plus,
  Info,
  Check,
} from "lucide-react";
import {
  CLINIC_ROOMS,
  DEFAULT_MAX_SLOTS,
  SHIFT_SLOTS,
} from "./shiftConfig";

function formatDateDMY(dateString) {
  if (!dateString) return "";
  const parts = String(dateString).split("-");
  if (parts.length === 3) {
    return `${parts[2]}/${parts[1]}/${parts[0]}`;
  }
  return dateString;
}

function getSlotStatusBadge(shift) {
  const status = String(shift.status || "OPEN").toUpperCase();
  const booked = Number(shift.bookedCount ?? shift.bookedSlots ?? 0);
  const max = Number(shift.maxCapacity ?? shift.maxSlots ?? DEFAULT_MAX_SLOTS);
  if (status === "ENDED") {
    return (
      <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-slate-100 text-slate-600 border border-slate-200">
        Đã kết thúc
      </span>
    );
  }
  if (status === "FULL" || booked >= max) {
    return (
      <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-orange-100 text-orange-700 border border-orange-200">
        Đã đầy
      </span>
    );
  }
  return (
    <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
      Còn chỗ
    </span>
  );
}

/**
 * Modal Mở ca 30 phút (CREATE) & Chi tiết Buổi tư vấn (SESSION_DETAIL).
 */
export default function ShiftDetailModal(props) {
  if (!props.isOpen) return null;
  return <ShiftDetailModalContent {...props} />;
}

function ShiftDetailModalContent({
  onClose,
  mode = "CREATE", // 'CREATE' | 'SESSION_DETAIL'
  sessionGroup = null,
  doctors = [],
  onCreateBulkShifts,
  onUpdateShift,
  onDeleteShift,
  selectedDayForCreate,
  selectedSlotForCreate = "MORNING",
  userRole = "ADMIN",
  currentUserId,
  currentUserName = "Chuyên gia tâm lý",
}) {
  const isAdmin = userRole === "ADMIN" || userRole === "BAN_QUAN_LY";
  const isDoctor = !isAdmin;

  // ======================== CHẾ ĐỘ CREATE (MỞ CA 30P) ========================
  const initialDoctorId = isDoctor
    ? currentUserId || ""
    : doctors[0]?.id || currentUserId || "";
  const initialSession =
    selectedSlotForCreate === "AFTERNOON" ? "AFTERNOON" : "MORNING";

  const [createForm, setCreateForm] = useState(() => ({
    shiftDate: selectedDayForCreate || new Date().toISOString().split("T")[0],
    doctorId: initialDoctorId,
    room: CLINIC_ROOMS[0] || "",
    session: initialSession,
    createMode: "FULL_SESSION",
    selectedSlots: SHIFT_SLOTS[initialSession].slots.map((s) => s.key),
    maxQuantity: DEFAULT_MAX_SLOTS,
  }));
  const [createError, setCreateError] = useState("");
  const [submittingCreate, setSubmittingCreate] = useState(false);

  // ======================== CHẾ ĐỘ SESSION_DETAIL ========================
  const [editingSlotId, setEditingSlotId] = useState(null);
  const [editSlotForm, setEditSlotForm] = useState({ maxSlots: 1, room: "" });
  const [slotActionLoadingId, setSlotActionLoadingId] = useState(null);
  const [detailError, setDetailError] = useState("");
  const [confirmDeleteSlot, setConfirmDeleteSlot] = useState(null);
  const [showAddMissingPanel, setShowAddMissingPanel] = useState(false);
  const [selectedMissingSlots, setSelectedMissingSlots] = useState([]);
  const [addMissingRoom, setAddMissingRoom] = useState(
    () => sessionGroup?.shifts?.[0]?.room || CLINIC_ROOMS[0] || ""
  );
  const [addingMissing, setAddingMissing] = useState(false);

  const missingSlots = (() => {
    if (!sessionGroup) return [];
    const presetSlots = SHIFT_SLOTS[sessionGroup.session]?.slots || [];
    const existingStarts = new Set(
      (sessionGroup.shifts || []).map((s) => String(s.startTime || "").slice(0, 5))
    );
    return presetSlots.filter(
      (p) => !existingStarts.has(String(p.start || p.key.split("-")[0]).slice(0, 5))
    );
  })();

  const handleOpenAddMissing = () => {
    setSelectedMissingSlots(missingSlots.map((s) => s.key));
    setAddMissingRoom(sessionGroup?.shifts?.[0]?.room || CLINIC_ROOMS[0] || "");
    setDetailError("");
    setShowAddMissingPanel(true);
  };

  const toggleMissingSlotKey = (key) => {
    setSelectedMissingSlots((prev) =>
      prev.includes(key) ? prev.filter((k) => k !== key) : [...prev, key]
    );
  };

  const handleConfirmAddMissing = async () => {
    if (addingMissing || selectedMissingSlots.length === 0 || !sessionGroup) return;
    try {
      setAddingMissing(true);
      setDetailError("");
      await onCreateBulkShifts({
        doctorId: Number(sessionGroup.doctorId),
        shiftDate: sessionGroup.date,
        session: sessionGroup.session,
        mode: "CUSTOM_SLOTS",
        selectedSlots: selectedMissingSlots,
        room: addMissingRoom?.trim() || null,
        maxQuantity: DEFAULT_MAX_SLOTS,
      });
      setShowAddMissingPanel(false);
      setSelectedMissingSlots([]);
    } catch (err) {
      setDetailError(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể mở bổ sung khung giờ."
      );
    } finally {
      setAddingMissing(false);
    }
  };

  const handleSessionChange = (nextSession) => {
    const slots = SHIFT_SLOTS[nextSession]?.slots || [];
    setCreateForm((prev) => ({
      ...prev,
      session: nextSession,
      selectedSlots: slots.map((s) => s.key),
    }));
    if (createError) setCreateError("");
  };

  const handleCreateSubmit = async (e) => {
    e.preventDefault();
    if (submittingCreate) return;

    if (!createForm.shiftDate) {
      setCreateError("Vui lòng chọn ngày mở ca tư vấn.");
      return;
    }
    if (!createForm.doctorId) {
      setCreateError("Vui lòng chọn Chuyên gia tâm lý phụ trách.");
      return;
    }
    if (
      createForm.createMode === "CUSTOM_SLOTS" &&
      createForm.selectedSlots.length === 0
    ) {
      setCreateError("Vui lòng chọn ít nhất 1 khung giờ 30 phút.");
      return;
    }

    try {
      setSubmittingCreate(true);
      setCreateError("");
      await onCreateBulkShifts({
        doctorId: Number(createForm.doctorId),
        shiftDate: createForm.shiftDate,
        session: createForm.session,
        mode: createForm.createMode,
        selectedSlots:
          createForm.createMode === "CUSTOM_SLOTS"
            ? createForm.selectedSlots
            : undefined,
        room: createForm.room.trim() || null,
        maxQuantity: Number(createForm.maxQuantity) || DEFAULT_MAX_SLOTS,
      });
      onClose();
    } catch (err) {
      const msg =
        err?.response?.data?.message ||
        err?.response?.data?.error ||
        err?.message ||
        "Không thể mở khung giờ tư vấn. Vui lòng kiểm tra lại.";
      setCreateError(msg);
    } finally {
      setSubmittingCreate(false);
    }
  };

  // Quản lý từng khung 30p trong SESSION_DETAIL
  const canManageSession =
    sessionGroup != null &&
    (isAdmin ||
      (isDoctor && Number(sessionGroup.doctorId) === Number(currentUserId)));

  const startEditSlot = (slot) => {
    setEditingSlotId(slot.id);
    setEditSlotForm({
      maxSlots: Number(slot.maxCapacity ?? slot.maxSlots ?? DEFAULT_MAX_SLOTS),
      room: slot.room || "",
    });
    setDetailError("");
  };

  const handleSaveSlot = async (slot) => {
    if (slotActionLoadingId) return;
    try {
      setSlotActionLoadingId(slot.id);
      setDetailError("");
      await onUpdateShift(slot.id, {
        shiftDate: slot.date || sessionGroup.date,
        startTime: slot.startTime,
        endTime: slot.endTime,
        doctorId: Number(slot.doctorId ?? sessionGroup.doctorId),
        serviceType: "TU_VAN_TAM_LY",
        room: editSlotForm.room.trim() || null,
        maxSlots: Number(editSlotForm.maxSlots) || DEFAULT_MAX_SLOTS,
        status: slot.status || "OPEN",
      });
      setEditingSlotId(null);
    } catch (err) {
      setDetailError(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể cập nhật khung giờ tư vấn."
      );
    } finally {
      setSlotActionLoadingId(null);
    }
  };

  const handleDeleteSlot = (slot) => {
    if (slotActionLoadingId) return;
    setConfirmDeleteSlot(slot);
  };

  const handleConfirmDeleteSlot = async () => {
    if (!confirmDeleteSlot || slotActionLoadingId) return;
    const slot = confirmDeleteSlot;
    try {
      setSlotActionLoadingId(slot.id);
      setDetailError("");
      await onDeleteShift(slot.id);
      if (editingSlotId === slot.id) setEditingSlotId(null);
      setConfirmDeleteSlot(null);
    } catch (err) {
      setDetailError(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể xóa khung giờ tư vấn."
      );
      setConfirmDeleteSlot(null);
    } finally {
      setSlotActionLoadingId(null);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/35 backdrop-blur-[1px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="shift-modal-title"
      onClick={(e) => {
        if (e.target === e.currentTarget && !submittingCreate && !slotActionLoadingId) {
          onClose();
        }
      }}
    >
      <div
        className={`bg-white rounded-2xl shadow-2xl border border-slate-200/90 ${
          mode === "CREATE" ? "max-w-md" : "max-w-2xl"
        } w-full max-h-[92vh] flex flex-col overflow-hidden`}
      >
        {/* HEADER */}
        {mode === "CREATE" ? (
          <div className="p-5 border-b border-slate-200/80 flex items-center justify-between gap-3 shrink-0">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
                <Calendar className="w-5 h-5" />
              </div>
              <div>
                <h2 id="shift-modal-title" className="text-base font-bold text-slate-900">
                  Mở ca tư vấn mới
                </h2>
                <p className="text-xs text-slate-500 mt-0.5">
                  Hệ thống tự động chia thành 8 khung giờ 30 phút.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={onClose}
              disabled={submittingCreate}
              className="w-9 h-9 rounded-lg hover:bg-slate-100 flex items-center justify-center text-slate-400 hover:text-slate-700 transition-colors"
              aria-label="Đóng"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        ) : (
          <div className="px-5 py-4 border-b border-slate-100 bg-slate-50/80 flex items-center justify-between gap-3 shrink-0">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
                <Clock className="w-5 h-5" />
              </div>
              <div>
                <h2 id="shift-modal-title" className="text-base font-bold text-slate-800">
                  {`Chi tiết ${
                    sessionGroup?.session === "AFTERNOON" ? "Ca Chiều" : "Ca Sáng"
                  } · ${formatDateDMY(sessionGroup?.date)}`}
                </h2>
                <p className="text-xs text-slate-500">
                  {`${sessionGroup?.doctorName || "Chuyên gia tâm lý"} · ${
                    sessionGroup?.shifts?.length || 0
                  } khung giờ đã mở`}
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={onClose}
              disabled={Boolean(slotActionLoadingId)}
              className="w-9 h-9 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-200/60 flex items-center justify-center transition-colors"
              aria-label="Đóng"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        )}

        {/* BODY: CHẾ ĐỘ CREATE — Giống y hệt uxui-proposals-preview.html */}
        {mode === "CREATE" ? (
          <form onSubmit={handleCreateSubmit} className="flex flex-col flex-1 overflow-hidden">
            <div className="p-5 space-y-4 overflow-y-auto flex-1 text-xs">
              {createError && (
                <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 flex items-start gap-2 font-medium">
                  <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
                  <span>{createError}</span>
                </div>
              )}

              {/* 1. Ngày trực */}
              <div>
                <label htmlFor="shift-date" className="block font-semibold text-slate-700 mb-1.5">
                  Ngày trực
                </label>
                <input
                  id="shift-date"
                  type="date"
                  value={createForm.shiftDate}
                  onChange={(e) => {
                    setCreateForm((prev) => ({ ...prev, shiftDate: e.target.value }));
                    if (createError) setCreateError("");
                  }}
                  disabled={submittingCreate}
                  className="w-full px-3 py-2.5 rounded-xl border border-slate-200 bg-white text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-600/15 focus:border-blue-600 tabular-nums"
                />
              </div>

              {/* Chọn Chuyên gia (chỉ hiện khi là ADMIN) */}
              {isAdmin && (
                <div>
                  <label htmlFor="shift-doctor" className="block font-semibold text-slate-700 mb-1.5">
                    Chuyên gia phụ trách
                  </label>
                  <select
                    id="shift-doctor"
                    value={createForm.doctorId}
                    onChange={(e) => {
                      setCreateForm((prev) => ({ ...prev, doctorId: e.target.value }));
                      if (createError) setCreateError("");
                    }}
                    disabled={submittingCreate}
                    className="w-full px-3 py-2.5 rounded-xl border border-slate-200 bg-white text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-600/15 focus:border-blue-600"
                  >
                    <option value="">-- Chọn Chuyên gia tâm lý --</option>
                    {doctors.map((doc) => (
                      <option key={doc.id} value={doc.id}>
                        {doc.name}
                      </option>
                    ))}
                  </select>
                </div>
              )}

              {/* 2. Buổi trực */}
              <div>
                <label className="block font-semibold text-slate-700 mb-1.5">
                  Buổi trực
                </label>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => handleSessionChange("MORNING")}
                    disabled={submittingCreate}
                    className={`relative p-3 rounded-xl border text-left transition-all ${
                      createForm.session === "MORNING"
                        ? "border-blue-600 bg-blue-50/70"
                        : "border-slate-200 bg-white hover:bg-slate-50"
                    }`}
                  >
                    {createForm.session === "MORNING" && (
                      <span className="absolute top-2.5 right-2.5 w-4 h-4 rounded-full bg-blue-600 text-white flex items-center justify-center">
                        <Check className="w-2.5 h-2.5 stroke-[3]" />
                      </span>
                    )}
                    <div className="font-semibold text-slate-800">Ca Sáng</div>
                    <div className="text-xs text-slate-500 tabular-nums mt-0.5">
                      07:30 – 11:30
                    </div>
                  </button>

                  <button
                    type="button"
                    onClick={() => handleSessionChange("AFTERNOON")}
                    disabled={submittingCreate}
                    className={`relative p-3 rounded-xl border text-left transition-all ${
                      createForm.session === "AFTERNOON"
                        ? "border-blue-600 bg-blue-50/70"
                        : "border-slate-200 bg-white hover:bg-slate-50"
                    }`}
                  >
                    {createForm.session === "AFTERNOON" && (
                      <span className="absolute top-2.5 right-2.5 w-4 h-4 rounded-full bg-blue-600 text-white flex items-center justify-center">
                        <Check className="w-2.5 h-2.5 stroke-[3]" />
                      </span>
                    )}
                    <div className="font-semibold text-slate-800">Ca Chiều</div>
                    <div className="text-xs text-slate-500 tabular-nums mt-0.5">
                      13:00 – 17:00
                    </div>
                  </button>
                </div>
              </div>

              {/* 3. Phòng tư vấn */}
              <div>
                <label htmlFor="shift-room" className="block font-semibold text-slate-700 mb-1.5">
                  Phòng tư vấn
                </label>
                <select
                  id="shift-room"
                  value={createForm.room}
                  onChange={(e) =>
                    setCreateForm((prev) => ({ ...prev, room: e.target.value }))
                  }
                  disabled={submittingCreate}
                  className="w-full px-3 py-2.5 rounded-xl border border-slate-200 bg-white text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-600/15 focus:border-blue-600"
                >
                  {CLINIC_ROOMS.map((room) => (
                    <option key={room} value={room}>
                      {room}
                    </option>
                  ))}
                </select>
              </div>

              {/* 4. Hộp thông tin */}
              <div className="p-3 rounded-xl bg-blue-50/70 border border-blue-100 text-blue-800 flex items-start gap-2">
                <Info className="w-4 h-4 text-blue-600 shrink-0 mt-0.5" />
                <span>
                  Chuyên gia phụ trách:{" "}
                  <strong>
                    {isDoctor
                      ? currentUserName
                      : doctors.find((d) => String(d.id) === String(createForm.doctorId))
                          ?.name || currentUserName}
                  </strong>
                  . Nếu ngày này đã có ca trùng buổi, hệ thống sẽ cảnh báo tránh tạo trùng.
                </span>
              </div>
            </div>

            {/* FOOTER CREATE */}
            <div className="p-4 border-t border-slate-200/80 bg-slate-50/60 flex items-center justify-end gap-2 shrink-0">
              <button
                type="button"
                onClick={onClose}
                disabled={submittingCreate}
                className="px-4 py-2.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 transition-colors"
              >
                Hủy bỏ
              </button>
              <button
                type="submit"
                disabled={submittingCreate}
                className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-xs font-semibold text-white transition-colors disabled:opacity-50"
              >
                {submittingCreate ? (
                  <>
                    <Loader2 className="w-3.5 h-3.5 animate-spin" />
                    <span>Đang tạo...</span>
                  </>
                ) : (
                  <span>Xác nhận mở 8 khung giờ</span>
                )}
              </button>
            </div>
          </form>
        ) : (
          /* BODY: CHẾ ĐỘ SESSION_DETAIL */
          <>
            <div className="p-5 space-y-3 overflow-y-auto flex-1 text-xs">
              {detailError && (
                <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 flex items-start gap-2 font-medium">
                  <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
                  <span>{detailError}</span>
                </div>
              )}

              {canManageSession && missingSlots.length > 0 && (
                <div className="bg-blue-50/60 border border-blue-200/80 rounded-xl p-3.5 space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="text-blue-900 font-medium text-xs">
                      Buổi này còn thiếu <strong>{missingSlots.length}</strong> khung giờ 30 phút.
                    </span>
                    {!showAddMissingPanel && (
                      <button
                        type="button"
                        onClick={handleOpenAddMissing}
                        className="h-9 inline-flex items-center gap-1 px-3.5 rounded-xl text-xs font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] shadow-cta transition-all duration-200"
                      >
                        <Plus className="w-3.5 h-3.5" />
                        <span>Mở thêm khung</span>
                      </button>
                    )}
                  </div>

                  {showAddMissingPanel && (
                    <div className="pt-2.5 border-t border-blue-200/70 space-y-3">
                      <div>
                        <span className="block text-xs font-semibold text-slate-700 mb-1.5">
                          Chọn khung giờ còn thiếu cần mở:
                        </span>
                        <div className="flex flex-wrap gap-2">
                          {missingSlots.map((slot) => {
                            const checked = selectedMissingSlots.includes(slot.key);
                            return (
                              <button
                                key={slot.key}
                                type="button"
                                onClick={() => toggleMissingSlotKey(slot.key)}
                                disabled={addingMissing}
                                className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-xs font-semibold tabular-nums transition-all ${
                                  checked
                                    ? "bg-blue-600 text-white border-blue-600 shadow-xs"
                                    : "bg-white text-slate-700 border-slate-300 hover:border-blue-400"
                                }`}
                              >
                                {checked && <Check className="w-3.5 h-3.5" />}
                                <span>{slot.label}</span>
                              </button>
                            );
                          })}
                        </div>
                      </div>

                      <div className="flex flex-wrap items-end justify-between gap-2.5">
                        <div className="flex-1 min-w-[200px]">
                          <label className="block text-xs font-semibold text-slate-700 mb-1">
                            Phòng tư vấn
                          </label>
                          <select
                            value={addMissingRoom}
                            onChange={(e) => setAddMissingRoom(e.target.value)}
                            disabled={addingMissing}
                            className="w-full h-9 px-2.5 text-xs bg-white border border-slate-300 rounded-lg text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                          >
                            {CLINIC_ROOMS.map((r) => (
                              <option key={r} value={r}>
                                {r}
                              </option>
                            ))}
                          </select>
                        </div>

                        <div className="flex items-center gap-2">
                          <button
                            type="button"
                            onClick={() => setShowAddMissingPanel(false)}
                            disabled={addingMissing}
                            className="h-9 px-3.5 text-xs font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-lg transition-colors"
                          >
                            Hủy
                          </button>
                          <button
                            type="button"
                            onClick={handleConfirmAddMissing}
                            disabled={addingMissing || selectedMissingSlots.length === 0}
                            className="h-9 inline-flex items-center gap-1.5 px-4 text-xs font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-lg shadow-cta disabled:opacity-45 transition-all"
                          >
                            {addingMissing ? (
                              <>
                                <Loader2 className="w-3.5 h-3.5 animate-spin" />
                                <span>Đang mở...</span>
                              </>
                            ) : (
                              <>
                                <Plus className="w-3.5 h-3.5" />
                                <span>Mở {selectedMissingSlots.length} khung</span>
                              </>
                            )}
                          </button>
                        </div>
                      </div>
                    </div>
                  )}
                </div>
              )}

              {!sessionGroup?.shifts?.length ? (
                <div className="py-10 text-center text-slate-400">
                  Không còn khung giờ nào trong buổi này.
                </div>
              ) : (
                <div className="divide-y divide-slate-100 border border-slate-200/80 rounded-xl overflow-hidden">
                  {sessionGroup.shifts.map((slot) => {
                    const booked = Number(slot.bookedCount ?? slot.bookedSlots ?? 0);
                    const max = Number(
                      slot.maxCapacity ?? slot.maxSlots ?? DEFAULT_MAX_SLOTS
                    );
                    const isEditingThis = editingSlotId === slot.id;
                    const isBusy = slotActionLoadingId === slot.id;

                    return (
                      <div
                        key={slot.id}
                        className={
                          isEditingThis
                            ? "p-3.5 bg-blue-50/50 border border-blue-200 rounded-xl m-2 transition-all"
                            : "p-3.5 bg-white hover:bg-slate-50/60 transition-colors"
                        }
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <div className="space-y-0.5">
                            <div className="flex items-center gap-2">
                              <span className="font-bold text-sm text-slate-800">
                                {slot.startTime} – {slot.endTime}
                              </span>
                              {getSlotStatusBadge(slot)}
                            </div>
                            <p className="text-[11px] text-slate-500">
                              Phòng:{" "}
                              <strong className="text-slate-700">
                                {slot.room || "Chưa gán phòng"}
                              </strong>{" "}
                              · Đã đặt:{" "}
                              <strong className="text-blue-700">
                                {booked}/{max}
                              </strong>{" "}
                              lượt
                            </p>
                          </div>

                          {canManageSession && !isEditingThis && (
                            <div className="flex items-center gap-1.5">
                              <button
                                type="button"
                                onClick={() => startEditSlot(slot)}
                                disabled={Boolean(slotActionLoadingId)}
                                className="inline-flex items-center gap-1 px-2.5 py-1.5 text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 rounded-lg disabled:opacity-50"
                              >
                                <Edit3 className="w-3.5 h-3.5" />
                                <span>Sửa</span>
                              </button>
                              <button
                                type="button"
                                onClick={() => handleDeleteSlot(slot)}
                                disabled={Boolean(slotActionLoadingId) || booked > 0}
                                title={
                                  booked > 0
                                    ? "Không thể xóa khung giờ đã có sinh viên đặt"
                                    : "Xóa khung giờ này"
                                }
                                className="inline-flex items-center gap-1 px-2.5 py-1.5 text-xs font-semibold text-rose-700 bg-rose-50 hover:bg-rose-100 border border-rose-200 rounded-lg disabled:opacity-40 disabled:cursor-not-allowed"
                              >
                                {isBusy ? (
                                  <Loader2 className="w-3.5 h-3.5 animate-spin" />
                                ) : (
                                  <Trash2 className="w-3.5 h-3.5" />
                                )}
                                <span>Xóa</span>
                              </button>
                            </div>
                          )}
                        </div>

                        {isEditingThis && (
                          <div className="mt-3 pt-3 border-t border-blue-200/70 grid grid-cols-1 sm:grid-cols-12 gap-2.5 items-end">
                            <div className="sm:col-span-6">
                              <label className="block text-xs font-semibold text-slate-700 mb-1">
                                Phòng tư vấn
                              </label>
                              <select
                                value={editSlotForm.room}
                                onChange={(e) =>
                                  setEditSlotForm((prev) => ({
                                    ...prev,
                                    room: e.target.value,
                                  }))
                                }
                                className="w-full h-9 px-2.5 text-xs bg-white border border-slate-300 rounded-lg text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                              >
                                <option value="">-- Chưa cố định phòng --</option>
                                {Array.from(
                                  new Set([
                                    ...CLINIC_ROOMS,
                                    ...(editSlotForm.room ? [editSlotForm.room] : []),
                                  ])
                                ).map((r) => (
                                  <option key={r} value={r}>
                                    {r}
                                  </option>
                                ))}
                              </select>
                            </div>
                            <div className="sm:col-span-3">
                              <label className="block text-xs font-semibold text-slate-700 mb-1">
                                Số SV tối đa
                              </label>
                              <input
                                type="number"
                                min={Math.max(1, booked)}
                                max={20}
                                value={editSlotForm.maxSlots}
                                onChange={(e) =>
                                  setEditSlotForm((prev) => ({
                                    ...prev,
                                    maxSlots: e.target.value,
                                  }))
                                }
                                className="w-full h-9 px-2.5 text-xs bg-white border border-slate-300 rounded-lg tabular-nums focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                              />
                            </div>
                            <div className="sm:col-span-3 flex items-center justify-end gap-1.5">
                              <button
                                type="button"
                                onClick={() => setEditingSlotId(null)}
                                disabled={isBusy}
                                className="h-9 px-3 text-xs font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-lg transition-colors"
                              >
                                Hủy
                              </button>
                              <button
                                type="button"
                                onClick={() => handleSaveSlot(slot)}
                                disabled={isBusy}
                                className="h-9 px-3.5 text-xs font-semibold text-white bg-blue-600 hover:bg-blue-700 rounded-lg disabled:opacity-50 transition-colors"
                              >
                                {isBusy ? "Lưu..." : "Lưu"}
                              </button>
                            </div>
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            <div className="px-5 py-3.5 bg-slate-50 border-t border-slate-100 flex items-center justify-end shrink-0">
              <button
                type="button"
                onClick={onClose}
                className="px-4 py-2 text-xs font-semibold text-slate-700 bg-white border border-slate-200 hover:bg-slate-100 rounded-lg"
              >
                Đóng
              </button>
            </div>
          </>
        )}
      </div>

      {/* CONFIRM DELETE MODAL — Chuẩn UI Phương án B */}
      {confirmDeleteSlot &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[10000] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            aria-labelledby="confirm-delete-slot-title"
            onClick={(e) => {
              if (e.target === e.currentTarget && !slotActionLoadingId) {
                setConfirmDeleteSlot(null);
              }
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-md w-full overflow-hidden">
              <div className="p-6 flex items-start gap-4">
                <div className="w-11 h-11 rounded-xl bg-red-50 text-red-600 border border-red-100 flex items-center justify-center shrink-0">
                  <AlertTriangle className="w-5 h-5" />
                </div>
                <div className="space-y-1.5">
                  <h3
                    id="confirm-delete-slot-title"
                    className="text-base font-bold text-slate-900"
                  >
                    Xác nhận xóa khung giờ
                  </h3>
                  <p className="text-sm text-slate-600 leading-relaxed">
                    Bạn có chắc muốn xóa khung giờ{" "}
                    <strong className="text-slate-900 tabular-nums">
                      {confirmDeleteSlot.startTime} – {confirmDeleteSlot.endTime}
                    </strong>{" "}
                    ngày{" "}
                    <strong className="text-slate-900 tabular-nums">
                      {formatDateDMY(sessionGroup?.date)}
                    </strong>{" "}
                    của{" "}
                    <strong className="text-slate-900">
                      {sessionGroup?.doctorName || "Chuyên gia tâm lý"}
                    </strong>
                    ?
                  </p>
                </div>
              </div>
              <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={() => setConfirmDeleteSlot(null)}
                  disabled={Boolean(slotActionLoadingId)}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors disabled:opacity-50"
                >
                  Hủy
                </button>
                <button
                  type="button"
                  onClick={handleConfirmDeleteSlot}
                  disabled={Boolean(slotActionLoadingId)}
                  className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-red-600 hover:bg-red-700 rounded-xl shadow-md shadow-red-500/25 transition-all disabled:opacity-50"
                >
                  {slotActionLoadingId === confirmDeleteSlot.id ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin" />
                      <span>Đang xóa...</span>
                    </>
                  ) : (
                    <span>Xóa khung giờ</span>
                  )}
                </button>
              </div>
            </div>
          </div>,
          document.body
        )}
    </div>
  );
}
