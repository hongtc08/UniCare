import { useCallback, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { Activity, CalendarDays, Clock3, FileDown, ShieldCheck, TriangleAlert, Users } from "lucide-react";
import { useAuth } from "../hooks/useAuth";
import { useAppointmentQuery } from "../hooks/useAppointmentQuery";
import { reportApi } from "../api/reportApi";
import { appointmentApi } from "../api/appointmentApi";
import { mentalHealthApi } from "../api/mentalHealthApi";
import { appointmentError, canChangeAppointment, formatDay, timeLabel, todayInVietnam } from "../utils/appointments";
import ReportFiltersBar from "../components/reports/ReportFiltersBar";
import Dass21RiskReportCard from "../components/reports/Dass21RiskReportCard";
import InsuranceReportCard from "../components/reports/InsuranceReportCard";
import "./Dashboard.css";

const kpis = [
  { key: "totalStudents", label: "Tổng sinh viên", Icon: Users, hint: "Trong phạm vi đã chọn" },
  { key: "totalDass21Tests", label: "Lượt đánh giá DASS-21", Icon: Activity, hint: "Số lượt làm bài trong kỳ" },
  { key: "highRiskStudentCount", label: "Mức Nặng / Rất nặng", Icon: TriangleAlert, tone: "risk", hint: "Sinh viên cần quan tâm" },
  { key: "totalAppointments", label: "Tổng lịch hẹn", Icon: CalendarDays },
  { key: "noShowRate", label: "Tỷ lệ vắng mặt", Icon: Clock3, tone: "warning", percent: true },
  { key: "insuranceCoverageRate", label: "Tỷ lệ phủ BHYT", Icon: ShieldCheck, tone: "covered", percent: true },
];

const number = new Intl.NumberFormat("vi-VN");

function ReportKpis({ report }) {
  const { summaryKpis: summary, appointmentPerformance: appointments, healthInsuranceStats: insurance } = report;
  const hints = {
    totalAppointments: summary.completedAppointments == null ? "Lịch hẹn trong kỳ" : `${number.format(summary.completedAppointments)} lịch đã hoàn tất`,
    noShowRate: appointments?.noShow == null ? "Trong số lịch hẹn của kỳ" : `${number.format(appointments.noShow)} lượt vắng mặt`,
    insuranceCoverageRate: insurance?.declaredCount == null ? "Sinh viên đã khai báo BHYT" : `${number.format(insurance.declaredCount)} sinh viên đã khai báo`,
  };
  return <dl className="report-kpis">{kpis.map(({ key, label, Icon, tone, percent, hint }) => {
    const value = summary[key];
    return <div key={key} data-tone={tone}>
      <dt><Icon size={17} aria-hidden="true" />{label}</dt>
      <dd>{value == null ? "—" : `${number.format(value)}${percent ? "%" : ""}`}</dd>
      <dd className="report-kpi-hint">{hint ?? hints[key]}</dd>
    </div>;
  })}</dl>;
}

function initialFilters() {
  const [year, month] = todayInVietnam().split("-").map(Number);
  return { periodType: "MONTH", year, currentYear: year, month, semester: month >= 9 || month === 1 ? 1 : month >= 7 ? 3 : 2, facultyId: "" };
}

export function AdminReportsDashboard() {
  const [filters, setFilters] = useState(initialFilters);
  const faculties = useAppointmentQuery(reportApi.faculties);
  const request = useCallback((signal) => reportApi.dashboard(filters, signal), [filters]);
  const { data, loading, error, reload } = useAppointmentQuery(request);
  const [exporting, setExporting] = useState("");
  const [exportError, setExportError] = useState("");
  const exportPending = useRef(false);

  async function download(format) {
    if (exportPending.current) return;
    exportPending.current = true;
    setExporting(format);
    setExportError("");
    try {
      const blob = await reportApi.export(filters, format);
      const expected = format === "excel" ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" : "application/pdf";
      if (!(blob instanceof Blob) || !blob.size || (blob.type !== expected && blob.type !== "application/octet-stream")) {
        throw new Error("Máy chủ chưa trả về tệp báo cáo đúng định dạng.");
      }
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      const period = filters.periodType === "SEMESTER" ? `HK${filters.semester}` : String(filters.month).padStart(2, "0");
      link.href = url;
      link.download = `UniCare_BaoCao_${filters.year}_${period}.${format === "excel" ? "xlsx" : "pdf"}`;
      document.body.append(link);
      link.click();
      link.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (cause) {
      setExportError(appointmentError(cause, "Không xuất được báo cáo. Vui lòng thử lại."));
    } finally {
      exportPending.current = false;
      setExporting("");
    }
  }

  return <section className="reports-page" aria-labelledby="reports-title">
    <header className="report-heading">
      <h1 id="reports-title">Thống kê sức khỏe sinh viên</h1>
      <div className="report-export-actions">
        {[["excel", "Xuất Excel"], ["pdf", "Xuất PDF"]].map(([format, label]) =>
          <button key={format} type="button" className="button secondary"
            disabled={loading || Boolean(error || exporting)} onClick={() => download(format)}>
            <FileDown size={16} aria-hidden="true" /> {exporting === format ? "Đang xuất…" : label}
          </button>)}
      </div>
    </header>
    {exportError && <p role="alert" className="feedback feedback-error">{exportError}</p>}
    <ReportFiltersBar filters={filters} onChange={setFilters} faculties={faculties} />
    {loading ? <p role="status">Đang tải báo cáo…</p> : error ? <div className="report-card">
      <p role="alert">{error}</p><button className="button secondary" onClick={reload} type="button">Thử lại</button>
    </div> : <>
      <ReportKpis report={data} />
      <Dass21RiskReportCard distribution={data.dass21Distribution} />
      <InsuranceReportCard stats={data.healthInsuranceStats} rate={data.summaryKpis.insuranceCoverageRate} />
    </>}
  </section>;
}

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
  return user?.role === "BAN_QUAN_LY" ? <AdminReportsDashboard /> : <StudentDashboard />;
}
