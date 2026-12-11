import { Link } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";
import { useAppointmentQuery } from "../hooks/useAppointmentQuery";
import { appointmentApi } from "../api/appointmentApi";
import { mentalHealthApi } from "../api/mentalHealthApi";
import { canChangeAppointment, formatDay, timeLabel, todayInVietnam } from "../utils/appointments";
import AdminReportsPage from "./admin/AdminReportsPage";
import "./Dashboard.css";

export { AdminReportsPage as AdminReportsDashboard };

function StudentDashboard() {
  const appointments = useAppointmentQuery(appointmentApi.mine);
  const assessments = useAppointmentQuery(mentalHealthApi.dassHistory);
  const next = appointments.data.filter((item) => canChangeAppointment(item))
    .sort((a, b) => `${a.shiftDate}T${a.startTime}`.localeCompare(`${b.shiftDate}T${b.startTime}`))[0];
  const last = assessments.data.latestResult?.testDate;
  const lastDate = last && Number.isFinite(Date.parse(last)) ? todayInVietnam(new Date(last)) : null;

  return <section className="reports-page" aria-labelledby="student-dash-title">
    <h1 id="student-dash-title">Tổng quan sức khỏe của tôi</h1>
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
  </section>;
}

export default function Dashboard() {
  const { user } = useAuth();
  return user?.role === "BAN_QUAN_LY" ? <AdminReportsPage /> : <StudentDashboard />;
}
