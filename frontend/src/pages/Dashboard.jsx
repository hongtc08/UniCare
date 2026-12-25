import { Link } from "react-router-dom";
import {
  Activity,
  ArrowRight,
  CalendarDays,
} from "lucide-react";
import { useAuth } from "../hooks/useAuth";
import { useAppointmentQuery } from "../hooks/useAppointmentQuery";
import { appointmentApi } from "../api/appointmentApi";
import { mentalHealthApi } from "../api/mentalHealthApi";
import { canChangeAppointment, formatDay, timeLabel, todayInVietnam } from "../utils/appointments";
import BmiMeter from "../components/health-profile/BmiMeter";
import { healthProfileApi } from "../api/healthProfileApi";
import DassHistoryChart from "../components/checkup/DassHistoryChart";
import AdminReportsPage from "./admin/AdminReportsPage";
import "./Dashboard.css";

export { AdminReportsPage as AdminReportsDashboard };

async function loadProfile(signal) {
  const response = await healthProfileApi.get(signal);
  if (response?.success === false) throw new Error(response.message || "Không tải được hồ sơ.");
  return response?.data || {};
}
function StudentDashboard() {
  const { user } = useAuth();
  const profile = useAppointmentQuery(loadProfile);
  const appointments = useAppointmentQuery(appointmentApi.mine);
  const assessments = useAppointmentQuery(mentalHealthApi.dassHistory);
  const next = appointments.data.filter((item) => canChangeAppointment(item))
    .sort((a, b) => `${a.shiftDate}T${a.startTime}`.localeCompare(`${b.shiftDate}T${b.startTime}`))[0];
  const last = assessments.data.latestResult?.testDate;
  const lastDate = last && Number.isFinite(Date.parse(last)) ? todayInVietnam(new Date(last)) : null;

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

      <div className="student-overview-grid">
        <section className="student-overview-bmi bg-white rounded-2xl border border-slate-200/90 p-5 shadow-card" aria-label="Chỉ số BMI">
          <h2 className="text-base font-bold text-slate-900">Chỉ số BMI</h2>
          {profile.loading ? <p role="status" className="text-sm text-slate-500 py-8">Đang tải chỉ số sức khỏe…</p>
            : profile.error ? <div className="py-8 space-y-3"><p role="alert">Chưa tải được chỉ số sức khỏe.</p><button type="button" className="button secondary" onClick={profile.reload}>Thử lại</button></div>
            : <BmiMeter height={profile.data?.height} weight={profile.data?.weight} />}
          <Link to="/profile" className="inline-flex items-center gap-1.5 text-sm font-semibold text-blue-600 hover:text-blue-700">Cập nhật hồ sơ <ArrowRight size={16} aria-hidden="true" /></Link>
        </section>
        <div className="student-overview-side">
      {/* Hai thẻ theo dõi xếp dọc cạnh thước đo BMI. */}
      <div className="student-overview-side-cards">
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

        </div>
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


    </section>
  );
}

export default function Dashboard() {
  const { user } = useAuth();
  return user?.role === "BAN_QUAN_LY" ? <AdminReportsPage /> : <StudentDashboard />;
}
