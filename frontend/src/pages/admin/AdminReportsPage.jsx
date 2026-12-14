import { useCallback, useRef, useState } from "react";
import {
  Activity,
  CalendarDays,
  Clock3,
  FileDown,
  FilePlus2,
  ShieldCheck,
  TriangleAlert,
  Users,
  RefreshCw,
} from "lucide-react";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import { reportApi } from "../../api/reportApi";
import { todayInVietnam } from "../../utils/appointments";
import {
  buildExportFilename,
  extractBlobErrorMessage,
} from "../../utils/reportCharts";
import ReportFiltersBar from "../../components/reports/ReportFiltersBar";
import Dass21RiskReportCard from "../../components/reports/Dass21RiskReportCard";
import SpecialistReferralReportCard from "../../components/reports/SpecialistReferralReportCard";
import AppointmentPerformanceReportCard from "../../components/reports/AppointmentPerformanceReportCard";
import InsuranceReportCard from "../../components/reports/InsuranceReportCard";
import Toast from "../../components/common/Toast";
import "../Dashboard.css";

const KPI_CONFIG = [
  { key: "totalStudents", label: "Tổng sinh viên", Icon: Users, hint: "Trong phạm vi đã chọn" },
  { key: "totalDass21Tests", label: "Lượt đánh giá DASS-21", Icon: Activity, hint: "Số lượt làm bài trong kỳ" },
  { key: "highRiskStudentCount", label: "Mức Nặng / Rất nặng", Icon: TriangleAlert, tone: "risk", hint: "Sinh viên cần quan tâm" },
  { key: "totalAppointments", label: "Tổng lịch hẹn", Icon: CalendarDays },
  { key: "noShowRate", label: "Tỷ lệ vắng mặt", Icon: Clock3, tone: "warning", percent: true },
  { key: "totalSpecialistReferrals", label: "Đề xuất khám sâu", Icon: FilePlus2, hint: "Phiếu khám chuyên khoa" },
  { key: "insuranceCoverageRate", label: "Tỷ lệ phủ BHYT", Icon: ShieldCheck, tone: "covered", percent: true },
];

const numberFormatter = new Intl.NumberFormat("vi-VN");

function ReportKpis({ report }) {
  const {
    summaryKpis: summary = {},
    appointmentPerformance: appointments,
    healthInsuranceStats: insurance,
  } = report || {};

  const dynamicHints = {
    totalAppointments:
      summary.completedAppointments == null
        ? "Lịch hẹn trong kỳ"
        : `${numberFormatter.format(summary.completedAppointments)} lịch đã hoàn tất`,
    noShowRate:
      appointments?.noShow == null
        ? "Trong số lịch hẹn của kỳ"
        : `${numberFormatter.format(appointments.noShow)} lượt vắng mặt`,
    insuranceCoverageRate:
      insurance?.declaredCount == null
        ? "Sinh viên đã khai báo BHYT"
        : `${numberFormatter.format(insurance.declaredCount)} sinh viên đã khai báo`,
  };

  return (
    <dl className="report-kpis">
      {KPI_CONFIG.map(({ key, label, Icon, tone, percent, hint }) => {
        const value = summary[key];
        return (
          <div key={key} data-tone={tone}>
            <dt>
              <Icon size={17} aria-hidden="true" />
              {label}
            </dt>
            <dd>
              {value == null
                ? "—"
                : `${numberFormatter.format(value)}${percent ? "%" : ""}`}
            </dd>
            <dd className="report-kpi-hint">{hint ?? dynamicHints[key]}</dd>
          </div>
        );
      })}
    </dl>
  );
}

function initialFilters() {
  const [year, month] = todayInVietnam().split("-").map(Number);
  return {
    periodType: "MONTH",
    year,
    currentYear: year,
    month,
    semester: month >= 9 || month === 1 ? 1 : month >= 7 ? 3 : 2,
    facultyId: "",
  };
}

/**
 * Trang Báo cáo tổng hợp 4 nhóm (Không ẩn danh) & Xuất Excel/PDF dành cho Phòng CTSV (UC-14, UC-15).
 */
