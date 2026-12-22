import { useState, useEffect, useMemo } from "react";
import { createPortal } from "react-dom";
import {
  X,
  User,
  FileText,
  FilePlus2,
  Printer,
  AlertCircle,
  Brain,
  Sparkles,
  ClipboardList,
  ChevronDown,
  ChevronUp,
} from "lucide-react";
import { medicalRecordApi } from "../../api/medicalRecordApi";
import { doctorMentalHealthApi } from "../../api/doctorMentalHealthApi";
import { formatVietnamDateTime } from "../../utils/dateTime";
import PatientOverviewWrapper from "../checkup/PatientOverviewWrapper";
import DassHistoryChart from "../checkup/DassHistoryChart";
import StudentMoodLogHistory from "../checkup/StudentMoodLogHistory";
import ExpertPreSessionBriefCard from "../mental-health/ExpertPreSessionBriefCard";
import TransferReferralPrintModal from "../checkup/TransferReferralPrintModal";

const CHECKUP_STATUS_META = {
  COMPLETED: {
    label: "Đã hoàn tất",
    className: "bg-emerald-50 text-emerald-700 border-emerald-200",
  },
  DRAFT: {
    label: "Bản nháp",
    className: "bg-amber-50 text-amber-700 border-amber-200",
  },
};

function getCheckupStatusMeta(status) {
  const key = String(status || "").toUpperCase();
  return (
    CHECKUP_STATUS_META[key] || {
      label: status || "Đang xử lý",
      className: "bg-slate-100 text-slate-600 border-slate-200",
    }
  );
}

/**
 * Drawer trượt bên phải xem Hồ sơ Tư vấn & Tâm lý toàn diện của Sinh viên cho Phòng CTSV (UC-13.C).
 * Bố cục 3 Tab (1 cột rộng thoáng) chuẩn Phương án B.
 */
export default function AdminStudentConsultDetailDrawer(props) {
  if (!props.isOpen || !props.appointment) return null;
  return <AdminStudentConsultDetailDrawerContent {...props} />;
}

