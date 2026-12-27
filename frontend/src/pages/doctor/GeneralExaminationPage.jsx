import { useCallback, useState, useEffect } from "react";
import { useParams, useSearchParams, useNavigate, useLocation } from "react-router-dom";
import {
  ArrowLeft,
  ArrowRight,
  Lock,
  Clock,
  Clock3,
  AlertCircle,
  Save,
  CheckCircle2,
  FilePlus2,
  Printer,
  Building2,
  Sparkles,
  FileEdit,
  BarChart3,
} from "lucide-react";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import { medicalRecordApi, CHECKUP_TYPES } from "../../api/medicalRecordApi";
import { doctorMentalHealthApi } from "../../api/doctorMentalHealthApi";
import Toast from "../../components/common/Toast";
import GeneralCheckupForm from "../../components/checkup/GeneralCheckupForm";
import PatientOverviewWrapper from "../../components/checkup/PatientOverviewWrapper";
import CompleteCheckupModal from "../../components/checkup/CompleteCheckupModal";
import TransferRecordModal from "../../components/checkup/TransferRecordModal";
import TransferReferralPrintModal from "../../components/checkup/TransferReferralPrintModal";
import DassHistoryChart from "../../components/checkup/DassHistoryChart";
import StudentMoodLogHistory from "../../components/checkup/StudentMoodLogHistory";
import ExpertPreSessionBriefCard from "../../components/mental-health/ExpertPreSessionBriefCard";
import MoodPressureChart from "../../components/mental-health/MoodPressureChart";
import { validateCheckupForm } from "../../utils/checkupValidation";
import {
  getCheckupEditLockState,
  isCheckupExpiredApiError,
} from "../../utils/checkupLock";

