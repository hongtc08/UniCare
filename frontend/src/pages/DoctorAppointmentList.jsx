import { useState, useEffect, useMemo, useCallback } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import {
  ChevronLeft,
  ChevronRight,
  Search,
  Filter,
  CheckCircle2,
  XCircle,
  AlertTriangle,
  FileText,
  ChevronRight as ChevronRightIcon,
  Play,
  RotateCcw,
  User,
  Activity,
  CheckCheck,
  Stethoscope,
  Info,
  ExternalLink,
  ShieldAlert,
  UserCheck,
  RefreshCw,
  Lock,
  Clock3,
} from "lucide-react";
import { bmiPosition, formatMeasurement, measurementNumber } from "../utils/health-profile/measurements";
import { doctorAppointmentApi } from "../api/doctorAppointmentApi";
import { formatDay, serviceLabel, timeLabel, todayInVietnam } from "../utils/appointments";
import { getCheckupEditLockState } from "../utils/checkupLock";
import DoctorCancelModal from "../components/doctor/DoctorCancelModal";
import DoctorRescheduleModal from "../components/doctor/DoctorRescheduleModal";
import StudentFullProfileModal from "../components/doctor/StudentFullProfileModal";
import Toast from "../components/common/Toast";
import GlassDatePicker from "../components/common/GlassDatePicker";
import { useAuth } from "../hooks/useAuth";

