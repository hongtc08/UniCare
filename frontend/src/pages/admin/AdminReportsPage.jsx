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
  {
    key: "totalStudents",
    label: "Tổng sinh viên",
    Icon: Users,
    hint: "Trong phạm vi đã chọn",
    cardClass: "border-t-blue-500 bg-gradient-to-br from-white via-white to-blue-50/70",
    iconClass: "bg-blue-100/80 text-blue-600",
    valueClass: "text-slate-900",
  },
  {
    key: "totalDass21Tests",
    label: "Lượt đánh giá DASS-21",
    Icon: Activity,
    hint: "Số lượt làm bài trong kỳ",
    cardClass: "border-t-indigo-500 bg-gradient-to-br from-white via-white to-indigo-50/70",
    iconClass: "bg-indigo-100/80 text-indigo-600",
    valueClass: "text-indigo-700",
  },
  {
    key: "highRiskStudentCount",
    label: "Mức Nặng / Rất nặng",
    Icon: TriangleAlert,
    hint: "Sinh viên cần quan tâm",
    cardClass: "border-t-rose-500 bg-gradient-to-br from-white via-white to-rose-50/70",
    iconClass: "bg-rose-100/80 text-rose-600",
    valueClass: "text-rose-600",
  },
  {
    key: "totalAppointments",
    label: "Tổng lịch hẹn",
    Icon: CalendarDays,
    cardClass: "border-t-sky-500 bg-gradient-to-br from-white via-white to-sky-50/70",
    iconClass: "bg-sky-100/80 text-sky-600",
    valueClass: "text-slate-900",
  },
  {
    key: "noShowRate",
    label: "Tỷ lệ vắng mặt",
    Icon: Clock3,
    percent: true,
    cardClass: "border-t-amber-500 bg-gradient-to-br from-white via-white to-amber-50/70",
    iconClass: "bg-amber-100/80 text-amber-600",
    valueClass: "text-amber-700",
  },
  {
    key: "totalSpecialistReferrals",
    label: "Đề xuất khám sâu",
    Icon: FilePlus2,
    hint: "Phiếu khám chuyên khoa",
    cardClass: "border-t-purple-500 bg-gradient-to-br from-white via-white to-purple-50/70",
    iconClass: "bg-purple-100/80 text-purple-600",
    valueClass: "text-purple-700",
  },
  {
    key: "insuranceCoverageRate",
    label: "Tỷ lệ phủ BHYT",
    Icon: ShieldCheck,
    percent: true,
    cardClass: "border-t-emerald-500 bg-gradient-to-br from-white via-white to-emerald-50/70",
    iconClass: "bg-emerald-100/80 text-emerald-600",
    valueClass: "text-emerald-700",
  },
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
    <dl className="grid grid-cols-2 lg:grid-cols-4 gap-4">
      {KPI_CONFIG.map(({ key, label, Icon, percent, hint, cardClass, iconClass, valueClass }) => {
        const value = summary[key];
        return (
          <div
            key={key}
            className={`rounded-2xl border border-slate-200/90 border-t-[3px] p-4 shadow-card hover:-translate-y-0.5 hover:shadow-md transition-all duration-200 flex items-start gap-3.5 ${cardClass}`}
          >
            <div className={`w-10 h-10 rounded-xl flex items-center justify-center shrink-0 ${iconClass}`}>
              <Icon className="w-5 h-5" aria-hidden="true" />
            </div>
            <div className="min-w-0">
              <dt className="text-xs font-medium text-slate-600 truncate">{label}</dt>
              <dd className={`text-2xl font-bold tabular-nums leading-tight mt-1 ${valueClass}`}>
                {value == null
                  ? "—"
                  : `${numberFormatter.format(value)}${percent ? "%" : ""}`}
              </dd>
              <dd className="text-xs text-slate-500 mt-1 truncate">
                {hint ?? dynamicHints[key]}
              </dd>
            </div>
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
    <section className="w-full max-w-[1440px] mx-auto space-y-5" aria-labelledby="reports-title">
      <Toast toast={toast} onClose={() => setToast(null)} />

      <header className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 id="reports-title" className="text-2xl font-bold text-slate-900 tracking-tight">
            Thống kê &amp; Báo cáo Tổng hợp (Phòng CTSV)
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Theo dõi rủi ro tâm lý DASS-21, đề xuất khám chuyên sâu, hiệu suất lịch tư vấn và độ phủ BHYT.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5 self-start sm:self-auto">
          <button
            type="button"
            disabled={loading || Boolean(error || exporting)}
            onClick={() => handleExport("excel")}
            className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-emerald-700 bg-emerald-50/70 hover:bg-emerald-100/80 border border-emerald-200 rounded-xl transition-all duration-200 disabled:opacity-50"
          >
            <FileDown className="w-4 h-4 text-emerald-600" aria-hidden="true" />
            <span>{exporting === "excel" ? "Đang xuất…" : "Xuất Excel (.xlsx)"}</span>
          </button>
          <button
            type="button"
            disabled={loading || Boolean(error || exporting)}
            onClick={() => handleExport("pdf")}
            className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta transition-all duration-200 disabled:opacity-50"
          >
            <FileDown className="w-4 h-4" aria-hidden="true" />
            <span>{exporting === "pdf" ? "Đang xuất…" : "Xuất PDF (.pdf)"}</span>
          </button>
        </div>
      </header>

      <ReportFiltersBar filters={filters} onChange={setFilters} faculties={faculties} />

      {loading ? (
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card py-14 text-center text-sm text-slate-500" role="status">
          Đang tổng hợp số liệu 4 báo cáo…
        </div>
      ) : error ? (
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card py-10 text-center space-y-3">
          <p role="alert" className="text-sm font-semibold text-rose-700">
            {error}
          </p>
          <button
            className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl mx-auto inline-flex items-center gap-1.5"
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

          <div className="grid grid-cols-1 xl:grid-cols-2 gap-6 items-start">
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
