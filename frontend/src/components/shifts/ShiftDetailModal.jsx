import { useState } from "react";
import {
  X,
  Calendar,
  Clock,
  User,
  Building2,
  AlertTriangle,
  Trash2,
  Edit3,
  Loader2,
  CheckSquare,
  Check,
  Plus,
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
      <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-slate-100 text-slate-600 border border-slate-200">
        Đã kết thúc
      </span>
    );
  }
  if (status === "FULL" || booked >= max) {
    return (
      <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-rose-50 text-rose-700 border border-rose-200">
        Đã đầy
      </span>
    );
  }
  return (
    <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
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
  onSwitchToCreate,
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
    room: "",
    session: initialSession,
    createMode: "FULL_SESSION", // 'FULL_SESSION' | 'CUSTOM_SLOTS'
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

  const sessionSlotsList = SHIFT_SLOTS[createForm.session]?.slots || [];

  const handleSessionChange = (nextSession) => {
    const slots = SHIFT_SLOTS[nextSession]?.slots || [];
    setCreateForm((prev) => ({
      ...prev,
      session: nextSession,
      selectedSlots: slots.map((s) => s.key),
    }));
    if (createError) setCreateError("");
  };

  const toggleSlotKey = (key) => {
    setCreateForm((prev) => {
      const exists = prev.selectedSlots.includes(key);
      return {
        ...prev,
        selectedSlots: exists
          ? prev.selectedSlots.filter((k) => k !== key)
          : [...prev.selectedSlots, key],
      };
    });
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

  const handleDeleteSlot = async (slot) => {
    if (slotActionLoadingId) return;
    if (
      !window.confirm(
        `Xóa khung giờ ${slot.startTime} – ${slot.endTime} của ${sessionGroup.doctorName}?`
      )
    ) {
      return;
    }
    try {
      setSlotActionLoadingId(slot.id);
      setDetailError("");
      await onDeleteShift(slot.id);
      if (editingSlotId === slot.id) setEditingSlotId(null);
    } catch (err) {
      setDetailError(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể xóa khung giờ tư vấn."
      );
    } finally {
      setSlotActionLoadingId(null);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      aria-labelledby="shift-modal-title"
    >
      <div className="bg-white rounded-2xl shadow-xl border border-slate-200/90 max-w-2xl w-full max-h-[92vh] flex flex-col overflow-hidden">
        {/* HEADER */}
        <div className="px-5 py-4 border-b border-slate-100 bg-slate-50/80 flex items-center justify-between gap-3 shrink-0">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-purple-100 text-purple-700 flex items-center justify-center shrink-0">
              <Clock className="w-5 h-5" />
            </div>
            <div>
              <h2 id="shift-modal-title" className="text-base font-bold text-slate-800">
                {mode === "CREATE"
                  ? "Mở Khung Giờ Tư Vấn Tâm Lý (30 phút)"
                  : `Chi tiết ${
                      sessionGroup?.session === "AFTERNOON" ? "Ca Chiều" : "Ca Sáng"
                    } · ${formatDateDMY(sessionGroup?.date)}`}
              </h2>
              <p className="text-xs text-slate-500">
                {mode === "CREATE"
                  ? "Mỗi khung 30 phút mặc định 1 sinh viên / lượt tư vấn 1–1"
                  : `${sessionGroup?.doctorName || "Chuyên gia tâm lý"} · ${
                      sessionGroup?.shifts?.length || 0
                    } khung giờ đã mở`}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={submittingCreate || Boolean(slotActionLoadingId)}
            className="p-1.5 text-slate-400 hover:text-slate-600 hover:bg-slate-200/60 rounded-lg transition-colors"
            aria-label="Đóng"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* BODY: CHẾ ĐỘ CREATE */}
        {mode === "CREATE" ? (
          <form onSubmit={handleCreateSubmit} className="flex flex-col flex-1 overflow-hidden">
            <div className="p-5 space-y-4 overflow-y-auto flex-1 text-xs">
              {createError && (
                <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 flex items-start gap-2 font-medium">
                  <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
                  <span>{createError}</span>
                </div>
              )}

              {/* Ngày & Chuyên gia tâm lý */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label
                    htmlFor="shift-date"
                    className="block font-bold text-slate-700 uppercase tracking-wider mb-1.5"
                  >
                    Ngày tư vấn <span className="text-red-500">*</span>
                  </label>
                  <div className="relative">
                    <Calendar className="w-4 h-4 text-slate-400 absolute left-3 top-2.5 pointer-events-none" />
                    <input
                      id="shift-date"
                      type="date"
                      value={createForm.shiftDate}
                      onChange={(e) => {
                        setCreateForm((prev) => ({ ...prev, shiftDate: e.target.value }));
                        if (createError) setCreateError("");
                      }}
                      disabled={submittingCreate}
                      className="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                    />
                  </div>
                </div>

                <div>
                  <label
                    htmlFor="shift-doctor"
                    className="block font-bold text-slate-700 uppercase tracking-wider mb-1.5"
                  >
                    Chuyên gia tâm lý <span className="text-red-500">*</span>
                  </label>
                  <div className="relative">
                    <User className="w-4 h-4 text-slate-400 absolute left-3 top-2.5 pointer-events-none" />
                    {isDoctor ? (
                      <input
                        id="shift-doctor"
                        type="text"
                        value={currentUserName}
                        disabled
                        className="w-full pl-9 pr-3 py-2 text-sm border border-slate-200 bg-slate-100 text-slate-700 rounded-lg cursor-not-allowed font-medium"
                      />
                    ) : (
                      <select
                        id="shift-doctor"
                        value={createForm.doctorId}
                        onChange={(e) => {
                          setCreateForm((prev) => ({ ...prev, doctorId: e.target.value }));
                          if (createError) setCreateError("");
                        }}
                        disabled={submittingCreate}
                        className="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                      >
                        <option value="">-- Chọn Chuyên gia tâm lý --</option>
                        {doctors.map((doc) => (
                          <option key={doc.id} value={doc.id}>
                            {doc.name}
                          </option>
                        ))}
                      </select>
                    )}
                  </div>
                </div>
              </div>

              {/* Phòng tư vấn & Sức chứa mặc định */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label
                    htmlFor="shift-room"
                    className="block font-bold text-slate-700 uppercase tracking-wider mb-1.5"
                  >
                    Phòng tư vấn (tùy chọn)
                  </label>
                  <div className="relative">
                    <Building2 className="w-4 h-4 text-slate-400 absolute left-3 top-2.5 pointer-events-none" />
                    <input
                      id="shift-room"
                      type="text"
                      list="unicare-counseling-rooms"
                      value={createForm.room}
                      onChange={(e) =>
                        setCreateForm((prev) => ({ ...prev, room: e.target.value }))
                      }
                      disabled={submittingCreate}
                      placeholder="Để trống nếu chưa cố định phòng"
                      className="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                    />
                    <datalist id="unicare-counseling-rooms">
                      {CLINIC_ROOMS.map((r) => (
                        <option key={r} value={r} />
                      ))}
                    </datalist>
                  </div>
                </div>

                <div>
                  <label
                    htmlFor="shift-max-qty"
                    className="block font-bold text-slate-700 uppercase tracking-wider mb-1.5"
                  >
                    Số SV tối đa / khung 30 phút
                  </label>
                  <input
                    id="shift-max-qty"
                    type="number"
                    min={1}
                    max={20}
                    value={createForm.maxQuantity}
                    onChange={(e) =>
                      setCreateForm((prev) => ({ ...prev, maxQuantity: e.target.value }))
                    }
                    disabled={submittingCreate}
                    className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                  />
                </div>
              </div>

              {/* Chọn Buổi */}
              <div>
                <span className="block font-bold text-slate-700 uppercase tracking-wider mb-1.5">
                  Buổi làm việc <span className="text-red-500">*</span>
                </span>
                <div className="grid grid-cols-2 gap-3">
                  {["MORNING", "AFTERNOON"].map((sessionKey) => {
                    const preset = SHIFT_SLOTS[sessionKey];
                    const active = createForm.session === sessionKey;
                    return (
                      <button
                        key={sessionKey}
                        type="button"
                        onClick={() => handleSessionChange(sessionKey)}
                        className={`p-3 rounded-xl border text-left transition-all ${
                          active
                            ? "border-blue-500 bg-blue-50/70 text-blue-900 ring-2 ring-blue-500/20"
                            : "border-slate-200 bg-white text-slate-700 hover:bg-slate-50"
                        }`}
                      >
                        <div className="font-bold text-sm">{preset.label}</div>
                        <div className="text-[11px] text-slate-500 mt-0.5">
                          {preset.slots.length} khung · 30 phút/khung
                        </div>
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* Chế độ mở ca */}
              <div className="space-y-3 p-3.5 rounded-xl bg-slate-50 border border-slate-200/80">
                <span className="block font-bold text-slate-700 uppercase tracking-wider">
                  Chế độ mở khung giờ
                </span>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  <label
                    className={`flex items-start gap-2.5 p-2.5 rounded-lg border cursor-pointer transition-colors ${
                      createForm.createMode === "FULL_SESSION"
                        ? "bg-white border-blue-400 shadow-xs"
                        : "bg-slate-50 border-slate-200"
                    }`}
                  >
                    <input
                      type="radio"
                      name="createMode"
                      checked={createForm.createMode === "FULL_SESSION"}
                      onChange={() =>
                        setCreateForm((prev) => ({
                          ...prev,
                          createMode: "FULL_SESSION",
                        }))
                      }
                      className="mt-0.5 text-blue-600"
                    />
                    <div>
                      <span className="font-bold text-slate-800 block">
                        Mở trọn buổi (8 khung 30 phút)
                      </span>
                      <span className="text-[11px] text-slate-500">
                        Tạo đồng loạt toàn bộ 8 khung giờ của buổi đã chọn
                      </span>
                    </div>
                  </label>

                  <label
                    className={`flex items-start gap-2.5 p-2.5 rounded-lg border cursor-pointer transition-colors ${
                      createForm.createMode === "CUSTOM_SLOTS"
                        ? "bg-white border-blue-400 shadow-xs"
                        : "bg-slate-50 border-slate-200"
                    }`}
                  >
                    <input
                      type="radio"
                      name="createMode"
                      checked={createForm.createMode === "CUSTOM_SLOTS"}
                      onChange={() =>
                        setCreateForm((prev) => ({
                          ...prev,
                          createMode: "CUSTOM_SLOTS",
                        }))
                      }
                      className="mt-0.5 text-blue-600"
                    />
                    <div>
                      <span className="font-bold text-slate-800 block">
                        Mở lẻ từng khung giờ
                      </span>
                      <span className="text-[11px] text-slate-500">
                        Tự tick chọn các khung 30 phút khả dụng
                      </span>
                    </div>
                  </label>
                </div>

                {/* Checkbox grid 8 khung khi chọn CUSTOM_SLOTS */}
                {createForm.createMode === "CUSTOM_SLOTS" && (
                  <div className="pt-2 space-y-2">
                    <div className="flex items-center justify-between text-[11px]">
                      <span className="font-semibold text-slate-600 flex items-center gap-1">
                        <CheckSquare className="w-3.5 h-3.5 text-blue-600" />
                        Đã chọn {createForm.selectedSlots.length}/{sessionSlotsList.length} khung
                      </span>
                      <div className="flex gap-2">
                        <button
                          type="button"
                          onClick={() =>
                            setCreateForm((prev) => ({
                              ...prev,
                              selectedSlots: sessionSlotsList.map((s) => s.key),
                            }))
                          }
                          className="text-blue-600 font-semibold hover:underline"
                        >
                          Chọn tất cả
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            setCreateForm((prev) => ({ ...prev, selectedSlots: [] }))
                          }
                          className="text-slate-500 font-semibold hover:underline"
                        >
                          Bỏ chọn
                        </button>
                      </div>
                    </div>

                    <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
                      {sessionSlotsList.map((slot) => {
                        const checked = createForm.selectedSlots.includes(slot.key);
                        return (
                          <button
                            key={slot.key}
                            type="button"
                            onClick={() => toggleSlotKey(slot.key)}
                            className={`px-2.5 py-2 rounded-lg border text-xs font-semibold flex items-center justify-between transition-all ${
                              checked
                                ? "bg-blue-600 text-white border-blue-600 shadow-xs"
                                : "bg-white text-slate-700 border-slate-200 hover:border-blue-300"
                            }`}
                          >
                            <span>{slot.label}</span>
                            {checked && <Check className="w-3.5 h-3.5 shrink-0" />}
                          </button>
                        );
                      })}
                    </div>
                  </div>
                )}
              </div>
            </div>

            {/* FOOTER CREATE */}
            <div className="px-5 py-3.5 bg-slate-50 border-t border-slate-100 flex items-center justify-end gap-2.5 shrink-0">
              <button
                type="button"
                onClick={onClose}
                disabled={submittingCreate}
                className="px-4 py-2 text-xs font-semibold text-slate-600 hover:bg-slate-200/60 rounded-lg"
              >
                Hủy bỏ
              </button>
              <button
                type="submit"
                disabled={submittingCreate}
                className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-bold text-white bg-blue-600 hover:bg-blue-700 rounded-lg disabled:opacity-50 shadow-xs"
              >
                {submittingCreate ? (
                  <>
                    <Loader2 className="w-3.5 h-3.5 animate-spin" />
                    <span>Đang tạo khung giờ...</span>
                  </>
                ) : (
                  <>
                    <Plus className="w-3.5 h-3.5" />
                    <span>
                      {createForm.createMode === "FULL_SESSION"
                        ? "Mở trọn 8 khung giờ"
                        : `Mở ${createForm.selectedSlots.length} khung đã chọn`}
                    </span>
                  </>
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

              {canManageSession && onSwitchToCreate && (
                <div className="flex items-center justify-between bg-blue-50/60 border border-blue-200/70 rounded-xl px-3.5 py-2.5">
                  <span className="text-blue-900 font-medium">
                    Cần bổ sung thêm khung giờ 30 phút cho buổi này?
                  </span>
                  <button
                    type="button"
                    onClick={() =>
                      onSwitchToCreate(sessionGroup.date, sessionGroup.session)
                    }
                    className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg text-xs font-bold text-white bg-blue-600 hover:bg-blue-700"
                  >
                    <Plus className="w-3.5 h-3.5" />
                    <span>Mở thêm khung</span>
                  </button>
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
                      <div key={slot.id} className="p-3.5 bg-white hover:bg-slate-50/60">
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
                          <div className="mt-3 pt-3 border-t border-slate-100 grid grid-cols-1 sm:grid-cols-12 gap-2.5 items-end">
                            <div className="sm:col-span-6">
                              <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                                Phòng tư vấn
                              </label>
                              <input
                                type="text"
                                list="unicare-counseling-rooms-edit"
                                value={editSlotForm.room}
                                onChange={(e) =>
                                  setEditSlotForm((prev) => ({
                                    ...prev,
                                    room: e.target.value,
                                  }))
                                }
                                placeholder="Để trống nếu chưa cố định"
                                className="w-full px-2.5 py-1.5 text-xs border border-slate-300 rounded-lg"
                              />
                              <datalist id="unicare-counseling-rooms-edit">
                                {CLINIC_ROOMS.map((r) => (
                                  <option key={r} value={r} />
                                ))}
                              </datalist>
                            </div>
                            <div className="sm:col-span-3">
                              <label className="block text-[11px] font-semibold text-slate-600 mb-1">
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
                                className="w-full px-2.5 py-1.5 text-xs border border-slate-300 rounded-lg"
                              />
                            </div>
                            <div className="sm:col-span-3 flex items-center justify-end gap-1.5">
                              <button
                                type="button"
                                onClick={() => setEditingSlotId(null)}
                                disabled={isBusy}
                                className="px-2.5 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-100 rounded-lg"
                              >
                                Hủy
                              </button>
                              <button
                                type="button"
                                onClick={() => handleSaveSlot(slot)}
                                disabled={isBusy}
                                className="px-3 py-1.5 text-xs font-bold text-white bg-blue-600 hover:bg-blue-700 rounded-lg disabled:opacity-50"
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
    </div>
  );
}