function AdminStudentConsultDetailDrawerContent({ appointment, onClose }) {
  const studentId = appointment.studentId || appointment.student_id;
  const appointmentId = appointment.id;

  const [activeTab, setActiveTab] = useState("profile");
  const [moodPeriod, setMoodPeriod] = useState("MONTH");
  const [revision, setRevision] = useState(0);
  const [loading, setLoading] = useState(true);
  const [checkup, setCheckup] = useState(null);
  const [checkupNotice, setCheckupNotice] = useState(null);
  const [historyCheckups, setHistoryCheckups] = useState([]);
  const [expandedHistoryId, setExpandedHistoryId] = useState(null);
  const [mentalHealth, setMentalHealth] = useState(null);
  const [mentalHealthNotice, setMentalHealthNotice] = useState(null);
  const [printModalOpen, setPrintModalOpen] = useState(false);

  useEffect(() => {
    let active = true;

    const tasks = [
      appointmentId
        ? medicalRecordApi.getCheckupByAppointment(appointmentId)
        : Promise.resolve(null),
      studentId
        ? doctorMentalHealthApi.getStudentMentalHealthHistory(studentId, {
            period: moodPeriod,
          })
        : Promise.resolve(null),
      studentId
        ? medicalRecordApi.getStudentMedicalOverview(studentId)
        : Promise.resolve(null),
    ];

    Promise.allSettled(tasks)
      .then(([checkupRes, mentalRes, overviewRes]) => {
        if (!active) return;

        if (appointmentId) {
          if (checkupRes.status === "fulfilled") {
            setCheckup(checkupRes.value || null);
            setCheckupNotice(
              checkupRes.value
                ? null
                : "Chưa có phiếu tư vấn tâm lý cho lịch hẹn này."
            );
          } else {
            const status = checkupRes.reason?.response?.status;
            setCheckup(null);
            setCheckupNotice(
              status === 404
                ? "Chưa có phiếu tư vấn tâm lý cho lịch hẹn này."
                : status === 403
                ? "Tài khoản Phòng CTSV chưa được cấp quyền xem phiếu tư vấn từ Backend."
                : checkupRes.reason?.response?.data?.message ||
                  "Không thể tải phiếu tư vấn tâm lý."
            );
          }
        } else {
          setCheckup(null);
          setCheckupNotice(null);
        }

        if (mentalRes.status === "fulfilled") {
          setMentalHealth(mentalRes.value || null);
          setMentalHealthNotice(null);
        } else {
          const status = mentalRes.reason?.response?.status;
          setMentalHealth(null);
          setMentalHealthNotice(
            status === 403
              ? "Tài khoản Phòng CTSV chưa được cấp quyền xem lịch sử DASS-21/MoodLog từ Backend."
              : mentalRes.reason?.response?.data?.message ||
                "Không thể tải dữ liệu DASS-21 & Nhật ký tâm trạng."
          );
        }

        if (overviewRes.status === "fulfilled") {
          const list =
            overviewRes.value?.previousCheckups ??
            overviewRes.value?.recentCheckups;
          setHistoryCheckups(Array.isArray(list) ? list : []);
        } else {
          setHistoryCheckups([]);
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [appointmentId, studentId, moodPeriod, revision]);

  const sortedHistory = useMemo(() => {
    return [...historyCheckups].sort((a, b) => {
      const ta = Date.parse(a?.completedAt || a?.createdAt || a?.checkupDate || 0) || 0;
      const tb = Date.parse(b?.completedAt || b?.createdAt || b?.checkupDate || 0) || 0;
      return tb - ta;
    });
  }, [historyCheckups]);

  const otherHistoryCheckups = useMemo(() => {
    if (!checkup?.id) return sortedHistory;
    return sortedHistory.filter((item) => item.id !== checkup.id);
  }, [sortedHistory, checkup]);

  const totalCheckupCount = useMemo(() => {
    const ids = new Set();
    if (checkup?.id) ids.add(checkup.id);
    sortedHistory.forEach((item) => {
      if (item?.id != null) ids.add(item.id);
    });
    return ids.size;
  }, [checkup, sortedHistory]);

  const transferRecord = checkup?.transferRecord || null;
  const latestDass21 = mentalHealth?.latestDass21 || null;
  const latestAiAnalysis = latestDass21?.aiAnalysis || null;

  const fallbackStudentData = {
    studentName: appointment.studentName || checkup?.studentName || "Sinh viên",
    studentCode: appointment.studentCode || checkup?.studentCode || "—",
    className: appointment.className || checkup?.className || "—",
    facultyName: appointment.facultyName || checkup?.facultyName || "—",
    studentPhone: appointment.studentPhone || checkup?.studentPhone || "—",
    studentEmail: appointment.studentEmail || checkup?.studentEmail || "",
  };

  return createPortal(
    <div
      className="fixed inset-0 !m-0 z-[9999] flex justify-end bg-slate-900/50 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="admin-drawer-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="bg-[#EEF2F7] w-full max-w-4xl h-full flex flex-col shadow-2xl border-l border-slate-200 overflow-hidden">
        {/* HEADER */}
        <div className="px-6 py-4 bg-white border-b border-slate-200 flex items-center justify-between gap-3 shrink-0">
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-10 h-10 rounded-xl bg-blue-50 border border-blue-100 text-blue-600 flex items-center justify-center shrink-0">
              <User className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <h2
                id="admin-drawer-title"
                className="text-base font-bold text-slate-900 truncate m-0"
              >
                Hồ sơ Tư vấn Sinh viên · {fallbackStudentData.studentName}
              </h2>
              <p className="text-xs text-slate-500 mt-0.5 mb-0 tabular-nums">
                MSSV: <span className="font-mono font-semibold text-slate-700">{fallbackStudentData.studentCode}</span>
                {appointment.appointmentCode
                  ? ` · Mã lịch hẹn: ${appointment.appointmentCode}`
                  : ""}
                {appointment.doctorName
                  ? ` · Chuyên gia: ${appointment.doctorName}`
                  : ""}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            className="w-9 h-9 text-slate-400 hover:text-slate-700 hover:bg-slate-100 rounded-lg flex items-center justify-center shrink-0 transition-colors"
            aria-label="Đóng"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* THANH 3 TAB NGANG CHUẨN PHƯƠNG ÁN B */}
        <div className="px-6 py-3 bg-white border-b border-slate-200/80 shrink-0">
          <div
            className="flex flex-wrap items-center gap-1.5"
            role="tablist"
            aria-label="Phân mục hồ sơ sinh viên"
          >
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === "profile"}
              onClick={() => setActiveTab("profile")}
              className={`h-9 px-3.5 rounded-xl text-xs sm:text-sm font-semibold transition-all inline-flex items-center gap-1.5 ${
                activeTab === "profile"
                  ? "bg-blue-600 text-white shadow-sm"
                  : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
              }`}
            >
              <User className="w-4 h-4 shrink-0" />
              <span>Hồ sơ y tế &amp; Hành chính</span>
            </button>

            <button
              type="button"
              role="tab"
              aria-selected={activeTab === "ai"}
              onClick={() => setActiveTab("ai")}
              className={`h-9 px-3.5 rounded-xl text-xs sm:text-sm font-semibold transition-all inline-flex items-center gap-1.5 ${
                activeTab === "ai"
                  ? "bg-blue-600 text-white shadow-sm"
                  : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
              }`}
            >
              <Sparkles className="w-4 h-4 shrink-0" />
              <span>Phân tích AI &amp; Tâm lý</span>
            </button>

            <button
              type="button"
              role="tab"
              aria-selected={activeTab === "history"}
              onClick={() => setActiveTab("history")}
              className={`h-9 px-3.5 rounded-xl text-xs sm:text-sm font-semibold transition-all inline-flex items-center gap-1.5 ${
                activeTab === "history"
                  ? "bg-blue-600 text-white shadow-sm"
                  : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
              }`}
            >
              <ClipboardList className="w-4 h-4 shrink-0" />
              <span>Phiếu &amp; Lịch sử tư vấn</span>
              {!loading && totalCheckupCount > 0 && (
                <span
                  className={`px-2 py-0.5 rounded-full text-xs font-bold tabular-nums ${
                    activeTab === "history"
                      ? "bg-white/20 text-white"
                      : "bg-blue-100 text-blue-700"
                  }`}
                >
                  {totalCheckupCount}
                </span>
              )}
            </button>
          </div>
        </div>

        {/* BODY (1 CỘT FULL-WIDTH RỘNG THOÁNG) */}
        <div className="flex-1 overflow-y-auto p-6 space-y-5">
          {loading ? (
            <div className="py-20 flex flex-col items-center justify-center gap-3 text-slate-500 text-sm">
              <div className="w-8 h-8 border-4 border-blue-600 border-t-transparent rounded-full animate-spin" />
              <span>Đang nạp hồ sơ tư vấn &amp; sức khỏe tinh thần...</span>
            </div>
          ) : activeTab === "ai" ? (
            /* TAB 1: PHÂN TÍCH AI & TÂM LÝ */
            <div className="space-y-5">
              <ExpertPreSessionBriefCard
                analysis={latestAiAnalysis}
                appointmentReason={appointment?.reasonSymptoms}
                loading={false}
              />

              {mentalHealthNotice ? (
                <div className="p-4 bg-white rounded-2xl border border-slate-200/90 shadow-card text-sm text-slate-600 flex items-center gap-2.5">
                  <AlertCircle className="w-4 h-4 text-amber-500 shrink-0" />
                  <span>{mentalHealthNotice}</span>
                </div>
              ) : (
                <>
                  <DassHistoryChart
                    scoreTrend={mentalHealth?.dass21ScoreTrend || []}
                    latestResult={latestDass21}
                    loading={false}
                    error={null}
                    onRetry={() => setRevision((prev) => prev + 1)}
                  />
                  <StudentMoodLogHistory
                    moodHistory={mentalHealth?.moodHistory || null}
                    loading={false}
                    error={null}
                    onRetry={() => setRevision((prev) => prev + 1)}
                    period={moodPeriod}
                    onPeriodChange={setMoodPeriod}
                  />
                </>
              )}
            </div>
          ) : activeTab === "history" ? (
            /* TAB 2: PHIẾU & LỊCH SỬ TƯ VẤN */
            <div className="space-y-5">
              {/* Nếu mở từ lịch hẹn cụ thể (có appointmentId) -> hiện phiếu của lịch hẹn đó */}
              {appointmentId && (
                <section className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
                  <div className="px-5 py-3.5 border-b border-purple-100 bg-purple-50/70 flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2.5">
                      <div className="w-8 h-8 rounded-xl bg-white border border-purple-100 text-purple-600 flex items-center justify-center shrink-0">
                        <Brain className="w-4 h-4" />
                      </div>
                      <h3 className="text-[15px] font-bold text-purple-950 m-0">
                        Phiếu tư vấn của lịch hẹn này
                      </h3>
                    </div>
                    {checkup?.checkupCode && (
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-xs font-bold text-blue-700 tabular-nums">
                          {checkup.checkupCode}
                        </span>
                        <span
                          className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
                            getCheckupStatusMeta(checkup.status).className
                          }`}
                        >
                          {getCheckupStatusMeta(checkup.status).label}
                        </span>
                      </div>
                    )}
                  </div>

                  <div className="p-5 text-sm space-y-3.5">
                    {checkup ? (
                      <>
                        <div>
                          <span className="font-semibold text-slate-500 uppercase text-xs block mb-1">
                            Tình trạng / Biểu hiện tâm lý
                          </span>
                          <p className="text-slate-800 bg-slate-50 p-3.5 rounded-xl border border-slate-100 leading-relaxed">
                            {checkup.symptoms || "—"}
                          </p>
                        </div>
                        <div>
                          <span className="font-semibold text-slate-500 uppercase text-xs block mb-1">
                            Tóm tắt nội dung buổi tư vấn
                          </span>
                          <p className="text-slate-800 bg-slate-50 p-3.5 rounded-xl border border-slate-100 leading-relaxed">
                            {checkup.diagnosisNotes || "—"}
                          </p>
                        </div>
                        <div>
                          <span className="font-semibold text-slate-500 uppercase text-xs block mb-1">
                            Đề xuất hướng giải tỏa / hỗ trợ
                          </span>
                          <p className="text-slate-800 bg-slate-50 p-3.5 rounded-xl border border-slate-100 leading-relaxed">
                            {checkup.treatmentSuggestions || "—"}
                          </p>
                        </div>
                      </>
                    ) : (
                      <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 text-slate-500 flex items-center gap-2.5 text-sm">
                        <FileText className="w-4 h-4 text-slate-400 shrink-0" />
                        <span>{checkupNotice || "Chưa có dữ liệu phiếu tư vấn."}</span>
                      </div>
                    )}
                  </div>
                </section>
              )}

              {/* PHIẾU ĐỀ XUẤT KHÁM CHUYÊN SÂU (NẾU CÓ) */}
              {transferRecord && (
                <section className="bg-white rounded-2xl border border-indigo-200/90 shadow-card overflow-hidden">
                  <div className="px-5 py-3.5 border-b border-indigo-100 bg-indigo-50/70 flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2.5">
                      <div className="w-8 h-8 rounded-xl bg-white border border-indigo-100 text-indigo-600 flex items-center justify-center shrink-0">
                        <FilePlus2 className="w-4 h-4" />
                      </div>
                      <h3 className="text-[15px] font-bold text-indigo-950 m-0">
                        Phiếu Đề xuất Khám chuyên sâu ({transferRecord.recordCode})
                      </h3>
                    </div>
                    <button
                      type="button"
                      onClick={() => setPrintModalOpen(true)}
                      className="h-9 inline-flex items-center gap-1.5 px-3.5 text-xs font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-xs"
                    >
                      <Printer className="w-3.5 h-3.5" />
                      <span>Xem / In phiếu</span>
                    </button>
                  </div>
                  <div className="p-5 text-sm space-y-2.5">
                    <p>
                      <span className="text-slate-500">Cơ sở gợi ý:</span>{" "}
                      <strong className="text-slate-900">
                        {transferRecord.targetHospital}
                      </strong>
                    </p>
                    <p>
                      <span className="text-slate-500">Tình trạng hiện tại:</span>{" "}
                      <span className="text-slate-800">{transferRecord.currentCondition}</span>
                    </p>
                    <p>
                      <span className="text-slate-500">Lý do đề xuất:</span>{" "}
                      <span className="text-slate-800">{transferRecord.transferReason}</span>
                    </p>
                  </div>
                </section>
              )}

              {/* DANH SÁCH TOÀN BỘ PHIẾU TƯ VẤN / LỊCH SỬ CÁC PHIẾU TRƯỚC */}
              <section className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
                <div className="px-5 py-3.5 border-b border-slate-100 bg-slate-50/80 flex items-center justify-between gap-2">
                  <h3 className="text-[15px] font-bold text-slate-900 m-0">
                    {appointmentId
                      ? "Lịch sử các phiếu tư vấn trước"
                      : "Danh sách phiếu tư vấn tâm lý"}
                  </h3>
                  <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200/80 tabular-nums">
                    {otherHistoryCheckups.length} phiếu
                  </span>
                </div>

                {otherHistoryCheckups.length === 0 ? (
                  <div className="p-8 text-center text-sm text-slate-500">
                    {appointmentId
                      ? "Sinh viên chưa có phiếu tư vấn nào khác trước đó."
                      : "Sinh viên chưa có phiếu tư vấn tâm lý nào."}
                  </div>
                ) : (
                  <div className="p-4 space-y-3">
                    {otherHistoryCheckups.map((item) => {
                      const statusMeta = getCheckupStatusMeta(item.status);
                      const isExpanded = expandedHistoryId === item.id;
                      const timestamp = item.completedAt || item.createdAt || item.checkupDate;

                      return (
                        <div
                          key={item.id}
                          className={`rounded-xl border p-4 transition-colors ${
                            isExpanded
                              ? "border-blue-200 bg-blue-50/15"
                              : "border-slate-200/80 bg-white hover:border-slate-300"
                          }`}
                        >
                          <button
                            type="button"
                            onClick={() =>
                              setExpandedHistoryId(isExpanded ? null : item.id)
                            }
                            className="w-full text-left flex items-start justify-between gap-3"
                          >
                            <div className="space-y-1 min-w-0 flex-1">
                              <div className="flex flex-wrap items-center gap-2">
                                <span className="font-mono text-xs font-bold text-blue-700 tabular-nums">
                                  {item.checkupCode || `PK-${item.id}`}
                                </span>
                                <span
                                  className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border ${statusMeta.className}`}
                                >
                                  {statusMeta.label}
                                </span>
                                <span className="text-xs text-slate-500 tabular-nums">
                                  {formatVietnamDateTime(timestamp)}
                                </span>
                              </div>
                              {!isExpanded && (
                                <p className="text-sm text-slate-700 line-clamp-2 leading-relaxed">
                                  {item.diagnosisNotes ||
                                    item.symptoms ||
                                    item.treatmentSuggestions ||
                                    "Chưa có nội dung tóm tắt."}
                                </p>
                              )}
                            </div>
                            <span className="p-1.5 text-slate-400 shrink-0">
                              {isExpanded ? (
                                <ChevronUp className="w-4 h-4" />
                              ) : (
                                <ChevronDown className="w-4 h-4" />
                              )}
                            </span>
                          </button>

                          {isExpanded && (
                            <div className="mt-3 pt-3 border-t border-slate-100 space-y-2.5 text-sm">
                              <div>
                                <span className="text-xs font-semibold uppercase text-slate-500 block mb-0.5">
                                  Tình trạng / Biểu hiện tâm lý
                                </span>
                                <p className="text-slate-800 bg-slate-50 p-3 rounded-xl border border-slate-100 leading-relaxed">
                                  {item.symptoms || "—"}
                                </p>
                              </div>
                              <div>
                                <span className="text-xs font-semibold uppercase text-slate-500 block mb-0.5">
                                  Tóm tắt nội dung buổi tư vấn
                                </span>
                                <p className="text-slate-800 bg-slate-50 p-3 rounded-xl border border-slate-100 leading-relaxed">
                                  {item.diagnosisNotes || "—"}
                                </p>
                              </div>
                              <div>
                                <span className="text-xs font-semibold uppercase text-slate-500 block mb-0.5">
                                  Đề xuất hướng giải tỏa / hỗ trợ
                                </span>
                                <p className="text-slate-800 bg-slate-50 p-3 rounded-xl border border-slate-100 leading-relaxed">
                                  {item.treatmentSuggestions || "—"}
                                </p>
                              </div>
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>
            </div>
          ) : (
            /* TAB 3: HỒ SƠ Y TẾ & HÀNH CHÍNH */
            <PatientOverviewWrapper
              studentId={studentId}
              fallbackData={fallbackStudentData}
            />
          )}
        </div>

        {/* FOOTER */}
        <div className="px-6 py-3.5 bg-white border-t border-slate-200 flex justify-end shrink-0">
          <button
            type="button"
            onClick={onClose}
            className="h-10 px-5 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors"
          >
            Đóng hồ sơ
          </button>
        </div>
      </div>

      {checkup?.id && (
        <TransferReferralPrintModal
          isOpen={printModalOpen}
          onClose={() => setPrintModalOpen(false)}
          checkupId={checkup.id}
        />
      )}
    </div>,
    document.body
  );
}
