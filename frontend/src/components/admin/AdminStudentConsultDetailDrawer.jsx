import { useState, useEffect } from "react";
import { createPortal } from "react-dom";
import {
  X,
  User,
  FileText,
  FilePlus2,
  Printer,
  Lock,
  AlertCircle,
  Brain,
} from "lucide-react";
import { medicalRecordApi } from "../../api/medicalRecordApi";
import { doctorMentalHealthApi } from "../../api/doctorMentalHealthApi";
import PatientOverviewWrapper from "../checkup/PatientOverviewWrapper";
import DassHistoryChart from "../checkup/DassHistoryChart";
import StudentMoodLogHistory from "../checkup/StudentMoodLogHistory";
import ExpertPreSessionBriefCard from "../mental-health/ExpertPreSessionBriefCard";
import TransferReferralPrintModal from "../checkup/TransferReferralPrintModal";

/**
 * Drawer trượt bên phải xem Hồ sơ Tư vấn & Tâm lý toàn diện của Sinh viên (Read-only, không ẩn danh) cho Phòng CTSV (UC-13.C).
 */
export default function AdminStudentConsultDetailDrawer(props) {
  if (!props.isOpen || !props.appointment) return null;
  return <AdminStudentConsultDetailDrawerContent {...props} />;
}

function AdminStudentConsultDetailDrawerContent({ appointment, onClose }) {
  const studentId = appointment.studentId || appointment.student_id;
  const appointmentId = appointment.id;

  const [moodPeriod, setMoodPeriod] = useState("MONTH");
  const [revision, setRevision] = useState(0);
  const [loading, setLoading] = useState(true);
  const [checkup, setCheckup] = useState(null);
  const [checkupNotice, setCheckupNotice] = useState(null);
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
    ];

    Promise.allSettled(tasks)
      .then(([checkupRes, mentalRes]) => {
        if (!active) return;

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
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [appointmentId, studentId, moodPeriod, revision]);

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
    >
      <div className="bg-slate-50 w-full max-w-4xl h-full flex flex-col shadow-2xl border-l border-slate-200 overflow-hidden">
        {/* HEADER */}
        <div className="px-5 py-4 bg-white border-b border-slate-200 flex items-center justify-between gap-3 shrink-0">
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-10 h-10 rounded-xl bg-blue-100 text-blue-700 flex items-center justify-center shrink-0">
              <User className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <div className="flex items-center gap-2 flex-wrap">
                <h2
                  id="admin-drawer-title"
                  className="text-base font-bold text-slate-900 truncate"
                >
                  Hồ sơ Tư vấn Sinh viên · {fallbackStudentData.studentName}
                </h2>
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-slate-100 text-slate-700 border border-slate-200">
                  <Lock className="w-3 h-3" />
                  Chỉ đọc · Không ẩn danh
                </span>
              </div>
              <p className="text-xs text-slate-500">
                MSSV: <span className="font-mono font-semibold">{fallbackStudentData.studentCode}</span>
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
            className="p-2 text-slate-400 hover:text-slate-700 hover:bg-slate-100 rounded-lg"
            aria-label="Đóng"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* BODY */}
        <div className="flex-1 overflow-y-auto p-5 space-y-5">
          {loading ? (
            <div className="py-20 flex flex-col items-center justify-center gap-3 text-slate-500 text-sm">
              <div className="w-8 h-8 border-4 border-blue-600 border-t-transparent rounded-full animate-spin" />
              <span>Đang nạp hồ sơ tư vấn & sức khỏe tinh thần...</span>
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
              {/* CỘT TRÁI (5 cols): ĐỊNH DANH + HỒ SƠ THỂ CHẤT & BHYT + AI CARD */}
              <div className="lg:col-span-5 space-y-4">
                <PatientOverviewWrapper
                  studentId={studentId}
                  fallbackData={fallbackStudentData}
                />

                <ExpertPreSessionBriefCard
                  analysis={latestAiAnalysis}
                  appointmentReason={appointment?.reasonSymptoms}
                  loading={loading}
                />
              </div>

              {/* CỘT PHẢI (7 cols): PHIẾU TƯ VẤN, ĐỀ XUẤT KHÁM SÂU, DASS-21 & MOOD LOG */}
              <div className="lg:col-span-7 space-y-4">
                {/* 2. PHIẾU TƯ VẤN TÂM LÝ */}
                <section className="bg-white rounded-xl border border-slate-200/90 shadow-xs overflow-hidden">
                  <div className="px-4 py-3 border-b border-slate-100 bg-purple-50/50 flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <Brain className="w-4 h-4 text-purple-700" />
                      <h3 className="text-xs font-bold uppercase tracking-wider text-purple-950">
                        Phiếu tư vấn tâm lý
                      </h3>
                    </div>
                    {checkup?.checkupCode && (
                      <span className="font-mono text-xs font-bold text-blue-700">
                        {checkup.checkupCode} · {checkup.status}
                      </span>
                    )}
                  </div>

                  <div className="p-4 text-xs space-y-3">
                    {checkup ? (
                      <>
                        <div>
                          <span className="font-bold text-slate-500 uppercase text-[11px] block mb-0.5">
                            Tình trạng / Biểu hiện tâm lý
                          </span>
                          <p className="text-slate-800 bg-slate-50 p-2.5 rounded-lg border border-slate-100">
                            {checkup.symptoms || "—"}
                          </p>
                        </div>
                        <div>
                          <span className="font-bold text-slate-500 uppercase text-[11px] block mb-0.5">
                            Tóm tắt nội dung buổi tư vấn
                          </span>
                          <p className="text-slate-800 bg-slate-50 p-2.5 rounded-lg border border-slate-100">
                            {checkup.diagnosisNotes || "—"}
                          </p>
                        </div>
                        <div>
                          <span className="font-bold text-slate-500 uppercase text-[11px] block mb-0.5">
                            Đề xuất hướng giải tỏa / hỗ trợ
                          </span>
                          <p className="text-slate-800 bg-slate-50 p-2.5 rounded-lg border border-slate-100">
                            {checkup.treatmentSuggestions || "—"}
                          </p>
                        </div>
                      </>
                    ) : (
                      <div className="p-3 rounded-lg bg-slate-50 border border-slate-200 text-slate-500 flex items-center gap-2">
                        <FileText className="w-4 h-4 text-slate-400 shrink-0" />
                        <span>{checkupNotice || "Chưa có dữ liệu phiếu tư vấn."}</span>
                      </div>
                    )}
                  </div>
                </section>

                {/* PHIẾU ĐỀ XUẤT KHÁM CHUYÊN SÂU (NẾU CÓ) */}
                {transferRecord && (
                  <section className="bg-white rounded-xl border border-indigo-200/90 shadow-xs overflow-hidden">
                    <div className="px-4 py-3 border-b border-indigo-100 bg-indigo-50/50 flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <FilePlus2 className="w-4 h-4 text-indigo-700" />
                        <h3 className="text-xs font-bold uppercase tracking-wider text-indigo-950">
                          Phiếu Đề xuất Khám chuyên sâu ({transferRecord.recordCode})
                        </h3>
                      </div>
                      <button
                        type="button"
                        onClick={() => setPrintModalOpen(true)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-bold text-white bg-blue-600 hover:bg-blue-700 rounded-lg"
                      >
                        <Printer className="w-3.5 h-3.5" />
                        <span>Xem / In phiếu</span>
                      </button>
                    </div>
                    <div className="p-4 text-xs space-y-2">
                      <p>
                        <span className="text-slate-500">Cơ sở gợi ý:</span>{" "}
                        <strong className="text-slate-800">
                          {transferRecord.targetHospital}
                        </strong>
                      </p>
                      <p>
                        <span className="text-slate-500">Tình trạng hiện tại:</span>{" "}
                        <span className="text-slate-700">
                          {transferRecord.currentCondition}
                        </span>
                      </p>
                      <p>
                        <span className="text-slate-500">Lý do đề xuất:</span>{" "}
                        <span className="text-slate-700">
                          {transferRecord.transferReason}
                        </span>
                      </p>
                    </div>
                  </section>
                )}

                {/* 3. DASS-21 & NHẬT KÝ TÂM TRẠNG */}
                {mentalHealthNotice ? (
                  <div className="p-4 bg-white rounded-xl border border-slate-200 text-xs text-slate-600 flex items-center gap-2">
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
            </div>
          )}
        </div>

        {/* FOOTER */}
        <div className="px-5 py-3 bg-white border-t border-slate-200 flex justify-end shrink-0">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 text-xs font-semibold text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-lg"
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
