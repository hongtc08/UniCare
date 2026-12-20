import { Link } from "react-router-dom";
import {
  Activity,
  ArrowRight,
  BookOpen,
  CalendarDays,
  ClipboardList,
  HeartPulse,
  ShieldCheck,
  SmilePlus,
  UserRound,
} from "lucide-react";
import { useAuth } from "../hooks/useAuth";
import { useAppointmentQuery } from "../hooks/useAppointmentQuery";
import { appointmentApi } from "../api/appointmentApi";
import { mentalHealthApi } from "../api/mentalHealthApi";
import { canChangeAppointment, formatDay, timeLabel, todayInVietnam } from "../utils/appointments";
import { calculateBmi } from "../utils/health-profile/bmi";
import { healthProfileApi } from "../api/healthProfileApi";
import { fromInsuranceResponse, getInsuranceStatus } from "../utils/health-profile/insurance";
import DassHistoryChart from "../components/checkup/DassHistoryChart";
import AdminReportsPage from "./admin/AdminReportsPage";
import "./Dashboard.css";

export { AdminReportsPage as AdminReportsDashboard };

async function loadProfile(signal) {
  const response = await healthProfileApi.get(signal);
  if (response?.success === false) throw new Error(response.message || "Không tải được hồ sơ.");
  return response?.data || {};
}
async function loadInsurance(signal) {
  const response = await healthProfileApi.getInsurance(signal);
  if (response?.success === false) throw new Error(response.message || "Không tải được BHYT.");
  return fromInsuranceResponse(response?.data);
}
function StudentDashboard() {
  const { user } = useAuth();
  const profile = useAppointmentQuery(loadProfile);
  const insurance = useAppointmentQuery(loadInsurance);
  const bmiResult = calculateBmi(profile.data?.height, profile.data?.weight);
  const bmi = bmiResult?.value ?? null;
  const bmiLabel = bmiResult?.category.label || "Cập nhật chiều cao và cân nặng";
  const insuranceStatus = getInsuranceStatus(insurance.data?.validFrom, insurance.data?.validUntil);

  const appointments = useAppointmentQuery(appointmentApi.mine);
  const assessments = useAppointmentQuery(mentalHealthApi.dassHistory);
  const next = appointments.data.filter((item) => canChangeAppointment(item))
    .sort((a, b) => `${a.shiftDate}T${a.startTime}`.localeCompare(`${b.shiftDate}T${b.startTime}`))[0];
  const last = assessments.data.latestResult?.testDate;
  const lastDate = last && Number.isFinite(Date.parse(last)) ? todayInVietnam(new Date(last)) : null;

  const bmiColorClass =
    bmi == null
      ? "text-slate-900"
      : bmi >= 18.5 && bmi < 25
      ? "text-emerald-700"
      : "text-amber-700";

  const insuranceColorClass =
    insuranceStatus.state === "active"
      ? "text-emerald-700"
      : insuranceStatus.state === "expired"
      ? "text-rose-700"
      : "text-amber-700";

  return (
    <section
      className="w-full max-w-[1440px] mx-auto space-y-6"
      aria-labelledby="student-dash-title"
    >
      {/* HEADER */}
      <header className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1
            id="student-dash-title"
            className="text-2xl font-bold text-slate-900 tracking-tight"
          >
            Tổng quan sức khỏe của tôi
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Xin chào {user?.fullName || user?.username}. Theo dõi sức khỏe và chuẩn bị cho buổi tư vấn tiếp theo.
          </p>
        </div>
        <Link
          className="h-10 self-start sm:self-auto inline-flex items-center gap-2 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta transition-all duration-200"
          to="/lich-kham"
        >
          <CalendarDays className="w-4 h-4" aria-hidden="true" />
          <span>Đặt lịch tư vấn</span>
        </Link>
      </header>

      {/* HÀNG 1 (2 CỘT): CHỈ SỐ BMI + BẢO HIỂM Y TẾ */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <section className="bg-white rounded-2xl border border-slate-200/90 border-t-[3px] border-t-blue-500 bg-gradient-to-br from-white via-white to-blue-50/50 p-5 shadow-card flex flex-col justify-between gap-4">
          <div className="flex items-start justify-between gap-3">
            <div className="space-y-1">
              <h2 className="text-sm font-semibold text-slate-600">Chỉ số BMI</h2>
              <strong className={`block text-3xl font-bold tabular-nums ${bmiColorClass}`}>
                {profile.loading ? "Đang tải…" : profile.error ? "—" : bmi == null ? "—" : bmi.toFixed(1)}
              </strong>
              <p className="text-sm text-slate-600">
                {profile.error ? "Chưa tải được chỉ số sức khỏe." : bmiLabel}
              </p>
            </div>
            <div className="w-10 h-10 rounded-xl bg-blue-100/80 text-blue-600 flex items-center justify-center shrink-0">
              <HeartPulse className="w-5 h-5" aria-hidden="true" />
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2.5 pt-2 border-t border-slate-100">
            {profile.error && (
              <button
                type="button"
                className="h-9 px-3.5 text-xs font-semibold text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors"
                onClick={profile.reload}
              >
                Thử lại
              </button>
            )}
            <Link
              to="/profile"
              className="inline-flex items-center gap-1.5 text-sm font-semibold text-blue-600 hover:text-blue-700"
            >
              <span>Cập nhật hồ sơ</span>
              <ArrowRight className="w-4 h-4" aria-hidden="true" />
            </Link>
          </div>
        </section>

        <section className="bg-white rounded-2xl border border-slate-200/90 border-t-[3px] border-t-emerald-500 bg-gradient-to-br from-white via-white to-emerald-50/50 p-5 shadow-card flex flex-col justify-between gap-4">
          <div className="flex items-start justify-between gap-3">
            <div className="space-y-1">
              <h2 className="text-sm font-semibold text-slate-600">Bảo hiểm y tế</h2>
              <strong className={`block text-2xl font-bold ${insuranceColorClass}`}>
                {insurance.loading
                  ? "Đang tải…"
                  : insurance.error
                  ? "Chưa tải được BHYT"
                  : insuranceStatus.label}
              </strong>
              <p className="text-sm text-slate-600 font-mono tabular-nums">
                {insurance.data?.cardNumber || "Chưa có thông tin thẻ"}
              </p>
            </div>
            <div className="w-10 h-10 rounded-xl bg-emerald-100/80 text-emerald-600 flex items-center justify-center shrink-0">
              <ShieldCheck className="w-5 h-5" aria-hidden="true" />
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2.5 pt-2 border-t border-slate-100">
            {insurance.error && (
              <button
                type="button"
                className="h-9 px-3.5 text-xs font-semibold text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors"
                onClick={insurance.reload}
              >
                Thử lại
              </button>
            )}
            <Link
              to="/profile"
              className="inline-flex items-center gap-1.5 text-sm font-semibold text-emerald-700 hover:text-emerald-800"
            >
              <span>Xem thẻ BHYT</span>
              <ArrowRight className="w-4 h-4" aria-hidden="true" />
            </Link>
          </div>
        </section>
      </div>

      {/* HÀNG 2 (2 CỘT): LỊCH HẸN TƯ VẤN + SỨC KHỎE TINH THẦN */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <section className="bg-white rounded-2xl border border-slate-200/90 p-5 shadow-card flex flex-col justify-between gap-4">
          <div className="flex items-start gap-3.5">
            <div className="w-10 h-10 rounded-xl bg-indigo-50 border border-indigo-100 text-indigo-600 flex items-center justify-center shrink-0">
              <CalendarDays className="w-5 h-5" aria-hidden="true" />
            </div>
            <div className="space-y-1 min-w-0">
              <h2 className="text-[15px] font-bold text-slate-900">Lịch hẹn tư vấn</h2>
              <p className="text-sm text-slate-600 leading-relaxed tabular-nums">
                {appointments.loading
                  ? "Đang tải lịch hẹn…"
                  : appointments.error
                  ? "Chưa tải được lịch hẹn."
                  : next
                  ? `Lịch gần nhất: ${formatDay(next.shiftDate)} · ${timeLabel(next.startTime)}`
                  : "Bạn chưa có lịch hẹn sắp tới."}
              </p>
            </div>
          </div>
          <div>
            <Link
              className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-slate-700 bg-slate-50 hover:bg-blue-50 hover:text-blue-700 border border-slate-200 hover:border-blue-200 rounded-xl transition-colors"
              to={next ? "/lich-hen-cua-toi" : "/lich-kham"}
            >
              <span>{next ? "Xem lịch hẹn" : "Đặt lịch tư vấn"}</span>
              <ArrowRight className="w-4 h-4" aria-hidden="true" />
            </Link>
          </div>
        </section>

        <section className="bg-white rounded-2xl border border-slate-200/90 p-5 shadow-card flex flex-col justify-between gap-4">
          <div className="flex items-start gap-3.5">
            <div className="w-10 h-10 rounded-xl bg-purple-50 border border-purple-100 text-purple-600 flex items-center justify-center shrink-0">
              <Activity className="w-5 h-5" aria-hidden="true" />
            </div>
            <div className="space-y-1 min-w-0">
              <h2 className="text-[15px] font-bold text-slate-900">Sức khỏe tinh thần</h2>
              <p className="text-sm text-slate-600 leading-relaxed tabular-nums">
                {assessments.loading
                  ? "Đang tải lịch sử đánh giá…"
                  : assessments.error
                  ? "Chưa tải được lịch sử đánh giá."
                  : lastDate
                  ? `DASS-21 gần nhất: ${formatDay(lastDate)}`
                  : "Bạn chưa có lần đánh giá DASS-21."}
              </p>
            </div>
          </div>
          <div>
            <Link
              className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-slate-700 bg-slate-50 hover:bg-purple-50 hover:text-purple-700 border border-slate-200 hover:border-purple-200 rounded-xl transition-colors"
              to="/mental-health"
            >
              <span>Đánh giá và nhật ký tâm trạng</span>
              <ArrowRight className="w-4 h-4" aria-hidden="true" />
            </Link>
          </div>
        </section>
      </div>

      {/* HÀNG 3 (1 CỘT FULL-WIDTH): XU HƯỚNG SỨC KHỎE TINH THẦN */}
      <section className="grid grid-cols-1" aria-label="Xu hướng sức khỏe tinh thần">
        <DassHistoryChart
          scoreTrend={assessments.data?.scoreTrend || []}
          latestResult={assessments.data?.latestResult || null}
          loading={assessments.loading}
          error={assessments.error}
          onRetry={assessments.reload}
        />
      </section>

      {/* HÀNG 4 (1 CỘT FULL-WIDTH): HỒ SƠ SỨC KHỎE & THAO TÁC NHANH */}
      <nav
        className="bg-white rounded-2xl border border-slate-200/90 p-5 shadow-card space-y-3"
        aria-label="Thao tác nhanh"
      >
        <h2 className="text-sm font-bold text-slate-900">Thao tác nhanh</h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Link
            to="/profile"
            className="flex items-center justify-between gap-3 p-3.5 rounded-xl border border-slate-200/80 bg-slate-50/70 hover:bg-blue-50/70 hover:border-blue-200 text-slate-800 hover:text-blue-700 transition-colors"
          >
            <span className="inline-flex items-center gap-2.5 text-sm font-semibold">
              <UserRound className="w-4 h-4 text-blue-600 shrink-0" aria-hidden="true" />
              <span>Mở hồ sơ sức khỏe</span>
            </span>
            <ArrowRight className="w-4 h-4 text-slate-400 shrink-0" aria-hidden="true" />
          </Link>
          <Link
            to="/mental-health"
            className="flex items-center justify-between gap-3 p-3.5 rounded-xl border border-slate-200/80 bg-slate-50/70 hover:bg-emerald-50/70 hover:border-emerald-200 text-slate-800 hover:text-emerald-700 transition-colors"
          >
            <span className="inline-flex items-center gap-2.5 text-sm font-semibold">
              <SmilePlus className="w-4 h-4 text-emerald-600 shrink-0" aria-hidden="true" />
              <span>Ghi nhật ký tâm trạng</span>
            </span>
            <ArrowRight className="w-4 h-4 text-slate-400 shrink-0" aria-hidden="true" />
          </Link>
          <Link
            to="/health-knowledge"
            className="flex items-center justify-between gap-3 p-3.5 rounded-xl border border-slate-200/80 bg-slate-50/70 hover:bg-indigo-50/70 hover:border-indigo-200 text-slate-800 hover:text-indigo-700 transition-colors"
          >
            <span className="inline-flex items-center gap-2.5 text-sm font-semibold">
              <BookOpen className="w-4 h-4 text-indigo-600 shrink-0" aria-hidden="true" />
              <span>Đọc cẩm nang</span>
            </span>
            <ArrowRight className="w-4 h-4 text-slate-400 shrink-0" aria-hidden="true" />
          </Link>
          <Link
            to="/lich-su-kham"
            className="flex items-center justify-between gap-3 p-3.5 rounded-xl border border-slate-200/80 bg-slate-50/70 hover:bg-purple-50/70 hover:border-purple-200 text-slate-800 hover:text-purple-700 transition-colors"
          >
            <span className="inline-flex items-center gap-2.5 text-sm font-semibold">
              <ClipboardList className="w-4 h-4 text-purple-600 shrink-0" aria-hidden="true" />
              <span>Lịch sử tư vấn</span>
            </span>
            <ArrowRight className="w-4 h-4 text-slate-400 shrink-0" aria-hidden="true" />
          </Link>
        </div>
      </nav>
    </section>
  );
}

export default function Dashboard() {
  const { user } = useAuth();
  return user?.role === "BAN_QUAN_LY" ? <AdminReportsPage /> : <StudentDashboard />;
}