export default function AdminReportsPage() {
  const [filters, setFilters] = useState(initialFilters);
  const faculties = useAppointmentQuery(reportApi.faculties);
  const request = useCallback((signal) => reportApi.dashboard(filters, signal), [filters]);
  const { data, loading, error, reload } = useAppointmentQuery(request);

  const [exporting, setExporting] = useState("");
  const [toast, setToast] = useState(null);
  const exportPending = useRef(false);

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 4000);
  }, []);

  async function handleExport(format) {
    if (exportPending.current) return;
    if (!data?.summaryKpis) {
      showToast("Chưa có dữ liệu báo cáo cho bộ lọc hiện tại để xuất file.", "error");
      return;
    }

    exportPending.current = true;
    setExporting(format);
    try {
      const blob = await reportApi.export(filters, format);
      const expectedMime =
        format === "excel"
          ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
          : "application/pdf";

      if (
        !(blob instanceof Blob) ||
        !blob.size ||
        (blob.type && blob.type !== expectedMime && blob.type !== "application/octet-stream")
      ) {
        if (blob instanceof Blob && blob.type?.includes("json")) {
          const text = await blob.text();
          const parsed = JSON.parse(text);
          throw new Error(parsed?.message || "Máy chủ chưa trả về tệp báo cáo hợp lệ.");
        }
        throw new Error("Máy chủ chưa trả về tệp báo cáo đúng định dạng.");
      }

      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = buildExportFilename(filters, format);
      document.body.append(link);
      link.click();
      link.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
      showToast(
        format === "excel"
          ? "Đã tải xuống báo cáo Excel (.xlsx) thành công!"
          : "Đã tải xuống báo cáo PDF (.pdf) thành công!",
        "success"
      );
    } catch (cause) {
      const msg = await extractBlobErrorMessage(
        cause,
        "Không xuất được báo cáo. Vui lòng thử lại."
      );
      showToast(msg, "error");
    } finally {
      exportPending.current = false;
      setExporting("");
    }
  }

  return (
    <section className="reports-page max-w-7xl mx-auto px-4 sm:px-6 py-4" aria-labelledby="reports-title">
      <Toast toast={toast} onClose={() => setToast(null)} />

      <header className="report-heading">
        <div>
          <h1 id="reports-title">Thống kê &amp; Báo cáo Tổng hợp (Phòng CTSV)</h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Theo dõi rủi ro tâm lý DASS-21, đề xuất khám chuyên sâu, hiệu suất lịch tư vấn và độ phủ BHYT.
          </p>
        </div>

        <div className="report-export-actions">
          {[
            ["excel", "Xuất Excel (.xlsx)"],
            ["pdf", "Xuất PDF (.pdf)"],
          ].map(([format, label]) => (
            <button
              key={format}
              type="button"
              className="button secondary"
              disabled={loading || Boolean(error || exporting)}
              onClick={() => handleExport(format)}
            >
              <FileDown size={16} aria-hidden="true" />
              <span>{exporting === format ? "Đang xuất…" : label}</span>
            </button>
          ))}
        </div>
      </header>

      <ReportFiltersBar filters={filters} onChange={setFilters} faculties={faculties} />

      {loading ? (
        <div className="report-card py-14 text-center text-sm text-slate-500" role="status">
          Đang tổng hợp số liệu 4 báo cáo…
        </div>
      ) : error ? (
        <div className="report-card py-10 text-center space-y-3">
          <p role="alert" className="text-sm font-semibold text-rose-700">
            {error}
          </p>
          <button
            className="button secondary mx-auto inline-flex items-center gap-1.5"
            onClick={reload}
            type="button"
          >
            <RefreshCw className="w-4 h-4" />
            <span>Thử lại</span>
          </button>
        </div>
      ) : (
        <>
          <ReportKpis report={data} />

          <div className="grid grid-cols-1 xl:grid-cols-2 gap-4 items-start">
            <Dass21RiskReportCard distribution={data?.dass21Distribution}
              highRiskStudents={data?.dass21Distribution?.highRiskStudents ?? data?.highRiskStudents} />
            <SpecialistReferralReportCard referrals={data?.specialistReferrals} />
            <AppointmentPerformanceReportCard performance={data?.appointmentPerformance} />
            <InsuranceReportCard
              stats={data?.healthInsuranceStats}
              rate={data?.summaryKpis?.insuranceCoverageRate}
            />
          </div>
        </>
      )}
    </section>
  );
}