export default function GeneralExaminationPage() {
  const { id: pathId } = useParams();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();

  // Params từ URL
  const appointmentId = searchParams.get("appointmentId");
  const studentIdParam = searchParams.get("studentId");
  const backTarget = location.state?.from || (pathId ? "/medical-records" : "/medical-list");
  const backTitle = backTarget === "/medical-records"
    ? "Quay lại hồ sơ tư vấn"
    : "Quay lại lịch tư vấn hôm nay";

  // State quản lý phiếu tư vấn tâm lý
  const [activeRightTab, setActiveRightTab] = useState("overview");
  const [checkupId, setCheckupId] = useState(pathId ? Number(pathId) : null);
  const [checkupDetail, setCheckupDetail] = useState(null);
  const [appointmentData, setAppointmentData] = useState(null);
  const [studentOverview, setStudentOverview] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [errors, setErrors] = useState({});
  const [toast, setToast] = useState(null);

  // States chống bấm đúp & Modal
  const [isSavingDraft, setIsSavingDraft] = useState(false);
  const [isCompleting, setIsCompleting] = useState(false);
  const [confirmModalOpen, setConfirmModalOpen] = useState(false);
  const [transferModalOpen, setTransferModalOpen] = useState(false);
  const [isSubmittingTransfer, setIsSubmittingTransfer] = useState(false);
  const [transferApiError, setTransferApiError] = useState(null);
  const [printModalOpen, setPrintModalOpen] = useState(false);

  // State lịch sử DASS-21 & Nhật ký tâm trạng
  const [moodPeriod, setMoodPeriod] = useState("MONTH");
  const [pressureView, setPressureView] = useState("average");

  // Form state tư vấn tâm lý (Khớp với Create/UpdateMedicalCheckupRequest DTO)
  const [formData, setFormData] = useState({
    checkupType: CHECKUP_TYPES.PSYCHOLOGICAL,
    symptoms: "",
    treatmentSuggestions: "",
    diagnosisNotes: "",
    priorityLevel: "",
    schoolSupportSuggestion: "",
  });

  // Trạng thái phiếu tư vấn: DRAFT hoặc COMPLETED
  const [status, setStatus] = useState("DRAFT");
  const [serverLockedExpired, setServerLockedExpired] = useState(false);
  const [serverLockMessage, setServerLockMessage] = useState("");

  const lockSource = {
    ...(appointmentData || {}),
    ...(checkupDetail || {}),
  };
  const lockInfo = getCheckupEditLockState(lockSource);
  const isCompleted = status === "COMPLETED";
  const isExpiredLocked = !isCompleted && (lockInfo.isExpired || serverLockedExpired);
  const isReadOnly = isCompleted || isExpiredLocked;

  const showToast = (message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 4000);
  };

  const handleFormChange = (field, value) => {
    if (isReadOnly) return;
    setFormData((prev) => ({
      ...prev,
      [field]: value,
    }));

    if (errors[field]) {
      setErrors((prev) => {
        const next = { ...prev };
        delete next[field];
        return next;
      });
    }
  };

  // Nạp dữ liệu ban đầu
  useEffect(() => {
    let active = true;

    async function initializeCheckup() {
      if (!pathId && !appointmentId && !studentIdParam) {
        navigate("/medical-list", { replace: true, state: { notice: "Vui lòng chọn một lịch hẹn để lập phiếu tư vấn" } });
        return;
      }
      try {
        // 1. Nạp dữ liệu phiếu tư vấn nếu có ID trên path param (/doctor/checkups/:id)
        if (pathId) {
          const detail = await medicalRecordApi.getCheckupDetail(pathId);
          if (active && detail) {
            setCheckupId(detail.id);
            setCheckupDetail(detail);
            setStatus(detail.status || "DRAFT");
            setFormData({
              checkupType: CHECKUP_TYPES.PSYCHOLOGICAL,
              symptoms: detail.symptoms || "",
              treatmentSuggestions: detail.treatmentSuggestions || "",
              diagnosisNotes: detail.diagnosisNotes || "",
              priorityLevel: detail.priorityLevel || "",
              schoolSupportSuggestion: detail.schoolSupportSuggestion || "",
            });
            // Nếu DTO phiếu khám chưa có mốc giờ ca khám, tải thêm appointment để kiểm tra quá hạn
            const hasTiming =
              typeof detail.editable === "boolean" ||
              Boolean(detail.editDeadline) ||
              Boolean(detail.shiftDate && detail.endTime);
            if (!hasTiming && detail.appointmentId) {
              try {
                const appt = await medicalRecordApi.getAppointmentById(detail.appointmentId);
                if (active && appt) setAppointmentData(appt);
              } catch {
                // Không làm gián đoạn việc xem phiếu nếu không lấy được chi tiết lịch hẹn
              }
            }
          }
          return;
        }

        // 2. Nếu mở từ lịch hẹn (appointmentId), kiểm tra xem lịch hẹn đã có phiếu tư vấn chưa
        if (appointmentId) {
          try {
            const existing = await medicalRecordApi.getCheckupByAppointment(appointmentId);
            if (active && existing) {
              setCheckupId(existing.id);
              setCheckupDetail(existing);
              setStatus(existing.status || "DRAFT");
              setFormData({
                checkupType: CHECKUP_TYPES.PSYCHOLOGICAL,
                symptoms: existing.symptoms || "",
                treatmentSuggestions: existing.treatmentSuggestions || "",
                diagnosisNotes: existing.diagnosisNotes || "",
                priorityLevel: existing.priorityLevel || "",
                schoolSupportSuggestion: existing.schoolSupportSuggestion || "",
              });
              const hasTiming =
                typeof existing.editable === "boolean" ||
                Boolean(existing.editDeadline) ||
                Boolean(existing.shiftDate && existing.endTime);
              if (!hasTiming) {
                try {
                  const appt = await medicalRecordApi.getAppointmentById(appointmentId);
                  if (active && appt) setAppointmentData(appt);
                } catch {
                  // Bỏ qua nếu không tải được lịch hẹn bổ sung
                }
              }
              return;
            }
          } catch (err) {
            // BẮT BUỘC: catch lỗi êm nếu backend trả về 404 (chưa tạo phiếu cho lịch hẹn này)
            const isNotFound =
              err?.response?.status === 404 ||
              err?.status === 404 ||
              String(err?.message || "").includes("Không tìm thấy");

            if (!isNotFound) {
              console.warn("Lỗi kiểm tra phiếu tư vấn theo lịch hẹn:", err);
            }
          }

          // Tải thông tin lịch hẹn để điền trước thông tin sinh viên & vấn đề tâm lý
          try {
            const appt = await medicalRecordApi.getAppointmentById(appointmentId);
            if (active && appt) {
              setAppointmentData(appt);
              setFormData((prev) => ({
                ...prev,
                checkupType: CHECKUP_TYPES.PSYCHOLOGICAL,
                symptoms: prev.symptoms || appt.reasonSymptoms || "",
              }));
            }
          } catch (err) {
            console.warn("Không thể tải chi tiết lịch hẹn ban đầu:", err);
          }
        }

        if (active) {
          setStatus("DRAFT");
        }
      } catch (err) {
        if (!active) return;
        console.error("Lỗi nạp dữ liệu phiếu tư vấn:", err);
        setError(
          err?.response?.data?.message ||
            err?.message ||
            "Không thể tải thông tin phiếu tư vấn tâm lý."
        );
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }

    initializeCheckup();

    return () => {
      active = false;
    };
  }, [pathId, appointmentId, studentIdParam, navigate]);

  const effectiveStudentId =
    checkupDetail?.studentId ||
    appointmentData?.studentId ||
    (studentIdParam ? Number(studentIdParam) : null);

  // The summary is scoped to the student; changing the mood range only reloads mood logs.
  const loadMentalHealth = useCallback((signal) => effectiveStudentId
    ? doctorMentalHealthApi.getStudentMentalHealthHistory(effectiveStudentId, { period: "MONTH" }, signal)
    : Promise.resolve(null), [effectiveStudentId]);
  const mentalHealth = useAppointmentQuery(loadMentalHealth);
  const mentalHealthData = mentalHealth.data;
  const mentalHealthLoading = Boolean(effectiveStudentId) && mentalHealth.loading;
  const mentalHealthError = mentalHealth.error;

  const loadMood = useCallback((signal) => effectiveStudentId
    ? doctorMentalHealthApi.getStudentMoodLogs(effectiveStudentId, { period: moodPeriod }, signal)
    : Promise.resolve(null), [effectiveStudentId, moodPeriod]);
  const moodHistory = useAppointmentQuery(loadMood);
  const handleRetryMentalHealth = mentalHealth.reload;

  const fallbackStudentData = {
    studentName: checkupDetail?.studentName || appointmentData?.studentName || "",
    studentCode: checkupDetail?.studentCode || appointmentData?.studentCode || "",
    className: checkupDetail?.className || appointmentData?.className || "",
    facultyName: checkupDetail?.facultyName || appointmentData?.facultyName || "",
    studentPhone: checkupDetail?.studentPhone || appointmentData?.studentPhone || "",
    studentEmail: checkupDetail?.studentEmail || appointmentData?.studentEmail || "",
  };

  const buildPayload = (targetStatus) => ({
    appointmentId: appointmentId
      ? Number(appointmentId)
      : checkupDetail?.appointmentId
      ? Number(checkupDetail.appointmentId)
      : undefined,
    checkupType: CHECKUP_TYPES.PSYCHOLOGICAL,
    symptoms: formData.symptoms?.trim() || null,
    treatmentSuggestions: formData.treatmentSuggestions?.trim() || null,
    diagnosisNotes: formData.diagnosisNotes?.trim() || null,
    priorityLevel: formData.priorityLevel || null,
    schoolSupportSuggestion: formData.schoolSupportSuggestion?.trim() || null,
    status: targetStatus,
  });

  // LUỒNG 1: LƯU NHÁP (DRAFT)
  const handleSaveDraft = async () => {
    if (isReadOnly || isSavingDraft || isCompleting) return;

    try {
      setIsSavingDraft(true);
      setError(null);

      const payload = buildPayload("DRAFT");

      let targetId = checkupId;
      let latestDetail = null;
      if (!targetId) {
        const created = await medicalRecordApi.createCheckup(payload);
        targetId = created.id;
        latestDetail = created;
        setCheckupId(targetId);
        setCheckupDetail(created);
        navigate(`/doctor/checkups/${targetId}`, { replace: true, state: location.state });
      } else {
        const updated = await medicalRecordApi.updateCheckup(targetId, payload);
        latestDetail = updated;
        setCheckupDetail(updated);
      }

      setCheckupDetail(latestDetail);
      setStatus("DRAFT");
      showToast("Đã lưu nháp phiếu tư vấn tâm lý thành công!", "success");
    } catch (err) {
      console.error("Lỗi khi lưu nháp phiếu tư vấn:", err);
      const msg =
        err?.response?.data?.message || err?.message || "Không thể lưu nháp phiếu tư vấn.";
      if (isCheckupExpiredApiError(err)) {
        setServerLockedExpired(true);
        setServerLockMessage(msg);
      } else {
        setError(msg);
      }
      showToast(msg, "error");
    } finally {
      setIsSavingDraft(false);
    }
  };

  // LUỒNG 2: MỞ MODAL XÁC NHẬN HOÀN TẤT BUỔI TƯ VẤN
  const handleOpenCompleteModal = () => {
    if (isReadOnly || isSavingDraft || isCompleting) return;

    const formVal = validateCheckupForm(formData, true);
    const nextErrors = { ...(formVal.errors || {}) };
    if (!String(formData.priorityLevel || "").trim()) {
      nextErrors.priorityLevel =
        "Vui lòng chọn mức độ ưu tiên hỗ trợ trước khi hoàn tất phiếu tư vấn tâm lý";
    }
    if (Object.keys(nextErrors).length > 0) {
      setErrors(nextErrors);
      setActiveRightTab("record");
      showToast(
        nextErrors.priorityLevel && formVal.isValid
          ? "Vui lòng chọn mức độ ưu tiên hỗ trợ trước khi hoàn tất."
          : "Vui lòng điền đầy đủ nội dung bắt buộc và chọn mức độ ưu tiên trước khi hoàn tất.",
        "error"
      );
      return;
    }

    setErrors({});
    setConfirmModalOpen(true);
  };

  // LUỒNG 3: XÁC NHẬN HOÀN TẤT TRONG MODAL
  const handleConfirmComplete = async () => {
    try {
      setIsCompleting(true);
      setError(null);

      const draftPayload = buildPayload("DRAFT");

      let targetId = checkupId;
      if (!targetId) {
        const created = await medicalRecordApi.createCheckup(draftPayload);
        targetId = created.id;
        setCheckupId(targetId);
      }

      const completed = await medicalRecordApi.updateCheckup(targetId, {
        ...draftPayload,
        status: "COMPLETED",
      });

      setCheckupId(targetId);
      setCheckupDetail(completed);
      setStatus("COMPLETED");
      setConfirmModalOpen(false);

      showToast(
        "Hoàn tất buổi tư vấn thành công! Phiếu tư vấn đã được chuyển sang chế độ Chỉ đọc.",
        "success"
      );
      navigate(`/doctor/checkups/${targetId}`, { replace: true, state: location.state });
    } catch (err) {
      console.error("Lỗi khi hoàn tất buổi tư vấn:", err);
      const msg =
        err?.response?.data?.message || err?.message || "Không thể hoàn tất buổi tư vấn.";
      if (isCheckupExpiredApiError(err)) {
        setServerLockedExpired(true);
        setServerLockMessage(msg);
      } else {
        setError(msg);
      }
      showToast(msg, "error");
      setConfirmModalOpen(false);
    } finally {
      setIsCompleting(false);
    }
  };

  // LUỒNG 4: LẬP PHIẾU ĐỀ XUẤT KHÁM CHUYÊN SÂU
  const handleOpenTransferModal = () => {
    if (isReadOnly || isSavingDraft || isCompleting || isSubmittingTransfer) return;
    setTransferApiError(null);
    setTransferModalOpen(true);
  };

  const handleConfirmTransfer = async (transferPayload) => {
    try {
      setIsSubmittingTransfer(true);
      setTransferApiError(null);
      setError(null);

      let targetId = checkupId;
      if (!targetId) {
        const created = await medicalRecordApi.createCheckup(buildPayload("DRAFT"));
        targetId = created.id;
        setCheckupId(targetId);
      }

      const transferred = await medicalRecordApi.createTransferRecord(targetId, transferPayload);

      setCheckupId(targetId);
      setCheckupDetail(transferred);
      setStatus(transferred.status || "COMPLETED");
      setFormData((prev) => ({
        ...prev,
        symptoms: transferred.symptoms || prev.symptoms,
        diagnosisNotes: transferred.diagnosisNotes || prev.diagnosisNotes,
        treatmentSuggestions: transferred.treatmentSuggestions || prev.treatmentSuggestions,
        priorityLevel: transferred.priorityLevel || prev.priorityLevel || "HIGH",
        schoolSupportSuggestion:
          transferred.schoolSupportSuggestion ?? prev.schoolSupportSuggestion,
      }));
      setTransferModalOpen(false);
      showToast(
        "Lập phiếu đề xuất khám chuyên sâu thành công! Buổi tư vấn đã được hoàn tất và khóa chỉ đọc.",
        "success"
      );
      navigate(`/doctor/checkups/${targetId}`, { replace: true, state: location.state });
      setPrintModalOpen(true);
    } catch (err) {
      console.error("Lỗi khi lập phiếu đề xuất khám chuyên sâu:", err);
      const msg =
        err?.response?.data?.message ||
        err?.message ||
        "Không thể lập phiếu đề xuất khám chuyên sâu.";
      if (isCheckupExpiredApiError(err)) {
        setServerLockedExpired(true);
        setServerLockMessage(msg);
        setTransferModalOpen(false);
      } else {
        setTransferApiError(msg);
      }
      showToast(msg, "error");
    } finally {
      setIsSubmittingTransfer(false);
    }
  };

  const transferRecord = checkupDetail?.transferRecord || null;
  const hasTransferRecord = Boolean(transferRecord);
  const latestDass21 = mentalHealthData?.latestDass21 || null;
  const latestAiAnalysis = latestDass21?.aiAnalysis || null;

  return (
    <div className="w-full max-w-[1440px] mx-auto space-y-5">
      <Toast toast={toast} onClose={() => setToast(null)} />

      {/* HEADER & THANH ĐIỀU HƯỚNG */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-200/90">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => navigate(backTarget)}
            className="w-10 h-10 bg-white border border-slate-200/90 text-slate-600 hover:text-slate-900 hover:bg-slate-50 rounded-xl shadow-xs flex items-center justify-center transition-colors"
            title={backTitle}
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h1 className="text-2xl font-bold text-slate-900 tracking-tight">
                {isReadOnly
                  ? "Phiếu tư vấn tâm lý (Chỉ đọc)"
                  : checkupId
                  ? "Phiếu tư vấn tâm lý"
                  : "Lập phiếu tư vấn tâm lý mới"}
              </h1>
              {isCompleted ? (
                <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                  <Lock className="w-3.5 h-3.5 text-emerald-600" />
                  Đã hoàn tất
                </span>
              ) : isExpiredLocked ? (
                <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold bg-rose-50 text-rose-700 border border-rose-200">
                  <Lock className="w-3.5 h-3.5 text-rose-600" />
                  Đã khóa (Quá hạn)
                </span>
              ) : (
                <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold bg-amber-50 text-amber-700 border border-amber-200">
                  <Clock className="w-3.5 h-3.5 text-amber-600" />
                  Bản nháp
                </span>
              )}
            </div>
            <p className="text-xs sm:text-sm text-slate-500 mt-0.5 tabular-nums">
              {checkupDetail?.checkupCode
                ? `Mã phiếu: ${checkupDetail.checkupCode}`
                : appointmentId
                ? `Tiếp nhận từ Lịch tư vấn #${appointmentId}`
                : "Buổi tư vấn tâm lý 1–1"}
              {checkupDetail?.completedAt && (
                <span className="ml-2 font-medium text-emerald-700">
                  · Hoàn tất lúc:{" "}
                  {new Date(checkupDetail.completedAt).toLocaleString("vi-VN")}
                </span>
              )}
            </p>
          </div>
        </div>
      </div>

      {/* BANNER CẢNH BÁO QUÁ HẠN CẬP NHẬT PHIẾU KHÁM */}
      {isExpiredLocked && (
        <div
          role="alert"
          className="p-4 bg-amber-50 border border-amber-200 rounded-xl flex items-start gap-3 text-amber-900 text-sm"
        >
          <Clock3 className="w-5 h-5 shrink-0 mt-0.5 text-amber-600" aria-hidden="true" />
          <div className="flex-1 space-y-0.5">
            <p className="font-semibold">
              Đã quá thời hạn cập nhật phiếu khám cho ca tư vấn này.
            </p>
            <p className="text-xs text-amber-800 leading-relaxed">
              {serverLockMessage
                ? serverLockMessage
                : lockInfo.deadlineLabel
                ? `Thời hạn chỉnh sửa đã đóng lúc ${lockInfo.deadlineLabel}. Phiếu hiện đang ở chế độ Chỉ đọc để đối chiếu dữ liệu.`
                : "Phiếu hiện đang ở chế độ Chỉ đọc để đối chiếu dữ liệu và không thể lưu thay đổi."}
            </p>
          </div>
        </div>
      )}

      {/* THÔNG BÁO LỖI NẾU CÓ */}
      {error && (
        <div className="p-4 bg-red-50 border border-red-200 rounded-xl flex items-start gap-3 text-red-700 text-sm">
          <AlertCircle className="w-5 h-5 shrink-0 mt-0.5 text-red-600" />
          <div className="flex-1">
            <p className="font-semibold">Đã xảy ra lỗi</p>
            <p className="text-xs mt-0.5">{error}</p>
          </div>
        </div>
      )}

      {/* NỘI DUNG CHÍNH: BỐ CỤC 2 CỘT */}
      {loading ? (
        <div className="py-20 text-center text-slate-500 text-sm flex flex-col items-center justify-center gap-3">
          <div className="w-8 h-8 border-4 border-blue-600 border-t-transparent rounded-full animate-spin" />
          <span>Đang nạp dữ liệu phiếu tư vấn tâm lý...</span>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* CỘT TRÁI (4 cols): HỒ SƠ THAM CHIẾU SINH VIÊN (Sticky trên Desktop) */}
          <div className="lg:col-span-4 space-y-4 lg:sticky lg:top-6">
            <PatientOverviewWrapper
              studentId={effectiveStudentId}
              fallbackData={fallbackStudentData}
              onOverviewLoaded={(data) => setStudentOverview(data)}
            />
          </div>

          {/* CỘT PHẢI (8 cols): 2 TAB — HỒ SƠ & PHÂN TÍCH AI | GHI NHẬN BUỔI TƯ VẤN */}
          <div className="lg:col-span-8 space-y-5">
            {/* THANH TAB NGANG CHUẨN PHƯƠNG ÁN B */}
            <div className="bg-white rounded-2xl border border-slate-200/90 p-2 shadow-card flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-1.5" role="tablist" aria-label="Nội dung phiên tư vấn">
                <button
                  type="button"
                  role="tab"
                  aria-selected={activeRightTab === "overview"}
                  onClick={() => setActiveRightTab("overview")}
                  className={`h-10 px-4 rounded-xl text-sm font-semibold transition-all inline-flex items-center gap-2 ${
                    activeRightTab === "overview"
                      ? "bg-blue-600 text-white shadow-sm"
                      : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                  }`}
                >
                  <Sparkles className="w-4 h-4 shrink-0" />
                  <span>Hồ sơ & Phân tích AI</span>
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={activeRightTab === "record"}
                  onClick={() => setActiveRightTab("record")}
                  className={`h-10 px-4 rounded-xl text-sm font-semibold transition-all inline-flex items-center gap-2 ${
                    activeRightTab === "record"
                      ? "bg-blue-600 text-white shadow-sm"
                      : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                  }`}
                >
                  <FileEdit className="w-4 h-4 shrink-0" />
                  <span>Ghi nhận buổi tư vấn</span>
                </button>
              </div>

              {activeRightTab === "overview" && (
                <button
                  type="button"
                  onClick={() => setActiveRightTab("record")}
                  className="h-9 px-3.5 rounded-xl text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200/80 transition-colors inline-flex items-center gap-1.5"
                >
                  <span>Bắt đầu ghi nhận buổi tư vấn</span>
                  <ArrowRight className="w-3.5 h-3.5" />
                </button>
              )}
            </div>

            {activeRightTab === "overview" ? (
              <div className="space-y-5">
                {/* 1. AI PRE-SESSION BRIEF ĐƯA LÊN ĐẦU TAB 1 */}
                {effectiveStudentId && !mentalHealthError && (
                  <ExpertPreSessionBriefCard
                    analysis={latestAiAnalysis}
                    appointmentReason={appointmentData?.reasonSymptoms}
                    loading={mentalHealthLoading}
                  />
                )}

                {/* 2. DIỄN BIẾN ĐIỂM DASS-21 & NHẬT KÝ TÂM TRẠNG */}
                {effectiveStudentId && (
                  <>
                    <DassHistoryChart
                      scoreTrend={mentalHealthData?.dass21ScoreTrend || []}
                      latestResult={latestDass21}
                      loading={mentalHealthLoading}
                      error={mentalHealthError}
                      onRetry={handleRetryMentalHealth}
                    />
                    {formData.checkupType === CHECKUP_TYPES.PSYCHOLOGICAL && (
                      <div className="bg-surface rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
                        <div className="px-5 py-4 bg-amber-50/70 border-b border-amber-100 flex flex-wrap items-center justify-between gap-3">
                          <div className="flex items-center gap-3 min-w-0">
                            <div className="w-9 h-9 rounded-full bg-white border border-amber-200/80 text-amber-600 shadow-xs flex items-center justify-center shrink-0">
                              <BarChart3 className="w-4 h-4" aria-hidden="true" />
                            </div>
                            <div className="min-w-0">
                              <h3 className="text-base font-semibold text-amber-950">
                                Nguồn gốc căng thẳng
                              </h3>
                              <p className="text-xs text-slate-600 mt-0.5 tabular-nums">
                                {moodHistory.data?.fromDate && moodHistory.data?.toDate
                                  ? `${String(moodHistory.data.fromDate).slice(0, 10).split("-").reverse().join("/")} – ${String(moodHistory.data.toDate).slice(0, 10).split("-").reverse().join("/")} · `
                                  : ""}
                                Thang 1 (rất ít) – 5 (rất nhiều)
                              </p>
                            </div>
                          </div>

                          <div className="flex flex-wrap items-center gap-2 shrink-0">
                            <div
                              className="inline-flex items-center p-1 rounded-xl bg-white/90 border border-amber-200/80 gap-0.5"
                              role="group"
                              aria-label="Chọn khoảng thời gian biểu đồ áp lực"
                            >
                              {[
                                { value: "WEEK", label: "7 ngày" },
                                { value: "MONTH", label: "30 ngày" },
                              ].map((opt) => (
                                <button
                                  key={opt.value}
                                  type="button"
                                  aria-pressed={moodPeriod === opt.value}
                                  onClick={() => setMoodPeriod(opt.value)}
                                  className={`px-2.5 py-1 rounded-lg text-xs font-semibold transition-all cursor-pointer ${
                                    moodPeriod === opt.value
                                      ? "bg-brand-600 text-white shadow-xs"
                                      : "text-slate-600 hover:text-slate-900"
                                  }`}
                                >
                                  {opt.label}
                                </button>
                              ))}
                            </div>

                            <div
                              className="inline-flex items-center p-1 rounded-xl bg-white/90 border border-amber-200/80 gap-0.5"
                              role="group"
                              aria-label="Chế độ xem biểu đồ áp lực"
                            >
                              {[
                                { value: "average", label: "Trung bình" },
                                { value: "trend", label: "Xu hướng" },
                              ].map((opt) => (
                                <button
                                  key={opt.value}
                                  type="button"
                                  aria-pressed={pressureView === opt.value}
                                  onClick={() => setPressureView(opt.value)}
                                  className={`px-2.5 py-1 rounded-lg text-xs font-semibold transition-all cursor-pointer ${
                                    pressureView === opt.value
                                      ? "bg-brand-600 text-white shadow-xs"
                                      : "text-slate-600 hover:text-slate-900"
                                  }`}
                                >
                                  {opt.label}
                                </button>
                              ))}
                            </div>
                          </div>
                        </div>

                        <div className="p-5">
                          <MoodPressureChart
                            hideHeader
                            columns={2}
                            view={pressureView}
                            onViewChange={setPressureView}
                            logs={Array.isArray(moodHistory.data?.logs) ? moodHistory.data.logs : []}
                            period={moodPeriod === "WEEK" ? "WEEK" : "MONTH"}
                            fromDate={moodHistory.data?.fromDate}
                            toDate={moodHistory.data?.toDate}
                            loading={moodHistory.loading}
                            error={moodHistory.error || ""}
                            onRetry={moodHistory.reload}
                          />
                        </div>
                      </div>
                    )}
                    <StudentMoodLogHistory
                      moodHistory={moodHistory.data || null}
                      loading={moodHistory.loading}
                      error={moodHistory.error}
                      onRetry={moodHistory.reload}
                      period={moodPeriod}
                      onPeriodChange={setMoodPeriod}
                    />
                  </>
                )}

                {/* CTA CHUYỂN NHANH SANG TAB 2 */}
                <div className="flex justify-end pt-1">
                  <button
                    type="button"
                    onClick={() => setActiveRightTab("record")}
                    className="h-10 inline-flex items-center gap-2 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl transition-all duration-200 shadow-cta"
                  >
                    <span>Bắt đầu ghi nhận buổi tư vấn</span>
                    <ArrowRight className="w-4 h-4" />
                  </button>
                </div>
              </div>
            ) : (
              <div className="space-y-5">
                {/* THẺ TÓM TẮT PHIẾU ĐỀ XUẤT KHÁM CHUYÊN SÂU */}
                {hasTransferRecord && (
                  <div className="bg-white rounded-2xl border border-indigo-200/90 shadow-card overflow-hidden">
                    <div className="px-6 py-4 bg-gradient-to-r from-indigo-50/80 to-blue-50/50 border-b border-indigo-100 flex flex-wrap items-center justify-between gap-3">
                      <div className="flex items-center gap-3">
                        <div className="w-9 h-9 rounded-xl bg-white border border-indigo-100 text-indigo-600 shadow-xs flex items-center justify-center shrink-0">
                          <FilePlus2 className="w-5 h-5" />
                        </div>
                        <div>
                          <h2 className="text-[15px] font-bold text-indigo-950">
                            Phiếu Đề xuất Khám chuyên sâu Tâm lý / Tâm thần
                          </h2>
                          <p className="text-xs text-slate-600 mt-0.5 tabular-nums">
                            Mã phiếu đề xuất:{" "}
                            <span className="font-semibold text-slate-900">
                              {transferRecord.recordCode}
                            </span>
                          </p>
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => setPrintModalOpen(true)}
                        className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl transition-all duration-200 shadow-cta"
                      >
                        <Printer className="w-4 h-4" />
                        <span>Xem / In Phiếu đề xuất</span>
                      </button>
                    </div>

                    <div className="p-6 space-y-4">
                      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                        <div className="space-y-1">
                          <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                            Cơ sở / Bệnh viện chuyên khoa gợi ý
                          </p>
                          <p className="text-sm font-semibold text-slate-900 flex items-center gap-1.5 leading-relaxed">
                            <Building2 className="w-4 h-4 text-slate-400 shrink-0" />
                            <span>{transferRecord.targetHospital}</span>
                          </p>
                        </div>
                        <div className="space-y-1">
                          <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                            Thời gian lập phiếu
                          </p>
                          <p className="text-sm font-semibold text-slate-900 tabular-nums leading-relaxed">
                            {transferRecord.transferredAt
                              ? new Date(transferRecord.transferredAt).toLocaleString("vi-VN")
                              : "—"}
                          </p>
                        </div>
                      </div>

                      <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                        <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                          Tình trạng tâm lý hiện tại
                        </p>
                        <p className="text-sm font-medium text-slate-900 leading-relaxed">
                          {transferRecord.currentCondition || "—"}
                        </p>
                      </div>

                      <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                        <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                          Lý do đề xuất khám chuyên sâu
                        </p>
                        <p className="text-sm font-medium text-slate-900 leading-relaxed">
                          {transferRecord.transferReason || "—"}
                        </p>
                      </div>
                    </div>
                  </div>
                )}

                {/* Form Phiếu Tư vấn Tâm lý */}
                <GeneralCheckupForm
                  formData={formData}
                  onChange={handleFormChange}
                  isReadOnly={isReadOnly}
                  errors={errors}
                />

                {/* CỤM NÚT HÀNH ĐỘNG NGAY TRONG LUỒNG NHẬP LIỆU */}
                {!isCompleted && (
                  <div className="flex flex-wrap items-center justify-end gap-2.5 pt-1">
                    {!hasTransferRecord && (
                      <button
                        type="button"
                        onClick={handleOpenTransferModal}
                        disabled={
                          isReadOnly ||
                          loading ||
                          isSavingDraft ||
                          isCompleting ||
                          isSubmittingTransfer
                        }
                        className="h-10 inline-flex items-center gap-1.5 px-3.5 text-sm font-medium text-indigo-700 bg-indigo-50 border border-indigo-200 rounded-xl hover:bg-indigo-100 disabled:opacity-50 disabled:cursor-not-allowed transition-all duration-200 shadow-xs"
                      >
                        <FilePlus2 className="w-4 h-4 text-indigo-600" />
                        <span>Đề xuất khám chuyên sâu</span>
                      </button>
                    )}

                    <button
                      type="button"
                      onClick={handleSaveDraft}
                      disabled={
                        isReadOnly ||
                        loading ||
                        isSavingDraft ||
                        isCompleting ||
                        isSubmittingTransfer
                      }
                      className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-200/90 rounded-xl hover:bg-slate-50 active:bg-slate-100 disabled:opacity-50 disabled:cursor-not-allowed transition-all duration-200 shadow-xs"
                    >
                      <Save className="w-4 h-4 text-slate-500" />
                      <span>{isSavingDraft ? "Đang lưu nháp..." : "Lưu nháp"}</span>
                    </button>

                    <button
                      type="button"
                      onClick={handleOpenCompleteModal}
                      disabled={
                        isReadOnly ||
                        loading ||
                        isSavingDraft ||
                        isCompleting ||
                        isSubmittingTransfer
                      }
                      className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] disabled:opacity-50 disabled:cursor-not-allowed rounded-xl transition-all duration-200 shadow-cta"
                    >
                      <CheckCircle2 className="w-4 h-4" />
                      <span>{isCompleting ? "Đang hoàn tất..." : "Hoàn tất buổi tư vấn"}</span>
                    </button>
                  </div>
                )}
              </div>
            )}
          </div>
        </div>
      )}

      {/* MODAL XÁC NHẬN HOÀN TẤT BUỔI TƯ VẤN */}
      <CompleteCheckupModal
        isOpen={confirmModalOpen}
        onClose={() => setConfirmModalOpen(false)}
        onConfirm={handleConfirmComplete}
        submitting={isCompleting}
        checkupInfo={{
          studentName: fallbackStudentData.studentName,
          studentCode: fallbackStudentData.studentCode,
        }}
      />

      {/* MODAL LẬP PHIẾU ĐỀ XUẤT KHÁM CHUYÊN SÂU */}
      <TransferRecordModal
        isOpen={transferModalOpen}
        onClose={() => setTransferModalOpen(false)}
        onSubmit={handleConfirmTransfer}
        submitting={isSubmittingTransfer}
        apiError={transferApiError}
        initialValues={{
          currentCondition: formData.symptoms,
        }}
        studentInfo={{
          studentName: fallbackStudentData.studentName,
          studentCode: fallbackStudentData.studentCode,
          facultyName: studentOverview?.facultyName || fallbackStudentData.facultyName,
        }}
        healthInsurance={studentOverview?.healthInsurance || null}
      />

      {/* MODAL XEM / IN PHIẾU ĐỀ XUẤT KHÁM CHUYÊN SÂU */}
      <TransferReferralPrintModal
        isOpen={printModalOpen}
        onClose={() => setPrintModalOpen(false)}
        checkupId={checkupId}
      />
    </div>
  );
}
