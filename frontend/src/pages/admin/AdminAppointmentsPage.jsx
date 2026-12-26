import { useState, useEffect, useCallback, useMemo } from "react";
import {
  Search,
  RefreshCw,
  RotateCcw,
  Eye,
  CalendarClock,
  XCircle,
  CalendarCheck,
  CheckCheck,
  AlertTriangle,
  Clock,
} from "lucide-react";
import { adminAppointmentApi } from "../../api/adminAppointmentApi";
import shiftService from "../../services/shiftService";
import { notificationApi } from "../../api/notificationApi";
import { ALL_30M_SLOTS } from "../../components/shifts/shiftConfig";
import { formatDay, timeLabel } from "../../utils/appointments";
import AdminAppointmentActionModal from "../../components/admin/AdminAppointmentActionModal";
import AdminStudentConsultDetailDrawer from "../../components/admin/AdminStudentConsultDetailDrawer";
import Toast from "../../components/common/Toast";
import GlassDatePicker from "../../components/common/GlassDatePicker";
import GlassSelect from "../../components/common/GlassSelect";

function isUpcomingConfirmedAppointment(item) {
  if (!item || item.status !== "CONFIRMED") return false;
  const dateStr = item.shiftDate || item.shift_date;
  const endTime = item.endTime || item.end_time || item.startTime || item.start_time;
  if (!dateStr || !endTime) return true;
  const dt = new Date(`${String(dateStr).slice(0, 10)}T${String(endTime).slice(0, 5)}:00+07:00`);
  if (Number.isNaN(dt.getTime())) return true;
  return dt.getTime() > Date.now();
}

function renderStatusBadge(status) {
  switch (status) {
    case "CONFIRMED":
      return (
        <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-blue-50 text-blue-700 border border-blue-200">
          <Clock className="w-3 h-3" />
          Đã xác nhận
        </span>
      );
    case "COMPLETED":
      return (
        <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
          <CheckCheck className="w-3 h-3" />
          Đã hoàn tất
        </span>
      );
    case "CANCELED":
      return (
        <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200">
          <XCircle className="w-3 h-3" />
          Đã hủy
        </span>
      );
    case "NO_SHOW":
      return (
        <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-50 text-amber-700 border border-amber-200">
          <AlertTriangle className="w-3 h-3" />
          Vắng mặt
        </span>
      );
    default:
      return (
        <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-medium bg-slate-100 text-slate-700">
          {status || "—"}
        </span>
      );
  }
}

const INITIAL_FILTERS = {
  keyword: "",
  doctorId: "ALL",
  facultyId: "ALL",
  date: "",
  startTime: "ALL",
  status: "ALL",
};

/**
 * Trang Giám sát Lịch hẹn & Xem Hồ sơ Tư vấn dành cho Phòng CTSV (/admin/appointments - UC-13).
 */
