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

const DASS_KPI_ITEMS = [
  {
    key: "totalStudents",
    label: "Tổng sinh viên",
    Icon: Users,
    hint: "Trong phạm vi đã chọn",
    tileClass: "bg-blue-50/60 border-blue-200/70",
    iconClass: "bg-blue-100/90 text-blue-600",
    valueClass: "text-slate-900",
  },
  {
    key: "totalDass21Tests",
    label: "Lượt đánh giá DASS-21",
    Icon: Activity,
    hint: "Số lượt làm bài trong kỳ",
    tileClass: "bg-indigo-50/60 border-indigo-200/70",
    iconClass: "bg-indigo-100/90 text-indigo-600",
    valueClass: "text-indigo-700",
  },
  {
    key: "highRiskStudentCount",
    label: "Mức Nặng / Rất nặng",
    Icon: TriangleAlert,
    hint: "Sinh viên cần quan tâm ưu tiên",
    tileClass: "bg-rose-50/70 border-rose-200/80 border-l-4 border-l-rose-500 sm:col-span-2",
    iconClass: "bg-rose-100/90 text-rose-600",
    valueClass: "text-rose-600",
  },
];

const SERVICE_KPI_ITEMS = [
  {
    key: "totalAppointments",
    label: "Tổng lịch hẹn",
    Icon: CalendarDays,
    tileClass: "bg-sky-50/60 border-sky-200/70",
    iconClass: "bg-sky-100/90 text-sky-600",
    valueClass: "text-slate-900",
  },
  {
    key: "noShowRate",
    label: "Tỷ lệ vắng mặt",
    Icon: Clock3,
    percent: true,
    tileClass: "bg-amber-50/60 border-amber-200/70",
    iconClass: "bg-amber-100/90 text-amber-600",
    valueClass: "text-amber-700",
  },
  {
    key: "totalSpecialistReferrals",
    label: "Đề xuất khám sâu",
    Icon: FilePlus2,
    hint: "Phiếu khám chuyên khoa",
    tileClass: "bg-purple-50/60 border-purple-200/70",
    iconClass: "bg-purple-100/90 text-purple-600",
    valueClass: "text-purple-700",
  },
  {
    key: "insuranceCoverageRate",
    label: "Tỷ lệ phủ BHYT",
    Icon: ShieldCheck,
    percent: true,
    tileClass: "bg-emerald-50/60 border-emerald-200/70",
    iconClass: "bg-emerald-100/90 text-emerald-600",
    valueClass: "text-emerald-700",
  },
];

const numberFormatter = new Intl.NumberFormat("vi-VN");

function KpiMetricTile({ item, value, hint }) {
  const { label, Icon, percent, tileClass, iconClass, valueClass } = item;
  return (
    <div
      className={`rounded-xl border p-3.5 transition-all duration-200 hover:shadow-xs flex items-start gap-3 ${tileClass}`}
    >
      <div className={`w-9 h-9 rounded-xl flex items-center justify-center shrink-0 ${iconClass}`}>
        <Icon className="w-4 h-4" aria-hidden="true" />
      </div>
      <div className="min-w-0">
        <dt className="text-xs font-medium text-slate-600 truncate">{label}</dt>
        <dd className={`text-2xl font-bold tabular-nums leading-tight mt-0.5 ${valueClass}`}>
          {value == null ? "—" : `${numberFormatter.format(value)}${percent ? "%" : ""}`}
        </dd>
        <dd className="text-xs text-slate-500 mt-0.5 truncate">{hint}</dd>
      </div>
    </div>
  );
}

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
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
      {/* Nhóm 1: Quy mô & Sàng lọc DASS-21 */}
      <section className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
        <div className="px-5 py-3.5 border-b border-indigo-100 bg-gradient-to-r from-blue-50/80 to-indigo-50/50 flex items-center gap-2.5">
          <div className="w-8 h-8 rounded-xl bg-white border border-indigo-100 text-indigo-600 shadow-xs flex items-center justify-center shrink-0">
            <Activity className="w-4 h-4" aria-hidden="true" />
          </div>
          <h2 className="text-sm font-bold text-indigo-950">
            Quy mô &amp; Sàng lọc DASS-21
          </h2>
        </div>
        <dl className="p-4 grid grid-cols-1 sm:grid-cols-2 gap-3 m-0">
          {DASS_KPI_ITEMS.map((item) => (
            <KpiMetricTile
              key={item.key}
              item={item}
              value={summary[item.key]}
              hint={item.hint ?? dynamicHints[item.key]}
            />
          ))}
        </dl>
      </section>

      {/* Nhóm 2: Hiệu suất Tư vấn & Độ phủ BHYT */}
      <section className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
        <div className="px-5 py-3.5 border-b border-emerald-100 bg-gradient-to-r from-emerald-50/80 to-sky-50/50 flex items-center gap-2.5">
          <div className="w-8 h-8 rounded-xl bg-white border border-emerald-100 text-emerald-600 shadow-xs flex items-center justify-center shrink-0">
            <ShieldCheck className="w-4 h-4" aria-hidden="true" />
          </div>
          <h2 className="text-sm font-bold text-emerald-950">
            Hiệu suất Tư vấn &amp; Độ phủ BHYT
          </h2>
        </div>
        <dl className="p-4 grid grid-cols-1 sm:grid-cols-2 gap-3 m-0">
          {SERVICE_KPI_ITEMS.map((item) => (
            <KpiMetricTile
              key={item.key}
              item={item}
              value={summary[item.key]}
              hint={item.hint ?? dynamicHints[item.key]}
            />
          ))}
        </dl>
      </section>
    </div>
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

          {/* Đan xen 1 cột full-width -> 2 cột cân đối -> 1 cột full-width */}
          <div className="space-y-6">
            {/* Hàng 1 (1 cột full-width): Phân bố mức độ DASS-21 */}
            <div className="grid grid-cols-1">
              <Dass21RiskReportCard
                distribution={data?.dass21Distribution}
                highRiskStudents={
                  data?.dass21Distribution?.highRiskStudents ?? data?.highRiskStudents
                }
              />
            </div>

            {/* Hàng 2 (2 cột cân đối): Đề xuất khám chuyên sâu + Hiệu suất lịch hẹn & Vắng mặt */}
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 items-start">
              <SpecialistReferralReportCard referrals={data?.specialistReferrals} />
              <AppointmentPerformanceReportCard performance={data?.appointmentPerformance} />
            </div>

            {/* Hàng 3 (1 cột full-width): Độ phủ bảo hiểm y tế */}
            <div className="grid grid-cols-1">
              <InsuranceReportCard
                stats={data?.healthInsuranceStats}
                rate={data?.summaryKpis?.insuranceCoverageRate}
              />
            </div>
          </div>
        </>
      )}
    </section>
  );
}