export default function DoctorAppointmentList() {
  const navigate = useNavigate();
  const location = useLocation();
  const { user } = useAuth();
  const doctorDisplayName = user?.fullName || "Chuyên gia tâm lý";

  // Bộ lọc
  const [filterDate, setFilterDate] = useState(() => todayInVietnam());
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [serviceFilter, setServiceFilter] = useState("ALL");
  const [searchQuery, setSearchQuery] = useState("");

  // Dữ liệu danh sách ca khám
  const [appointments, setAppointments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [selectedId, setSelectedId] = useState(null);
  const [revision, setRevision] = useState(0);

  // Dữ liệu chi tiết hồ sơ sức khỏe & thông tin cá nhân bổ trợ cho SV đang chọn (Lazy loading)
  const [studentDetails, setStudentDetails] = useState({
    studentId: null,
    personalInfo: null,
    healthProfile: null,
    loadingExtra: false,
  });

  // Modals
  const [cancelModalOpen, setCancelModalOpen] = useState(false);
  const [rescheduleModalOpen, setRescheduleModalOpen] = useState(false);
  const [profileModalOpen, setProfileModalOpen] = useState(false);

  // Toast
  const [toast, setToast] = useState(() => location.state?.notice ? { message: location.state.notice, type: "info" } : null);

  useEffect(() => {
    if (!location.state?.notice) return;
    const rest = { ...location.state };
    delete rest.notice;
    navigate(location.pathname, { replace: true, state: rest });
  }, [location.pathname, location.state, navigate]);

  useEffect(() => {
    if (!toast) return;
    const timer = setTimeout(() => setToast(null), 5000);
    return () => clearTimeout(timer);
  }, [toast]);

  const showToast = (message, type = "success") => {
    setToast({ message, type });
  };

  const reloadAppointments = useCallback(() => {
    setLoading(true);
    setError(null);
    setRevision((prev) => prev + 1);
  }, []);

  // Điều hướng ngày
  const handlePrevDay = () => {
    const d = new Date(filterDate);
    d.setDate(d.getDate() - 1);
    setFilterDate(d.toISOString().slice(0, 10));
  };

  const handleNextDay = () => {
    const d = new Date(filterDate);
    d.setDate(d.getDate() + 1);
    setFilterDate(d.toISOString().slice(0, 10));
  };

  const handleToday = () => {
    setFilterDate(todayInVietnam());
  };

  const handleResetFilters = () => {
    setStatusFilter("ALL");
    setServiceFilter("ALL");
    setSearchQuery("");
  };

  // Tải danh sách lịch hẹn khi bộ lọc hoặc revision thay đổi
  useEffect(() => {
    let active = true;

    doctorAppointmentApi
      .getDoctorAppointments({
        date: filterDate,
        shiftType: serviceFilter !== "ALL" ? serviceFilter : undefined,
        status: statusFilter !== "ALL" ? statusFilter : undefined,
        keyword: searchQuery.trim() || undefined,
      })
      .then((data) => {
        if (!active) return;
        setAppointments(data);
        setError(null);
        setSelectedId((current) => {
          if (data.length > 0) {
            if (!current || !data.some((item) => item.id === current)) {
              return data[0].id;
            }
            return current;
          }
          return null;
        });
      })
      .catch((cause) => {
        if (active) {
          setError(
            cause?.response?.data?.message ||
              cause?.message ||
              "Không thể tải danh sách lịch tư vấn. Vui lòng kiểm tra kết nối mạng."
          );
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [filterDate, statusFilter, serviceFilter, searchQuery, revision]);

  // Lịch hẹn đang chọn ở cột phải
  const selectedAppointment = useMemo(() => {
    const found = appointments.find((a) => a.id === selectedId);
    if (!found) return null;

    // Hợp nhất dữ liệu chi tiết nếu có
    const extraPersonal = studentDetails.personalInfo;
    const extraHealth = studentDetails.healthProfile;

    return {
      ...found,
      gender: extraPersonal?.gender || found.gender || "Chưa có",
      dateOfBirth: extraPersonal?.dateOfBirth || found.dateOfBirth || found.date_of_birth,
      studentPhone:
        extraPersonal?.phoneNumber || found.studentPhone || found.phone_number || "Chưa có",
      classCode: extraPersonal?.classCode || found.classCode || found.class_code || "Chưa có",
      facultyName:
        extraPersonal?.facultyName || found.facultyName || found.faculty_name || "Chưa có",
      health_records: {
        ...(found.health_records || {}),
        blood_type:
          extraHealth?.bloodType ||
          found.health_records?.blood_type ||
          found.health_records?.bloodType ||
          "Chưa cập nhật",
        height:
          extraHealth?.height ||
          found.health_records?.height ||
          "Chưa đo",
        weight:
          extraHealth?.weight ||
          found.health_records?.weight ||
          "Chưa đo",
        bmi:
          extraHealth?.bmi ||
          found.health_records?.bmi ||
          "--",
        bmi_classification:
          extraHealth?.bmiClassification ||
          found.health_records?.bmi_classification ||
          found.health_records?.bmiClassification ||
          "Chưa phân loại",
        allergies:
          extraHealth?.allergies ||
          found.health_records?.allergies ||
          "Không ghi nhận",
        underlying_diseases:
          extraHealth?.underlyingDiseases ||
          found.health_records?.underlying_diseases ||
          found.health_records?.underlyingDiseases ||
          "Không ghi nhận",
        updated_at:
          extraHealth?.updatedAt ||
          found.health_records?.updated_at ||
          "Mới nhất",
      },
    };
  }, [appointments, selectedId, studentDetails]);

  // Fetch thêm hồ sơ sức khỏe & thông tin cá nhân khi sinh viên thay đổi (Lazy Loading)
  useEffect(() => {
    let active = true;
    const currentAppt = appointments.find((a) => a.id === selectedId);
    const targetStudentId = currentAppt?.studentId || currentAppt?.student_id;

    if (!selectedId || !targetStudentId) {
      return () => {
        active = false;
      };
    }

    Promise.allSettled([
      doctorAppointmentApi.getStudentPersonalInfo(targetStudentId),
      doctorAppointmentApi.getStudentHealthProfile(targetStudentId),
    ]).then(([personalRes, healthRes]) => {
      if (!active) return;
      setStudentDetails({
        studentId: targetStudentId,
        personalInfo: personalRes.status === "fulfilled" ? personalRes.value : null,
        healthProfile: healthRes.status === "fulfilled" ? healthRes.value : null,
        loadingExtra: false,
      });
    });

    return () => {
      active = false;
    };
  }, [selectedId, appointments]);

  // Thống kê 4 thẻ trên cùng theo 4 trạng thái DB
  const counts = useMemo(() => {
    let total = appointments.length;
    let confirmed = 0;
    let completed = 0;
    let canceled = 0;
    let noShow = 0;

    appointments.forEach((item) => {
      const st = item.status;
      if (st === "CONFIRMED") confirmed++;
      else if (st === "COMPLETED") completed++;
      else if (st === "CANCELED") canceled++;
      else if (st === "NO_SHOW") noShow++;
    });

    return { total, confirmed, completed, canceled, noShow };
  }, [appointments]);

  // Xử lý hủy lịch thành công: Gọi lại API GET để cập nhật lại danh sách & thống kê
  const handleCancelSuccess = (updated) => {
    const code = updated?.appointmentCode || updated?.appointment_code || `#${selectedId}`;
    showToast(`Đã hủy lịch hẹn ca ${code} thành công.`, "success");
    reloadAppointments();
  };

  // Xử lý dời lịch thành công: Gọi lại API GET để cập nhật lại danh sách & thống kê
  const handleRescheduleSuccess = (updated) => {
    const code = updated?.appointmentCode || updated?.appointment_code || `#${selectedId}`;
    const newDate = updated?.shiftDate || updated?.shift_date;
    showToast(
      `Đã dời lịch ca ${code}${newDate ? ` sang ngày ${formatDay(newDate)}` : ""} thành công.`,
      "success"
    );
    reloadAppointments();
  };

  // Trạng thái quá hạn cập nhật phiếu khám cho lịch hẹn đang chọn
  const selectedLockState = useMemo(
    () => getCheckupEditLockState(selectedAppointment),
    [selectedAppointment]
  );
  const isSelectedExpiredLocked =
    selectedAppointment?.status === "CONFIRMED" && selectedLockState.isExpired;

  // Bắt đầu khám bệnh: Điều hướng sang /doctor/checkups/new?appointmentId={id}
  const handleStartExamination = () => {
    if (!selectedAppointment) return;
    navigate(`/doctor/checkups/new?appointmentId=${selectedAppointment.id}`, { state: { from: "/medical-list" } });
  };

  // Helper render badge trạng thái chuẩn màu UniCare
  const renderStatusBadge = (status) => {
    switch (status) {
      case "CONFIRMED":
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200/80 whitespace-nowrap">
            <span className="w-1.5 h-1.5 rounded-full bg-blue-600"></span>
            Đã xác nhận
          </span>
        );
      case "COMPLETED":
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200/80 whitespace-nowrap">
            <CheckCheck className="w-3.5 h-3.5" />
            Đã hoàn thành
          </span>
        );
      case "CANCELED":
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold bg-rose-50 text-rose-700 border border-rose-200/80 whitespace-nowrap">
            <XCircle className="w-3.5 h-3.5" />
            Đã hủy
          </span>
        );
      case "NO_SHOW":
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold bg-amber-50 text-amber-700 border border-amber-200/80 whitespace-nowrap">
            <AlertTriangle className="w-3.5 h-3.5" />
            Vắng mặt
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center px-2.5 py-1 rounded-full text-xs font-medium bg-slate-100 text-slate-700 whitespace-nowrap">
            {status}
          </span>
        );
    }
  };

  const statusTextMap = {
    CONFIRMED: "Đã xác nhận",
    COMPLETED: "Đã hoàn thành",
    CANCELED: "Đã hủy",
    NO_SHOW: "Vắng mặt",
  };

  const formatHealthUpdatedAt = (val) => {
    if (!val || val === "Mới nhất") return "Mới nhất";
    if (/^\d{4}-\d{2}-\d{2}/.test(String(val))) {
      return formatDay(String(val).slice(0, 10));
    }
    return val;
  };

  // Helper phân loại Ca Sáng / Ca Chiều theo giờ bắt đầu (< 12h là Ca Sáng)
  const isMorningShift = (startTime) => {
    if (!startTime) return false;
    const hour = parseInt(String(startTime).slice(0, 2), 10);
    return !Number.isNaN(hour) && hour < 12;
  };

  // Initials generator
  const getInitials = (name) => {
    if (!name) return "SV";
    return name
      .split(" ")
      .filter(Boolean)
      .slice(-2)
      .map((p) => p[0])
      .join("")
      .toUpperCase();
  };

  return (
    <div className="w-full max-w-[1440px] mx-auto space-y-5">
      {/* Toast thông báo */}
      {toast && (
        <Toast
          toast={toast}
          onClose={() => setToast(null)}
        />
      )}

      {/* 1. HEADER CHÍNH - Đồng bộ Phương án B */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 tracking-tight">
            Lịch tư vấn hôm nay
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5 tabular-nums">
            {formatDay(filterDate)} · Phòng Tư vấn Tâm lý Học đường UniCare
          </p>
        </div>

        {/* Nút làm mới danh sách */}
        <div className="flex items-center gap-2 self-start sm:self-auto">
          <button
            type="button"
            onClick={reloadAppointments}
            disabled={loading}
            className="h-10 px-3.5 text-slate-700 bg-white hover:bg-slate-50 rounded-xl border border-slate-200/90 shadow-xs transition-colors shrink-0 flex items-center gap-1.5 text-xs font-semibold disabled:opacity-50"
            title="Tải lại dữ liệu từ máy chủ"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? "animate-spin text-blue-600" : ""}`} />
            <span>Làm mới</span>
          </button>
        </div>
      </div>

      {/* 2. THANH BỘ LỌC (Filter Bar — sát Page Header, đã bỏ 4 thẻ KPI) */}
      <div className="bg-white rounded-xl border border-slate-200/90 p-3.5 shadow-card space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2.5">
          {/* Cụm Điều hướng Ngày */}
          <div className="flex items-center gap-2">
            <div className="inline-flex items-center rounded-lg border border-slate-200 bg-slate-50 p-0.5">
              <button
                type="button"
                onClick={handlePrevDay}
                className="p-1.5 rounded-md text-slate-600 hover:text-slate-900 hover:bg-white transition-colors"
                title="Ngày trước"
              >
                <ChevronLeft className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={handleToday}
                className="px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-white rounded-md transition-colors"
              >
                Hôm nay
              </button>
              <button
                type="button"
                onClick={handleNextDay}
                className="p-1.5 rounded-md text-slate-600 hover:text-slate-900 hover:bg-white transition-colors"
                title="Ngày sau"
              >
                <ChevronRight className="w-4 h-4" />
              </button>
            </div>

            <GlassDatePicker
              aria-label="Chọn ngày lọc lịch tư vấn"
              value={filterDate}
              onChange={(e) => setFilterDate(e.target.value)}
              className="h-9 min-h-[36px] min-w-[155px] text-xs sm:text-sm font-medium"
            />
          </div>

          {/* Cụm Bộ lọc Phải */}
          <div className="flex flex-wrap items-center gap-2 flex-1 justify-end min-w-0">
            {/* Pill Chuyên gia tâm lý */}
            <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-blue-50 border border-blue-200 text-blue-700 text-xs font-medium shrink-0">
              <UserCheck className="w-3.5 h-3.5 text-blue-600" />
              <span>
                Chuyên gia: <strong>{doctorDisplayName}</strong>
              </span>
            </div>

            {/* Ô tìm kiếm nhanh */}
            <div className="relative min-w-[190px] flex-1 sm:max-w-xs">
              <Search className="w-3.5 h-3.5 text-slate-400 absolute left-2.5 top-1/2 -translate-y-1/2 pointer-events-none" />
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Tìm tên sinh viên, MSSV..."
                className="w-full pl-8 pr-7 py-1.5 text-xs sm:text-sm bg-slate-50 hover:bg-white border border-slate-200 rounded-lg text-slate-700 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
              />
              {searchQuery && (
                <button
                  type="button"
                  onClick={() => setSearchQuery("")}
                  className="absolute right-2 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                >
                  <XCircle className="w-3.5 h-3.5" />
                </button>
              )}
            </div>

            {/* Nút đặt lại bộ lọc */}
            <button
              type="button"
              onClick={handleResetFilters}
              className="p-2 text-slate-400 hover:text-slate-600 hover:bg-slate-100 rounded-lg border border-slate-200 transition-colors shrink-0"
              title="Đặt lại bộ lọc"
            >
              <RotateCcw className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>

        {/* Hàng 2: Tabs Trạng thái */}
        <div className="flex flex-wrap items-center gap-1.5 pt-2.5 border-t border-slate-100 text-xs">
          <span className="text-xs font-semibold text-slate-500 mr-1 flex items-center gap-1">
            <Filter className="w-3.5 h-3.5" /> Trạng thái:
          </span>
          {[
            { id: "ALL", label: "Tất cả", count: counts.total },
            { id: "CONFIRMED", label: "Đã xác nhận", count: counts.confirmed },
            { id: "COMPLETED", label: "Đã hoàn thành", count: counts.completed },
            { id: "CANCELED", label: "Đã hủy", count: counts.canceled },
            { id: "NO_SHOW", label: "Vắng mặt", count: counts.noShow },
          ].map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => setStatusFilter(tab.id)}
              className={`h-8 px-3 text-xs rounded-lg font-medium transition-colors inline-flex items-center gap-1.5 ${
                statusFilter === tab.id
                  ? "bg-blue-600 text-white font-semibold"
                  : "bg-slate-50 hover:bg-slate-100 text-slate-600"
              }`}
            >
              <span>{tab.label}</span>
              <span
                className={`tabular-nums text-xs px-1.5 py-0.2 rounded-md ${
                  statusFilter === tab.id
                    ? "bg-white/20 text-white"
                    : "bg-slate-200/70 text-slate-600"
                }`}
              >
                {tab.count}
              </span>
            </button>
          ))}
        </div>
      </div>

      {/* 3. GIAO DIỆN 2 CỘT */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        {/* CỘT TRÁI (5 Cột trên Desktop): Danh sách lịch tư vấn */}
        <div className="lg:col-span-5 bg-white rounded-xl border border-slate-200/90 shadow-card overflow-hidden flex flex-col">
          {/* Header cột trái */}
          <div className="px-4 py-3 border-b border-slate-200/80 flex items-center justify-between bg-slate-50/50">
            <div className="flex items-center gap-2">
              <h2 className="text-sm font-bold text-slate-800">Danh sách lịch tư vấn</h2>
              <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-blue-100 text-blue-700">
                {appointments.length} sinh viên
              </span>
            </div>
            <span className="text-xs text-slate-500 font-medium">{formatDay(filterDate)}</span>
          </div>

          {/* Danh sách items */}
          <div className="divide-y divide-slate-100 max-h-[640px] overflow-y-auto">
            {loading ? (
              /* SKELETON LOADING */
              <div className="p-4 space-y-3">
                {[1, 2, 3, 4].map((i) => (
                  <div key={i} className="animate-pulse flex items-center justify-between p-3 rounded-lg bg-slate-50">
                    <div className="flex items-center gap-3">
                      <div className="w-12 h-8 bg-slate-200 rounded"></div>
                      <div className="w-9 h-9 rounded-full bg-slate-200"></div>
                      <div className="space-y-1.5">
                        <div className="w-28 h-3.5 bg-slate-200 rounded"></div>
                        <div className="w-20 h-2.5 bg-slate-200 rounded"></div>
                      </div>
                    </div>
                    <div className="w-16 h-5 bg-slate-200 rounded-md"></div>
                  </div>
                ))}
              </div>
            ) : error ? (
              <div className="p-8 text-center text-rose-600 space-y-2">
                <AlertTriangle className="w-7 h-7 mx-auto text-rose-500" />
                <p className="text-xs font-semibold">{error}</p>
                <button
                  type="button"
                  onClick={reloadAppointments}
                  className="px-3 py-1 text-xs bg-slate-100 hover:bg-slate-200 rounded-lg text-slate-700 font-medium"
                >
                  Thử lại
                </button>
              </div>
            ) : appointments.length === 0 ? (
              <div className="p-10 text-center text-slate-400 space-y-2">
                <Stethoscope className="w-8 h-8 mx-auto text-slate-300" />
                <p className="text-sm font-semibold text-slate-700">Không có lịch tư vấn nào</p>
                <p className="text-xs text-slate-400">
                  Không tìm thấy lịch hẹn phù hợp điều kiện lọc cho ngày này.
                </p>
              </div>
            ) : (
              appointments.map((item) => {
                const isSelected = item.id === selectedId;
                const studentName = item.studentName || item.full_name || "Chưa có tên";
                const studentCode = item.studentCode || item.student_code || "";
                const startTime = item.startTime || item.start_time;
                const endTime = item.endTime || item.end_time;
                const initials = getInitials(studentName);
                const isMorning =
                  item.shift_session === "MORNING" || isMorningShift(startTime);
                const itemLock = getCheckupEditLockState(item);
                const isItemExpiredLocked = item.status === "CONFIRMED" && itemLock.isExpired;

                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => setSelectedId(item.id)}
                    className={`w-full p-3.5 text-left transition-all duration-200 flex items-center justify-between gap-3 group ${
                      isSelected
                        ? "border-l-4 border-l-blue-600 bg-[#EFF6FF] shadow-sm relative z-10"
                        : "border-l-4 border-l-transparent hover:border-l-blue-300 hover:bg-[#F8FAFC]"
                    }`}
                  >
                    <div className="flex items-center gap-3 min-w-0">
                      {/* Khung giờ & Ca */}
                      <div className="text-center shrink-0 w-16 tabular-nums">
                        <span className="text-sm font-bold text-slate-900 block">
                          {timeLabel(startTime)}
                        </span>
                        <span className="text-xs text-slate-500 block">
                          {timeLabel(endTime)}
                        </span>
                      </div>

                      {/* Avatar viết tắt */}
                      <div
                        className={`w-10 h-10 rounded-full font-bold text-xs flex items-center justify-center shrink-0 ${
                          isSelected
                            ? "bg-blue-600 text-white"
                            : "bg-blue-50 text-blue-600 group-hover:bg-blue-100"
                        }`}
                      >
                        {initials}
                      </div>

                      {/* Họ tên, MSSV, Dịch vụ */}
                      <div className="min-w-0 group-hover:translate-x-0.5 transition-transform duration-200">
                        <div className="flex items-center gap-1.5 flex-wrap">
                          <h4 className="text-[15px] font-semibold text-slate-900 truncate">
                            {studentName}
                          </h4>
                          {Boolean(item?.hasRiskFlag) && (
                            <span
                              className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs font-semibold bg-rose-50 text-rose-700 border border-rose-200 shrink-0"
                              title={
                                Array.isArray(item?.latestRiskFlags) &&
                                item.latestRiskFlags.length > 0
                                  ? item.latestRiskFlags.join(" • ")
                                  : "Sinh viên có dấu hiệu rủi ro cần ưu tiên theo dõi"
                              }
                            >
                              <ShieldAlert className="w-3 h-3 shrink-0" />
                              <span>Cảnh báo rủi ro</span>
                            </span>
                          )}
                        </div>
                        <div className="flex items-center gap-1.5 text-xs text-slate-500 mt-0.5 truncate tabular-nums">
                          {studentCode && (
                            <span className="font-mono text-xs text-slate-500">
                              {studentCode}
                            </span>
                          )}
                          <span>·</span>
                          <span>{isMorning ? "Ca Sáng" : "Ca Chiều"}</span>
                        </div>
                      </div>
                    </div>

                    {/* Badge trạng thái */}
                    <div className="flex items-center gap-1.5 shrink-0">
                      {isItemExpiredLocked ? (
                        <span
                          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold bg-rose-50 text-rose-700 border border-rose-200 whitespace-nowrap"
                          title={
                            itemLock.deadlineLabel
                              ? `Đã quá thời hạn cập nhật phiếu khám (đóng lúc ${itemLock.deadlineLabel})`
                              : "Đã quá thời hạn cập nhật phiếu khám cho ca này"
                          }
                        >
                          <Lock className="w-3 h-3" />
                          <span>Đã khóa</span>
                        </span>
                      ) : (
                        renderStatusBadge(item.status)
                      )}
                      <ChevronRightIcon
                        className={`w-4 h-4 transition-all ${
                          isSelected ? "text-blue-600 translate-x-0.5" : "text-slate-300 group-hover:text-blue-500 group-hover:translate-x-0.5"
                        }`}
                      />
                    </div>
                  </button>
                );
              })
            )}
          </div>
        </div>

        {/* CỘT PHẢI (7 Cột trên Desktop): Chi tiết hồ sơ bệnh nhân & lịch hẹn */}
        <div className="lg:col-span-7 bg-white rounded-xl border border-slate-200/90 shadow-card overflow-hidden flex flex-col">
          {!selectedAppointment ? (
            <div className="p-16 text-center text-slate-400 space-y-3">
              <User className="w-12 h-12 mx-auto text-slate-300 stroke-1" />
              <h3 className="text-base font-semibold text-slate-700">Chưa chọn lịch tư vấn</h3>
              <p className="text-xs text-slate-400 max-w-sm mx-auto">
                Nhấp vào bất kỳ lịch hẹn nào trong danh sách bên trái để xem hồ sơ và thông tin chi tiết.
              </p>
            </div>
          ) : (
            <div className="flex flex-col h-full">
              {/* HEADER SINH VIÊN — Banner Gradient Xanh Navy Đậm */}
              <div className="p-5 bg-gradient-to-br from-[#1E2547] via-[#26346B] to-[#3B5BDB] text-white relative overflow-hidden">
                <div className="pointer-events-none absolute -top-12 -right-10 w-44 h-44 rounded-full bg-white/10 blur-2xl" />
                <div className="relative z-10 flex items-start justify-between gap-4">
                  <div className="flex items-center gap-3.5">
                    <div className="w-12 h-12 rounded-full bg-white/15 backdrop-blur-sm border border-white/25 text-white font-bold text-base flex items-center justify-center shadow-sm">
                      {getInitials(
                        selectedAppointment.studentName || selectedAppointment.full_name
                      )}
                    </div>
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <h3 className="text-base font-bold text-white">
                          {selectedAppointment.studentName ||
                            selectedAppointment.full_name ||
                            "Sinh viên"}
                        </h3>
                        <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-white/15 backdrop-blur-sm text-white border border-white/25">
                          <span className="w-1.5 h-1.5 rounded-full bg-emerald-300"></span>
                          {statusTextMap[selectedAppointment.status] || selectedAppointment.status}
                        </span>
                      </div>
                      <p className="text-xs text-blue-100/90 mt-1 tabular-nums">
                        MSSV:{" "}
                        <span className="font-semibold text-white">
                          {selectedAppointment.studentCode ||
                            selectedAppointment.student_code ||
                            "Chưa có"}
                        </span>{" "}
                        ·{" "}
                        <span>
                          {selectedAppointment.facultyName ||
                            selectedAppointment.faculty_name ||
                            "Khoa CNTT"}
                        </span>
                      </p>
                    </div>
                  </div>

                  <button
                    type="button"
                    onClick={() => setProfileModalOpen(true)}
                    className="h-9 inline-flex items-center gap-1.5 px-3 text-xs font-semibold text-white bg-white/15 hover:bg-white/25 backdrop-blur-sm rounded-xl transition-all border border-white/25 shrink-0"
                  >
                    <span>Hồ sơ đầy đủ</span>
                    <ExternalLink className="w-3.5 h-3.5" />
                  </button>
                </div>

                {/* Dải thông tin học vụ & liên hệ */}
                {studentDetails.loadingExtra && studentDetails.studentId !== selectedAppointment.studentId ? (
                  <div className="relative z-10 grid grid-cols-2 sm:grid-cols-4 gap-3 mt-4 pt-4 border-t border-white/15 animate-pulse">
                    {[1, 2, 3, 4].map((i) => (
                      <div key={i} className="space-y-1">
                        <div className="w-10 h-2.5 bg-white/20 rounded"></div>
                        <div className="w-20 h-3.5 bg-white/30 rounded"></div>
                      </div>
                    ))}
                  </div>
                ) : (
                  <div className="relative z-10 grid grid-cols-2 sm:grid-cols-4 gap-3 mt-4 pt-4 border-t border-white/15 text-xs">
                    <div>
                      <span className="text-blue-200/80 block text-xs">Lớp</span>
                      <span className="font-semibold text-white text-sm">
                        {selectedAppointment.classCode ||
                          selectedAppointment.class_code ||
                          "Chưa có"}
                      </span>
                    </div>
                    <div>
                      <span className="text-blue-200/80 block text-xs">Giới tính</span>
                      <span className="font-semibold text-white text-sm">
                        {selectedAppointment.gender || "Chưa có"}
                      </span>
                    </div>
                    <div>
                      <span className="text-blue-200/80 block text-xs">Ngày sinh</span>
                      <span className="font-semibold text-white text-sm tabular-nums">
                        {selectedAppointment.dateOfBirth
                          ? formatDay(selectedAppointment.dateOfBirth)
                          : selectedAppointment.date_of_birth
                          ? formatDay(selectedAppointment.date_of_birth)
                          : "Chưa có"}
                      </span>
                    </div>
                    <div>
                      <span className="text-blue-200/80 block text-xs">Số điện thoại</span>
                      <span className="font-semibold text-white text-sm tabular-nums">
                        {selectedAppointment.studentPhone ||
                          selectedAppointment.phone_number ||
                          "Chưa có"}
                      </span>
                    </div>
                  </div>
                )}
              </div>

              {/* Chi tiết cuộn */}
              <div className="p-5 space-y-5 flex-1 overflow-y-auto">
                {/* KHỐI HỒ SƠ SỨC KHỎE TÓM TẮT (health_records) */}
                <div className="space-y-2.5">
                  <div className="flex items-center justify-between">
                    <h4 className="text-xs font-bold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
                      <Activity className="w-4 h-4 text-blue-600" />
                      Hồ sơ sức khỏe
                    </h4>
                    <span className="text-xs text-slate-500 tabular-nums">
                      Cập nhật:{" "}
                      {formatHealthUpdatedAt(selectedAppointment.health_records?.updated_at)}
                    </span>
                  </div>

                  {studentDetails.loadingExtra && studentDetails.studentId !== selectedAppointment.studentId ? (
                    /* SKELETON LOADING CHO HỒ SƠ SỨC KHỎE */
                    <div className="space-y-2.5 animate-pulse">
                      <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
                        {[1, 2, 3, 4].map((i) => (
                          <div key={i} className="p-2.5 bg-slate-100 rounded-lg space-y-1.5">
                            <div className="w-12 h-2.5 bg-slate-200 rounded"></div>
                            <div className="w-16 h-3.5 bg-slate-200 rounded"></div>
                          </div>
                        ))}
                      </div>
                      <div className="p-3 bg-slate-100 rounded-lg h-12"></div>
                    </div>
                  ) : (
                    <>
                      {/* 4 Thông số cơ bản */}
                      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                        <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-100">
                          <span className="text-xs font-medium text-slate-500 block mb-1">Nhóm máu</span>
                          <span className="text-[15px] font-semibold text-slate-900">
                            {selectedAppointment.health_records?.blood_type || "Chưa cập nhật"}
                          </span>
                        </div>

                        <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-100">
                          <span className="text-xs font-medium text-slate-500 block mb-1">Chiều cao / Cân nặng</span>
                          <span className="text-sm font-semibold text-slate-900 tabular-nums">
                            {formatMeasurement(selectedAppointment.health_records?.height, "cm")} ·{" "}
                            {formatMeasurement(selectedAppointment.health_records?.weight, "kg")}
                          </span>
                        </div>

                        <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-200/80">
                          <span className="text-xs font-medium text-slate-500 block mb-1">Chỉ số BMI</span>
                          <span className="text-[15px] font-bold text-slate-900 tabular-nums">
                            {measurementNumber(selectedAppointment.health_records?.bmi)?.toLocaleString("vi-VN") || "Chưa đo"}{" "}
                            <span className="text-xs font-semibold text-emerald-600">
                              ({selectedAppointment.health_records?.bmi_classification || "Chưa phân loại"})
                            </span>
                          </span>
                          <div className="relative mt-2.5 h-1.5 w-full rounded-full bg-gradient-to-r from-sky-400 via-emerald-400 to-rose-400">
                            {bmiPosition(selectedAppointment.health_records?.bmi) != null && <span
                              className="absolute top-1/2 -translate-y-1/2 -translate-x-1/2 w-2.5 h-2.5 rounded-full bg-slate-900 ring-2 ring-white shadow-xs"
                              style={{ left: `${bmiPosition(selectedAppointment.health_records?.bmi)}%` }}
                            />}
                          </div>
                        </div>

                        <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-100">
                          <span className="text-xs font-medium text-slate-500 block mb-1">Bệnh nền</span>
                          <span className="text-sm font-semibold text-slate-900 block">
                            {selectedAppointment.health_records?.underlying_diseases || "Không ghi nhận"}
                          </span>
                        </div>
                      </div>

                      {/* CẢNH BÁO DỊ ỨNG */}
                      {selectedAppointment.health_records?.allergies &&
                      selectedAppointment.health_records?.allergies !== "Không ghi nhận" ? (
                        <div className="p-4 bg-[#FEF2F2] border border-red-200/90 border-l-4 border-l-red-500 rounded-xl flex items-start gap-2.5 shadow-2xs">
                          <AlertTriangle className="w-5 h-5 text-red-600 shrink-0 mt-0.5" />
                          <div>
                            <h5 className="text-sm font-bold text-red-800">
                              {selectedAppointment.health_records?.allergy_alert_title ||
                                "Lưu ý dị ứng quan trọng"}
                            </h5>
                            <p className="text-sm text-red-700 mt-1 leading-relaxed">
                              {selectedAppointment.health_records?.allergy_alert_desc ||
                                selectedAppointment.health_records?.allergies}
                            </p>
                          </div>
                        </div>
                      ) : (
                        <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-100 text-sm text-slate-600 flex items-center gap-2">
                          <CheckCircle2 className="w-4 h-4 text-emerald-500 shrink-0" />
                          <span>Không ghi nhận tiền sử dị ứng thuốc hoặc thực phẩm.</span>
                        </div>
                      )}
                    </>
                  )}
                </div>

                {/* KHỐI CHI TIẾT LỊCH TƯ VẤN HÔM NAY */}
                <div className="space-y-2.5 pt-3.5 border-t border-slate-100">
                  <h4 className="text-xs font-bold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
                    <FileText className="w-3.5 h-3.5 text-blue-600" />
                    Lịch tư vấn hôm nay
                  </h4>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="p-3.5 bg-slate-50 rounded-xl">
                      <span className="text-xs font-medium text-slate-500 block mb-1">Mã lịch hẹn</span>
                      <span className="text-sm font-bold text-blue-600 tabular-nums">
                        {selectedAppointment.appointmentCode ||
                          selectedAppointment.appointment_code ||
                          `#${selectedAppointment.id}`}
                      </span>
                    </div>
                    <div className="p-3.5 bg-slate-50 rounded-xl">
                      <span className="text-xs font-medium text-slate-500 block mb-1">Ca & Khung giờ</span>
                      <span className="text-sm font-semibold text-slate-900 tabular-nums">
                        {isMorningShift(
                          selectedAppointment.startTime || selectedAppointment.start_time
                        )
                          ? "Ca Sáng ("
                          : "Ca Chiều ("}
                        {timeLabel(
                          selectedAppointment.startTime || selectedAppointment.start_time
                        )}{" "}
                        –{" "}
                        {timeLabel(
                          selectedAppointment.endTime || selectedAppointment.end_time
                        )}
                        )
                      </span>
                    </div>
                    <div className="p-3.5 bg-slate-50 rounded-xl">
                      <span className="text-xs font-medium text-slate-500 block mb-1">Hình thức</span>
                      <span className="text-sm font-semibold text-slate-900">
                        {serviceLabel(
                          selectedAppointment.shiftType || selectedAppointment.shift_type
                        )}
                      </span>
                    </div>
                    <div className="p-3.5 bg-slate-50 rounded-xl">
                      <span className="text-xs font-medium text-slate-500 block mb-1">Phòng tư vấn</span>
                      <span className="text-sm font-semibold text-slate-900 block">
                        {selectedAppointment.room || "P.102 - Phòng tư vấn tâm lý"}
                      </span>
                    </div>
                  </div>

                  {/* Vấn đề tâm lý / Lý do đặt hẹn */}
                  <div className="p-4 bg-slate-50/80 rounded-xl border border-slate-200/80 space-y-1.5">
                    <span className="text-xs font-semibold text-slate-500 block">
                      Vấn đề sinh viên chia sẻ khi đặt lịch
                    </span>
                    <p className="text-[15px] text-slate-800 leading-relaxed">
                      &ldquo;
                      {selectedAppointment.reasonSymptoms ||
                        selectedAppointment.reason_symptoms ||
                        "Sinh viên không ghi chú thêm thông tin ban đầu."}
                      &rdquo;
                    </p>
                  </div>

                  {/* Khối cảnh báo nếu lịch hẹn bị CANCELED */}
                  {selectedAppointment.status === "CANCELED" && (
                    <div className="p-3 bg-rose-50 border border-rose-200 rounded-lg text-xs space-y-1 text-rose-900">
                      <div className="flex items-center gap-1.5 font-bold">
                        <ShieldAlert className="w-4 h-4 text-rose-600" />
                        <span>
                          Thông tin hủy lịch (Hủy bởi:{" "}
                          <span className="uppercase text-rose-700 underline">
                            {selectedAppointment.canceledBy || selectedAppointment.canceled_by || "Chuyên gia tâm lý"}
                          </span>
                          )
                        </span>
                      </div>
                      <p className="text-rose-800 pl-5">
                        <strong>Lý do: </strong>
                        {selectedAppointment.cancelRescheduleReason ||
                          selectedAppointment.cancel_reschedule_reason ||
                          "Không có lý do chi tiết."}
                      </p>
                    </div>
                  )}
                </div>
              </div>

              {/* FOOTER CỘT PHẢI - Cụm nút hành động */}
              <div className="p-4 border-t border-slate-200/80 bg-slate-50/60 flex flex-wrap items-center justify-between gap-2">
                {selectedAppointment.status === "CONFIRMED" ? (
                  isSelectedExpiredLocked ? (
                    <div className="w-full flex flex-wrap items-center justify-between gap-2.5">
                      <span className="inline-flex items-center gap-1.5 text-xs sm:text-sm font-medium text-rose-700 bg-rose-50 border border-rose-200 px-3 py-1.5 rounded-xl">
                        <Clock3 className="w-4 h-4 shrink-0 text-rose-600" />
                        <span>
                          Đã quá thời hạn cập nhật phiếu khám
                          {selectedLockState.deadlineLabel
                            ? ` (đóng lúc ${selectedLockState.deadlineLabel})`
                            : ""}
                        </span>
                      </span>

                      <button
                        type="button"
                        onClick={handleStartExamination}
                        title={
                          selectedLockState.deadlineLabel
                            ? `Phiếu đã khóa chỉ đọc từ ${selectedLockState.deadlineLabel}`
                            : "Phiếu đã khóa chỉ đọc do quá thời hạn ca tư vấn"
                        }
                        className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-slate-700 bg-slate-100 hover:bg-slate-200 border border-slate-200 rounded-xl transition-all duration-200 ml-auto"
                      >
                        <Lock className="w-4 h-4 text-slate-500" />
                        <span>Xem phiếu (Đã khóa)</span>
                      </button>
                    </div>
                  ) : (
                    <>
                      <div className="flex flex-wrap items-center gap-2">
                        {/* Nút Hủy hẹn */}
                        <button
                          type="button"
                          onClick={() => setCancelModalOpen(true)}
                          className="h-10 px-4 text-sm font-medium text-red-600 bg-white hover:bg-red-50 border border-red-200 hover:border-red-300 rounded-xl transition-all duration-200"
                        >
                          Hủy hẹn
                        </button>

                        {/* Nút Dời lịch */}
                        <button
                          type="button"
                          onClick={() => setRescheduleModalOpen(true)}
                          className="h-10 px-4 text-sm font-medium text-slate-700 bg-white hover:bg-slate-100 border border-slate-200 hover:border-slate-300 rounded-xl transition-all duration-200"
                        >
                          Dời lịch
                        </button>
                      </div>

                      {/* Nút Bắt đầu tư vấn */}
                      <button
                        type="button"
                        onClick={handleStartExamination}
                        className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta transition-all duration-200 ml-auto"
                      >
                        <Play className="w-4 h-4 fill-current" />
                        <span>Bắt đầu tư vấn</span>
                      </button>
                    </>
                  )
                ) : selectedAppointment.status === "COMPLETED" ? (
                  <div className="w-full flex flex-wrap items-center justify-between gap-2 text-sm text-slate-600">
                    <span className="flex items-center gap-1.5">
                      <Info className="w-4 h-4 text-emerald-600 shrink-0" />
                      Buổi tư vấn này đã hoàn tất và lưu phiếu tư vấn tâm lý.
                    </span>
                    <button
                      type="button"
                      onClick={handleStartExamination}
                      className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta transition-all duration-200 ml-auto"
                    >
                      <FileText className="w-4 h-4" />
                      <span>Xem phiếu tư vấn</span>
                    </button>
                  </div>
                ) : (
                  <div className="w-full flex items-center justify-between text-sm text-slate-500">
                    <span className="flex items-center gap-1.5">
                      <Info className="w-4 h-4 text-slate-400" />
                      {selectedAppointment.status === "CANCELED"
                        ? "Lịch hẹn này đã bị hủy. Không thể thực hiện tư vấn."
                        : "Sinh viên đã được ghi nhận vắng mặt."}
                    </span>
                    <span className="text-xs text-slate-400">Không thể thao tác thêm</span>
                  </div>
                )}
              </div>
            </div>
          )}
        </div>
      </div>

      {/* 5. CÁC MODAL NGHIỆP VỤ */}
      <DoctorCancelModal
        isOpen={cancelModalOpen}
        appointment={selectedAppointment}
        onClose={() => setCancelModalOpen(false)}
        onSuccess={handleCancelSuccess}
      />

      <DoctorRescheduleModal
        isOpen={rescheduleModalOpen}
        appointment={selectedAppointment}
        onClose={() => setRescheduleModalOpen(false)}
        onSuccess={handleRescheduleSuccess}
      />

      <StudentFullProfileModal
        isOpen={profileModalOpen}
        appointment={selectedAppointment}
        onClose={() => setProfileModalOpen(false)}
      />
    </div>
  );
}
