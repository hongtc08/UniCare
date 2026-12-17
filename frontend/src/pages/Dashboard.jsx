import { Link } from "react-router-dom";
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

  return <section className="reports-page" aria-labelledby="student-dash-title">
    <header className="page-heading"><div><h1 id="student-dash-title">Tổng quan sức khỏe của tôi</h1><p>Xin chào {user?.fullName || user?.username}. Theo dõi sức khỏe và chuẩn bị cho buổi tư vấn tiếp theo.</p></div><Link className="button primary" to="/lich-kham">Đặt lịch tư vấn</Link></header>
    <div className="student-health-metrics">
      <section className="unicare-card student-metric"><h2>Chỉ số BMI</h2><strong className={bmi == null ? "" : bmi >= 18.5 && bmi < 25 ? "metric-good" : "metric-warning"}>{profile.loading ? "Đang tải…" : profile.error ? "—" : bmi == null ? "—" : bmi.toFixed(1)}</strong><p>{profile.error ? "Chưa tải được chỉ số sức khỏe." : bmiLabel}</p>{profile.error && <button className="button secondary" onClick={profile.reload}>Thử lại</button>}<Link to="/profile">Cập nhật hồ sơ</Link></section>
      <section className="unicare-card student-metric"><h2>Bảo hiểm y tế</h2><strong className={`insurance-value is-${insuranceStatus.state}`}>{insurance.loading ? "Đang tải…" : insurance.error ? "Chưa tải được BHYT" : insuranceStatus.label}</strong><p>{insurance.data?.cardNumber || "Chưa có thông tin thẻ"}</p>{insurance.error && <button className="button secondary" onClick={insurance.reload}>Thử lại</button>}<Link to="/profile">Xem thẻ BHYT</Link></section>
    </div>
    <div className="student-dashboard-grid">
      <section className="report-card"><h2>Lịch hẹn tư vấn</h2>
        <p>{appointments.loading ? "Đang tải lịch hẹn…" : appointments.error ? "Chưa tải được lịch hẹn."
          : next ? `Lịch gần nhất: ${formatDay(next.shiftDate)} · ${timeLabel(next.startTime)}` : "Bạn chưa có lịch hẹn sắp tới."}</p>
        <Link className="button secondary" to={next ? "/lich-hen-cua-toi" : "/lich-kham"}>{next ? "Xem lịch hẹn" : "Đặt lịch tư vấn"}</Link>
      </section>
      <section className="report-card"><h2>Sức khỏe tinh thần</h2>
        <p>{assessments.loading ? "Đang tải lịch sử đánh giá…" : assessments.error ? "Chưa tải được lịch sử đánh giá."
          : lastDate ? `DASS-21 gần nhất: ${formatDay(lastDate)}` : "Bạn chưa có lần đánh giá DASS-21."}</p>
        <Link className="button secondary" to="/mental-health">Đánh giá và nhật ký tâm trạng</Link>
      </section>
      <section className="report-card"><h2>Hồ sơ sức khỏe</h2><p>Xem thông tin cá nhân và bảo hiểm y tế.</p>
        <Link className="button secondary" to="/profile">Mở hồ sơ sức khỏe</Link>
      </section>
    </div>
    <section className="student-dass-trend" aria-label="Xu hướng sức khỏe tinh thần"><DassHistoryChart scoreTrend={assessments.data?.scoreTrend || []} latestResult={assessments.data?.latestResult || null} loading={assessments.loading} error={assessments.error} onRetry={assessments.reload} /></section>
    <nav className="student-quick-actions" aria-label="Thao tác nhanh"><Link className="button secondary" to="/mental-health">Ghi nhật ký tâm trạng</Link><Link className="button secondary" to="/health-knowledge">Đọc cẩm nang</Link><Link className="button secondary" to="/lich-su-kham">Lịch sử tư vấn</Link></nav>
  </section>;
}

export default function Dashboard() {
  const { user } = useAuth();
  return user?.role === "BAN_QUAN_LY" ? <AdminReportsPage /> : <StudentDashboard />;
}