export default function AdminAppointmentsPage() {
  const [filters, setFilters] = useState(INITIAL_FILTERS);
  const [appointments, setAppointments] = useState([]);
  const [doctors, setDoctors] = useState([]);
  const [faculties, setFaculties] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [revision, setRevision] = useState(0);
  const [toast, setToast] = useState(null);

  const [actionModal, setActionModal] = useState({
    isOpen: false,
    mode: "cancel",
    appointment: null,
  });
  const [drawerAppointment, setDrawerAppointment] = useState(null);

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 4000);
  }, []);

  // Tải danh sách Chuyên gia tâm lý & Khoa
  useEffect(() => {
    let active = true;

    Promise.allSettled([
      shiftService.getDoctors(),
      notificationApi.getFaculties(),
    ]).then(([docRes, facRes]) => {
      if (!active) return;
      if (docRes.status === "fulfilled") {
        const rawDocs = docRes.value?.data || docRes.value || [];
        if (Array.isArray(rawDocs)) {
          setDoctors(
            rawDocs.map((d) => ({
              id: d.id,
              name: d.name || d.fullName || d.username,
            }))
          );
        }
      }
      if (facRes.status === "fulfilled") {
        setFaculties(Array.isArray(facRes.value) ? facRes.value : []);
      }
    });

    return () => {
      active = false;
    };
  }, []);

  // Tải danh sách lịch hẹn toàn trường
  useEffect(() => {
    let active = true;

    adminAppointmentApi
      .getAdminAppointments(filters)
      .then((list) => {
        if (!active) return;
        setAppointments(list);
        setError(null);
      })
      .catch((err) => {
        if (!active) return;
        if (err?.response?.status === 404) {
          // Xử lý êm khi endpoint /admin/appointments chưa được merge ở BE
          setAppointments([]);
          setError(null);
          return;
        }
        setError(
          err?.response?.data?.message ||
            err?.message ||
            "Không thể tải danh sách lịch hẹn toàn trường."
        );
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [filters, revision]);

  const reload = () => {
    setLoading(true);
    setRevision((prev) => prev + 1);
  };

  const updateFilter = (key, value) => {
    setLoading(true);
    setFilters((prev) => ({ ...prev, [key]: value }));
  };

  const handleResetFilters = () => {
    setLoading(true);
    setFilters(INITIAL_FILTERS);
  };

  const handleActionSuccess = (_updated, mode) => {
    showToast(
      mode === "reschedule"
        ? "Đã dời lịch hẹn và gửi thông báo tới Sinh viên & Chuyên gia tâm lý."
        : "Đã hủy lịch hẹn và gửi thông báo tới Sinh viên & Chuyên gia tâm lý.",
      "success"
    );
    reload();
  };

  const stats = useMemo(() => {
    const counts = { total: appointments.length, confirmed: 0, completed: 0, issue: 0 };
    appointments.forEach((a) => {
      if (a.status === "CONFIRMED") counts.confirmed += 1;
      else if (a.status === "COMPLETED") counts.completed += 1;
      else if (a.status === "CANCELED" || a.status === "NO_SHOW") counts.issue += 1;
    });
    return counts;
  }, [appointments]);

  return (
    <div className="w-full max-w-[1440px] mx-auto space-y-5">
      <Toast toast={toast} onClose={() => setToast(null)} />

      {/* HEADER */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-xl sm:text-2xl font-bold text-slate-900 tracking-tight">
            Quản lý & Điều phối Lịch hẹn Toàn trường
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Giám sát lịch tư vấn tâm lý, hủy/dời lịch thay khi cần thiết và xem chi tiết hồ sơ sinh viên (Phòng CTSV).
          </p>
        </div>

        <button
          type="button"
          onClick={reload}
          disabled={loading}
          className="self-start sm:self-auto inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-slate-700 bg-white border border-slate-200 hover:bg-slate-50 rounded-lg shadow-xs disabled:opacity-50"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${loading ? "animate-spin text-blue-600" : ""}`} />
          <span>Làm mới</span>
        </button>
      </div>

      {/* 4 THẺ TỔNG HỢP NHANH */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="rounded-2xl border border-slate-200/90 border-t-[3px] border-t-blue-500 bg-gradient-to-br from-white via-white to-blue-50/70 p-4 shadow-card hover:-translate-y-0.5 hover:shadow-md transition-all duration-200 flex items-center justify-between gap-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Tổng lịch hẹn
            </p>
            <p className="text-2xl font-bold text-slate-900 mt-1 tabular-nums">{stats.total}</p>
          </div>
          <div className="w-10 h-10 rounded-xl bg-blue-100/80 text-blue-600 flex items-center justify-center shrink-0">
            <CalendarCheck className="w-5 h-5" />
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200/90 border-t-[3px] border-t-indigo-500 bg-gradient-to-br from-white via-white to-indigo-50/70 p-4 shadow-card hover:-translate-y-0.5 hover:shadow-md transition-all duration-200 flex items-center justify-between gap-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Đã xác nhận
            </p>
            <p className="text-2xl font-bold text-indigo-600 mt-1 tabular-nums">{stats.confirmed}</p>
          </div>
          <div className="w-10 h-10 rounded-xl bg-indigo-100/80 text-indigo-600 flex items-center justify-center shrink-0">
            <CalendarClock className="w-5 h-5" />
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200/90 border-t-[3px] border-t-emerald-500 bg-gradient-to-br from-white via-white to-emerald-50/70 p-4 shadow-card hover:-translate-y-0.5 hover:shadow-md transition-all duration-200 flex items-center justify-between gap-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Đã hoàn tất
            </p>
            <p className="text-2xl font-bold text-emerald-600 mt-1 tabular-nums">{stats.completed}</p>
          </div>
          <div className="w-10 h-10 rounded-xl bg-emerald-100/80 text-emerald-600 flex items-center justify-center shrink-0">
            <CheckCheck className="w-5 h-5" />
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200/90 border-t-[3px] border-t-rose-500 bg-gradient-to-br from-white via-white to-rose-50/70 p-4 shadow-card hover:-translate-y-0.5 hover:shadow-md transition-all duration-200 flex items-center justify-between gap-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Đã hủy / Vắng mặt
            </p>
            <p className="text-2xl font-bold text-rose-600 mt-1 tabular-nums">{stats.issue}</p>
          </div>
          <div className="w-10 h-10 rounded-xl bg-rose-100/80 text-rose-600 flex items-center justify-center shrink-0">
            <AlertTriangle className="w-5 h-5" />
          </div>
        </div>
      </div>

      {/* THANH BỘ LỌC 6 TRƯỜNG */}
      <div className="bg-white rounded-2xl border border-slate-200/90 p-4 shadow-card space-y-3">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-2.5">
          {/* 1. Keyword */}
          <div className="relative lg:col-span-2">
            <Search className="w-3.5 h-3.5 text-slate-400 absolute left-2.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={filters.keyword}
              onChange={(e) => updateFilter("keyword", e.target.value)}
              placeholder="Tìm MSSV, Họ tên SV, Mã lịch..."
              className="w-full pl-8 pr-3 py-1.5 text-xs sm:text-sm border border-slate-200 rounded-lg focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
            />
          </div>

          {/* 2. Chuyên gia tâm lý */}
          <GlassSelect
            aria-label="Lọc theo Chuyên gia tâm lý"
            value={filters.doctorId}
            onChange={(e) => updateFilter("doctorId", e.target.value)}
            className="w-full h-9 min-h-[36px] text-xs sm:text-sm"
          >
            <option value="ALL">Tất cả Chuyên gia</option>
            {doctors.map((d) => (
              <option key={d.id} value={d.id}>
                {d.name}
              </option>
            ))}
          </GlassSelect>

          {/* 3. Khoa */}
          <GlassSelect
            aria-label="Lọc theo Khoa"
            value={filters.facultyId}
            onChange={(e) => updateFilter("facultyId", e.target.value)}
            className="w-full h-9 min-h-[36px] text-xs sm:text-sm"
          >
            <option value="ALL">Tất cả Khoa</option>
            {faculties.map((f) => (
              <option key={f.id} value={f.id}>
                {f.name || f.facultyName}
              </option>
            ))}
          </GlassSelect>

          {/* 4. Ngày */}
          <GlassDatePicker
            aria-label="Lọc theo Ngày"
            value={filters.date}
            onChange={(e) => updateFilter("date", e.target.value)}
            className="w-full h-9 min-h-[36px] text-xs sm:text-sm"
          />

          {/* 5. Khung giờ 30p */}
          <GlassSelect
            aria-label="Lọc theo Khung giờ 30 phút"
            value={filters.startTime}
            onChange={(e) => updateFilter("startTime", e.target.value)}
            className="w-full h-9 min-h-[36px] text-xs sm:text-sm"
          >
            <option value="ALL">Tất cả Khung 30p</option>
            {ALL_30M_SLOTS.map((slot) => (
              <option key={slot.key} value={slot.startTime}>
                {slot.label}
              </option>
            ))}
          </GlassSelect>
        </div>

        {/* 6. Trạng thái & Reset */}
        <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-100">
          <div className="flex flex-wrap items-center gap-1.5">
            {[
              { id: "ALL", label: "Tất cả" },
              { id: "CONFIRMED", label: "Đã xác nhận" },
              { id: "COMPLETED", label: "Đã hoàn tất" },
              { id: "CANCELED", label: "Đã hủy" },
              { id: "NO_SHOW", label: "Vắng mặt" },
            ].map((tab) => (
              <button
                key={tab.id}
                type="button"
                onClick={() => updateFilter("status", tab.id)}
                className={`h-8 px-3 rounded-lg text-xs font-medium transition-colors ${
                  filters.status === tab.id
                    ? "bg-blue-600 text-white font-semibold shadow-sm"
                    : "bg-slate-50 text-slate-600 hover:bg-slate-100"
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>

          <button
            type="button"
            onClick={handleResetFilters}
            className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-semibold text-slate-600 hover:bg-slate-100 rounded-lg"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            <span>Đặt lại bộ lọc</span>
          </button>
        </div>
      </div>

      {/* BẢNG DANH SÁCH LỊCH HẸN */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
        {loading ? (
          <div className="p-14 text-center text-xs text-slate-500">
            Đang tải danh sách lịch hẹn...
          </div>
        ) : error ? (
          <div className="p-10 text-center space-y-2 text-xs">
            <AlertTriangle className="w-8 h-8 mx-auto text-rose-500" />
            <p className="font-semibold text-rose-700">{error}</p>
            <button
              type="button"
              onClick={reload}
              className="px-3 py-1.5 bg-slate-100 hover:bg-slate-200 rounded-lg font-semibold text-slate-700"
            >
              Thử lại
            </button>
          </div>
        ) : appointments.length === 0 ? (
          <div className="p-14 text-center text-slate-400 space-y-2">
            <CalendarCheck className="w-9 h-9 mx-auto text-slate-300" />
            <p className="text-sm font-semibold text-slate-600">
              Chưa có lịch hẹn nào phù hợp
            </p>
            <p className="text-xs text-slate-400">
              Thử thay đổi bộ lọc hoặc kiểm tra lại sau khi có sinh viên đặt lịch tư vấn.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-sm">
              <thead>
                <tr className="bg-[#F1F5F9] border-b border-slate-200 text-xs font-bold uppercase tracking-wider text-slate-500">
                  <th className="px-4 py-3">Mã lịch</th>
                  <th className="px-4 py-3">Sinh viên</th>
                  <th className="px-4 py-3">Khoa / Lớp</th>
                  <th className="px-4 py-3">Chuyên gia tâm lý</th>
                  <th className="px-4 py-3">Thời gian</th>
                  <th className="px-4 py-3">Trạng thái</th>
                  <th className="px-4 py-3 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {appointments.map((item) => {
                  const canAdjust = isUpcomingConfirmedAppointment(item);
                  return (
                    <tr key={item.id} className="hover:bg-slate-50/70 transition-colors">
                      <td className="px-4 py-3.5 font-mono text-xs font-bold text-blue-700 whitespace-nowrap tabular-nums">
                        {item.appointmentCode || `#${item.id}`}
                      </td>
                      <td className="px-4 py-3.5">
                        <div className="flex items-center gap-1.5 flex-wrap">
                          <span className="text-sm font-semibold text-slate-900">
                            {item.studentName || "Sinh viên"}
                          </span>
                          {Boolean(item?.hasRiskFlag) && (
                            <span
                              className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-rose-50 text-rose-700 border border-rose-200 shrink-0"
                              title={
                                Array.isArray(item?.latestRiskFlags) &&
                                item.latestRiskFlags.length > 0
                                  ? item.latestRiskFlags.join(" • ")
                                  : "Sinh viên có dấu hiệu rủi ro cần ưu tiên theo dõi"
                              }
                            >
                              <AlertTriangle className="w-3 h-3 shrink-0" />
                              <span>Cảnh báo rủi ro</span>
                            </span>
                          )}
                        </div>
                        <div className="font-mono text-xs text-slate-500 tabular-nums mt-0.5">
                          {item.studentCode || "—"}
                        </div>
                      </td>
                      <td className="px-4 py-3.5 text-slate-700">
                        <div className="text-sm">{item.facultyName || "—"}</div>
                        {item.className && (
                          <div className="text-xs text-slate-500 mt-0.5">
                            {item.className}
                          </div>
                        )}
                      </td>
                      <td className="px-4 py-3.5 text-sm font-medium text-slate-800">
                        {item.doctorName || "Chuyên gia tâm lý"}
                      </td>
                      <td className="px-4 py-3.5 whitespace-nowrap tabular-nums">
                        <div className="text-sm font-semibold text-slate-800">
                          {formatDay(item.shiftDate || item.shift_date)}
                        </div>
                        <div className="text-xs text-slate-500 mt-0.5">
                          {timeLabel(item.startTime || item.start_time)} –{" "}
                          {timeLabel(item.endTime || item.end_time)}
                        </div>
                      </td>
                      <td className="px-4 py-3 whitespace-nowrap">
                        {renderStatusBadge(item.status)}
                      </td>
                      <td className="px-4 py-3 text-right whitespace-nowrap">
                        <div className="inline-flex items-center justify-end gap-1.5">
                          {canAdjust && (
                            <>
                              <button
                                type="button"
                                onClick={() =>
                                  setActionModal({
                                    isOpen: true,
                                    mode: "reschedule",
                                    appointment: item,
                                  })
                                }
                                className="inline-flex items-center gap-1 px-2.5 py-1.5 font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 rounded-lg"
                              >
                                <CalendarClock className="w-3.5 h-3.5" />
                                <span>Dời lịch thay</span>
                              </button>
                              <button
                                type="button"
                                onClick={() =>
                                  setActionModal({
                                    isOpen: true,
                                    mode: "cancel",
                                    appointment: item,
                                  })
                                }
                                className="inline-flex items-center gap-1 px-2.5 py-1.5 font-semibold text-rose-700 bg-rose-50 hover:bg-rose-100 border border-rose-200 rounded-lg"
                              >
                                <XCircle className="w-3.5 h-3.5" />
                                <span>Hủy lịch thay</span>
                              </button>
                            </>
                          )}
                          <button
                            type="button"
                            onClick={() => setDrawerAppointment(item)}
                            className="inline-flex items-center gap-1 px-2.5 py-1.5 text-xs font-semibold text-slate-700 bg-white border border-slate-200 hover:border-blue-300 hover:bg-blue-50/70 hover:text-blue-700 rounded-lg transition-all duration-200"
                          >
                            <Eye className="w-3.5 h-3.5" />
                            <span>Xem hồ sơ SV</span>
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* MODAL HỦY / DỜI LỊCH THAY */}
      <AdminAppointmentActionModal
        isOpen={actionModal.isOpen}
        mode={actionModal.mode}
        appointment={actionModal.appointment}
        onClose={() =>
          setActionModal({ isOpen: false, mode: "cancel", appointment: null })
        }
        onSuccess={handleActionSuccess}
      />

      {/* DRAWER HỒ SƠ TƯ VẤN & TÂM LÝ SINH VIÊN */}
      <AdminStudentConsultDetailDrawer
        isOpen={Boolean(drawerAppointment)}
        appointment={drawerAppointment}
        onClose={() => setDrawerAppointment(null)}
      />
    </div>
  );
}
