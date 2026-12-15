import { useState, useEffect } from "react";
import { createPortal } from "react-dom";
import {
  AlertTriangle,
  Calendar,
  Clock,
  MapPin,
  RefreshCw,
  User,
  X,
  AlertCircle,
} from "lucide-react";
import SlotPicker from "../appointments/SlotPicker";
import { adminAppointmentApi } from "../../api/adminAppointmentApi";
import {
  formatDay,
  serviceLabel,
  timeLabel,
  todayInVietnam,
} from "../../utils/appointments";

/**
 * Modal Hủy lịch thay / Dời lịch thay dành cho Phòng CTSV (UC-13.B).
 */
export default function AdminAppointmentActionModal(props) {
  if (!props.isOpen || !props.appointment) return null;
  return <AdminAppointmentActionModalContent {...props} />;
}

function AdminAppointmentActionModalContent({
  mode = "cancel", // "cancel" | "reschedule"
  appointment,
  onClose,
  onSuccess,
}) {
  const isReschedule = mode === "reschedule";

  const [selectedDate, setSelectedDate] = useState(() => todayInVietnam());
  const [shifts, setShifts] = useState([]);
  const [loadingShifts, setLoadingShifts] = useState(() => isReschedule);
  const [selectedShiftId, setSelectedShiftId] = useState("");
  const [reloadKey, setReloadKey] = useState(0);

  const [reason, setReason] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!isReschedule) return undefined;
    let active = true;

    adminAppointmentApi
      .getAvailableShifts({ date: selectedDate })
      .then((available) => {
        if (!active) return;
        const normalized = available.map((s) => ({
          ...s,
          id: s.id,
          startTime: s.startTime || s.start_time,
          endTime: s.endTime || s.end_time,
          shiftDate: s.shiftDate || s.shift_date,
          room: s.room || "Phòng tư vấn tâm lý",
          availableSlots:
            s.availableSlots !== undefined
              ? s.availableSlots
              : Math.max(
                  0,
                  (s.maxSlots || s.max_slots || 1) -
                    (s.bookedSlots || s.booked_slots || 0)
                ),
          maxSlots: s.maxSlots || s.max_slots || 1,
          bookedSlots: s.bookedSlots || s.booked_slots || 0,
          status: s.status || "OPEN",
          doctorName: s.doctorName || s.doctor_name,
        }));
        setShifts(normalized);
      })
      .catch((err) => {
        if (active) {
          setShifts([]);
          setError(
            err?.response?.data?.message ||
              err?.message ||
              "Không thể tải danh sách khung giờ tư vấn trống."
          );
        }
      })
      .finally(() => {
        if (active) setLoadingShifts(false);
      });

    return () => {
      active = false;
    };
  }, [isReschedule, selectedDate, reloadKey]);

  const handleDateChange = (e) => {
    setSelectedDate(e.target.value);
    setSelectedShiftId("");
    setLoadingShifts(true);
    setError("");
  };

  const handleReloadShifts = () => {
    setLoadingShifts(true);
    setError("");
    setReloadKey((prev) => prev + 1);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (submitting) return;

    if (isReschedule && !selectedShiftId) {
      setError("Vui lòng chọn khung giờ tư vấn mới.");
      return;
    }

    const trimmed = reason.trim();
    if (!trimmed) {
      setError(
        isReschedule
          ? "Vui lòng nhập lý do dời lịch hẹn."
          : "Vui lòng nhập lý do hủy lịch hẹn."
      );
      return;
    }
    if (trimmed.length > 500) {
      setError("Lý do không được vượt quá 500 ký tự.");
      return;
    }

    try {
      setSubmitting(true);
      setError("");
      const updated = isReschedule
        ? await adminAppointmentApi.rescheduleAppointment(
            appointment.id,
            selectedShiftId,
            trimmed
          )
        : await adminAppointmentApi.cancelAppointment(appointment.id, trimmed);
      onSuccess?.(updated, mode);
      onClose();
    } catch (err) {
      setError(
        err?.response?.data?.message ||
          err?.message ||
          (isReschedule
            ? "Không thể dời lịch hẹn. Vui lòng thử lại."
            : "Không thể hủy lịch hẹn. Vui lòng thử lại.")
      );
    } finally {
      setSubmitting(false);
    }
  };

  const studentName = appointment.studentName || "Sinh viên";
  const studentCode = appointment.studentCode || "";
  const appointmentCode = appointment.appointmentCode || `#${appointment.id}`;
  const shiftDate = appointment.shiftDate || appointment.shift_date;
  const startTime = appointment.startTime || appointment.start_time;
  const endTime = appointment.endTime || appointment.end_time;
  const room = appointment.room || "Phòng tư vấn tâm lý";
  const shiftType = appointment.shiftType || appointment.shift_type || "TU_VAN_TAM_LY";

  return createPortal(
    <div
      className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="admin-appt-action-title"
    >
      <div className="bg-white rounded-2xl shadow-xl border border-slate-200/80 max-w-xl w-full max-h-[92vh] flex flex-col overflow-hidden">
        {/* HEADER */}
        <div
          className={`px-5 py-4 border-b border-slate-100 flex items-center justify-between ${
            isReschedule ? "bg-blue-50/50" : "bg-rose-50/50"
          }`}
        >
          <div className="flex items-center gap-3">
            <div
              className={`w-10 h-10 rounded-xl flex items-center justify-center shrink-0 ${
                isReschedule
                  ? "bg-blue-100 text-blue-700"
                  : "bg-rose-100 text-rose-600"
              }`}
            >
              {isReschedule ? (
                <Calendar className="w-5 h-5" />
              ) : (
                <AlertTriangle className="w-5 h-5" />
              )}
            </div>
            <div>
              <h2
                id="admin-appt-action-title"
                className="text-base font-bold text-slate-800"
              >
                {isReschedule
                  ? "Dời Lịch Tư Vấn (Phòng CTSV)"
                  : "Hủy Lịch Tư Vấn (Phòng CTSV)"}
              </h2>
              <p className="text-xs text-slate-500">
                Hệ thống sẽ tự động thông báo tới cả Sinh viên và Chuyên gia tâm lý
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="p-1.5 text-slate-400 hover:text-slate-600 hover:bg-slate-100 rounded-lg"
            aria-label="Đóng"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* BODY */}
        <form onSubmit={handleSubmit} className="p-5 space-y-4 overflow-y-auto flex-1 text-xs">
          {/* Tóm tắt lịch hẹn */}
          <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-200/80 space-y-2">
            <div className="flex items-center justify-between border-b border-slate-200/60 pb-1.5">
              <span className="font-semibold text-slate-500 uppercase tracking-wider text-[11px]">
                Lịch hẹn hiện tại
              </span>
              <span className="font-mono font-bold text-blue-700">{appointmentCode}</span>
            </div>
            <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-slate-700">
              <span className="flex items-center gap-1 font-semibold">
                <User className="w-3.5 h-3.5 text-slate-400" />
                {studentName} {studentCode ? `(${studentCode})` : ""}
              </span>
              {appointment.doctorName && (
                <span className="text-slate-600">
                  Chuyên gia: <strong>{appointment.doctorName}</strong>
                </span>
              )}
            </div>
            <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-slate-600">
              <span className="flex items-center gap-1">
                <Clock className="w-3.5 h-3.5 text-slate-400" />
                {formatDay(shiftDate)} · {timeLabel(startTime)} – {timeLabel(endTime)}
              </span>
              <span className="flex items-center gap-1">
                <MapPin className="w-3.5 h-3.5 text-slate-400" />
                {room}
              </span>
              <span className="px-2 py-0.5 bg-purple-50 text-purple-700 border border-purple-200 rounded font-medium text-[11px] ml-auto">
                {serviceLabel(shiftType)}
              </span>
            </div>
          </div>

          {/* Chọn ngày & khung giờ mới khi Dời lịch */}
          {isReschedule && (
            <div className="space-y-3">
              <div>
                <label
                  htmlFor="admin-reschedule-date"
                  className="block font-bold text-slate-700 uppercase tracking-wider mb-1.5"
                >
                  Ngày tư vấn mới <span className="text-red-500">*</span>
                </label>
                <div className="flex gap-2">
                  <input
                    id="admin-reschedule-date"
                    type="date"
                    min={todayInVietnam()}
                    value={selectedDate}
                    onChange={handleDateChange}
                    disabled={submitting}
                    className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                  />
                  <button
                    type="button"
                    onClick={handleReloadShifts}
                    disabled={loadingShifts || submitting}
                    className="px-3 py-2 font-semibold text-slate-600 bg-slate-100 hover:bg-slate-200 rounded-lg inline-flex items-center gap-1 shrink-0"
                  >
                    <RefreshCw
                      className={`w-3.5 h-3.5 ${loadingShifts ? "animate-spin" : ""}`}
                    />
                    <span>Làm mới</span>
                  </button>
                </div>
              </div>

              <div className="p-3 bg-slate-50 rounded-xl border border-slate-200">
                {loadingShifts ? (
                  <div className="py-6 text-center text-slate-500">
                    Đang tải các khung giờ 30 phút còn trống...
                  </div>
                ) : (
                  <SlotPicker
                    slots={shifts}
                    value={selectedShiftId}
                    onChange={(slot) => {
                      setSelectedShiftId(slot?.id ?? "");
                      if (error) setError("");
                    }}
                    excludedAppointmentId={appointment.id}
                    excludedShiftId={appointment.shiftId || appointment.shift_id}
                    disabled={submitting}
                    showDoctor={true}
                    label={`Khung giờ tư vấn ngày ${formatDay(selectedDate)} (30 phút)`}
                  />
                )}
              </div>
            </div>
          )}

          {/* Lý do bắt buộc */}
          <div className="space-y-1.5">
            <div className="flex items-center justify-between">
              <label
                htmlFor="admin-action-reason"
                className="font-bold text-slate-700 uppercase tracking-wider"
              >
                {isReschedule ? "Lý do dời lịch thay" : "Lý do hủy lịch thay"}{" "}
                <span className="text-red-500">*</span>
              </label>
              <span className="text-slate-400">{reason.length}/500</span>
            </div>
            <textarea
              id="admin-action-reason"
              rows={3}
              maxLength={500}
              value={reason}
              disabled={submitting}
              onChange={(e) => {
                setReason(e.target.value);
                if (error) setError("");
              }}
              placeholder="Nhập rõ lý do điều phối từ Phòng CTSV..."
              className="w-full p-3 text-sm border border-slate-300 rounded-xl focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
            />
          </div>

          {error && (
            <div className="p-3 bg-rose-50 border border-rose-200 rounded-xl text-rose-700 flex items-start gap-2 font-medium">
              <AlertCircle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          {/* FOOTER */}
          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2.5">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-4 py-2 font-semibold text-slate-600 hover:bg-slate-100 rounded-lg"
            >
              Đóng
            </button>
            <button
              type="submit"
              disabled={submitting || (isReschedule && !selectedShiftId)}
              className={`px-4 py-2 font-bold text-white rounded-lg disabled:opacity-50 shadow-xs ${
                isReschedule
                  ? "bg-blue-600 hover:bg-blue-700"
                  : "bg-rose-600 hover:bg-rose-700"
              }`}
            >
              {submitting
                ? "Đang xử lý..."
                : isReschedule
                ? "Xác nhận dời lịch"
                : "Xác nhận hủy lịch"}
            </button>
          </div>
        </form>
      </div>
    </div>,
    document.body
  );
}
