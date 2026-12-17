import { useState, useEffect, useRef } from "react";
import {
  AlertTriangle,
  Heart,
  ShieldCheck,
  Clock,
  Activity,
  AlertCircle,
  Phone,
  Mail,
  GraduationCap,
} from "lucide-react";
import Modal from "../Modal";
import { medicalRecordApi } from "../../api/medicalRecordApi";

/**
 * Component hiển thị Hồ sơ Tổng hợp tham chiếu của Sinh viên cho Chuyên gia tâm lý (FE2 / BE3).
 *
 * @param {Object} props
 * @param {number|string} [props.studentId]
 * @param {Object} [props.fallbackData] - Thông tin dự phòng từ Checkup Detail hoặc Appointment
 * @param {Function} [props.onOverviewLoaded] - Callback trả dữ liệu overview sau khi tải xong
 */
export default function PatientOverviewWrapper({
  studentId,
  fallbackData = {},
  onOverviewLoaded,
}) {
  const [viewingInsurance, setViewingInsurance] = useState(false);
  const [overview, setOverview] = useState(null);
  const [loading, setLoading] = useState(() => Boolean(studentId));
  const onOverviewLoadedRef = useRef(onOverviewLoaded);

  useEffect(() => {
    onOverviewLoadedRef.current = onOverviewLoaded;
  }, [onOverviewLoaded]);

  useEffect(() => {
    let active = true;

    if (!studentId) {
      return () => {
        active = false;
      };
    }

    medicalRecordApi
      .getStudentMedicalOverview(studentId)
      .then((data) => {
        if (!active) return;
        setOverview(data);
        onOverviewLoadedRef.current?.(data || null);
      })
      .catch((err) => {
        if (!active) return;
        console.warn("Không thể tải hồ sơ tổng hợp sinh viên:", err);
        onOverviewLoadedRef.current?.(null);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [studentId]);

  // Dữ liệu hợp nhất từ overview API và fallbackData
  const studentInfo = overview?.studentInfo || {};
  const healthProfile = overview?.healthProfile || {};
  const healthInsurance = overview?.healthInsurance || {};
  const previousCheckups = overview?.previousCheckups || overview?.checkupHistory || [];

  const displayName =
    studentInfo.fullName || fallbackData.studentName || "Sinh viên";
  const displayCode =
    studentInfo.studentCode || fallbackData.studentCode || "—";
  const displayClass =
    studentInfo.className || fallbackData.className || "—";
  const displayFaculty =
    studentInfo.facultyName || fallbackData.facultyName || "—";
  const displayPhone =
    studentInfo.phoneNumber || fallbackData.studentPhone || "—";
  const displayEmail =
    studentInfo.email || fallbackData.studentEmail || "";

  // Phân loại BMI
  const getBmiBadge = (bmi, classification) => {
    if (!bmi) return null;
    const num = Number(bmi);
    let colorClass = "bg-emerald-50 text-emerald-700 border-emerald-200";
    if (num < 18.5) {
      colorClass = "bg-amber-50 text-amber-700 border-amber-200";
    } else if (num >= 25) {
      colorClass = "bg-rose-50 text-rose-700 border-rose-200";
    }

    return (
      <span className={`inline-flex items-center px-2 py-0.5 rounded text-[11px] font-semibold border ${colorClass}`}>
        BMI {num.toFixed(1)} {classification ? `· ${classification}` : ""}
      </span>
    );
  };

  const bmiVal = parseFloat(healthProfile.bmi) || 21;
  const bmiPct = Math.min(Math.max(((bmiVal - 15) / 15) * 100, 8), 92);

  return (
    <div className="bg-white rounded-xl border border-slate-200/90 shadow-card divide-y divide-slate-100 overflow-hidden">
      {/* 1. HEADER: BANNER GRADIENT XANH NAVY ĐẬM */}
      <div className="p-4 sm:p-5 bg-gradient-to-br from-[#1E2547] via-[#26346B] to-[#3B5BDB] text-white relative overflow-hidden">
        <div className="pointer-events-none absolute -top-12 -right-10 w-40 h-40 rounded-full bg-white/10 blur-2xl" />
        <div className="relative z-10 flex items-center gap-3">
          <div className="w-11 h-11 rounded-full bg-white/15 backdrop-blur-sm border border-white/25 text-white font-bold text-sm flex items-center justify-center shrink-0 shadow-sm">
            {displayName
              .split(" ")
              .filter(Boolean)
              .slice(-2)
              .map((w) => w[0])
              .join("")
              .toUpperCase()}
          </div>
          <div className="min-w-0 flex-1">
            <h3 className="text-base font-bold text-white truncate" title={displayName}>
              {displayName}
            </h3>
            <div className="flex flex-wrap items-center gap-1.5 text-xs text-blue-100/90 mt-1 tabular-nums">
              <span className="font-semibold text-white bg-white/15 backdrop-blur-sm px-2 py-0.5 rounded-md border border-white/20">
                MSSV: {displayCode}
              </span>
              <span>·</span>
              <span className="truncate">{displayClass}</span>
            </div>
          </div>
        </div>

        <div className="relative z-10 mt-3.5 pt-3 border-t border-white/15 grid grid-cols-2 gap-2 text-xs text-blue-100/95">
          <div className="flex items-center gap-1.5 truncate">
            <GraduationCap className="w-3.5 h-3.5 text-blue-200 shrink-0" />
            <span className="truncate" title={displayFaculty}>
              {displayFaculty}
            </span>
          </div>
          <div className="flex items-center gap-1.5 truncate tabular-nums">
            <Phone className="w-3.5 h-3.5 text-blue-200 shrink-0" />
            <span className="truncate">{displayPhone}</span>
          </div>
        </div>
        {displayEmail && (
          <div className="relative z-10 mt-1.5 flex items-center gap-1.5 text-xs text-blue-100/90 truncate">
            <Mail className="w-3.5 h-3.5 text-blue-200 shrink-0" />
            <span className="truncate" title={displayEmail}>{displayEmail}</span>
          </div>
        )}
      </div>

      {loading ? (
        <div className="p-6 text-center text-xs text-slate-400 flex flex-col items-center justify-center gap-2">
          <div className="w-5 h-5 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
          <span>Đang nạp hồ sơ y tế sinh viên...</span>
        </div>
      ) : (
        <>
          {/* 2. CẢNH BÁO DỊ ỨNG & BỆNH NỀN THAM CHIẾU */}
          <div className="p-4 space-y-2.5">
            <div className="flex items-center gap-1.5 text-xs font-bold text-slate-700 uppercase tracking-wider">
              <AlertTriangle className="w-4 h-4 text-amber-500" />
              <span>Tiền sử Dị ứng & Bệnh nền</span>
            </div>

            {/* Dị ứng */}
            {healthProfile.allergies ? (
              <div className="p-3 rounded-xl bg-[#FEF2F2] border border-red-200/90 border-l-4 border-l-red-500 text-xs">
                <span className="font-bold text-red-800 block mb-0.5 flex items-center gap-1">
                  <AlertCircle className="w-4 h-4 text-red-600 shrink-0" />
                  Dị ứng đã ghi nhận:
                </span>
                <p className="text-red-700 text-sm font-medium leading-relaxed">{healthProfile.allergies}</p>
              </div>
            ) : (
              <div className="p-2.5 rounded-xl bg-emerald-50/70 border border-emerald-200/60 text-xs text-emerald-800 flex items-center gap-1.5">
                <ShieldCheck className="w-4 h-4 text-emerald-600 shrink-0" />
                <span>Chưa ghi nhận dị ứng thuốc hoặc thực phẩm</span>
              </div>
            )}

            {/* Bệnh nền / Mãn tính */}
            {healthProfile.underlyingDiseases ? (
              <div className="p-3 rounded-xl bg-amber-50/90 border border-amber-200/90 border-l-4 border-l-amber-500 text-xs">
                <span className="font-bold text-amber-800 block mb-0.5">
                  Bệnh nền / Mãn tính:
                </span>
                <p className="text-amber-700 text-sm font-medium leading-relaxed">
                  {healthProfile.underlyingDiseases}
                </p>
              </div>
            ) : null}
          </div>

          {/* 3. THỂ TRẠNG & CHỈ SỐ BMI */}
          <div className="p-4 space-y-2.5">
            <div className="flex items-center justify-between gap-2">
              <span className="text-xs font-bold text-slate-700 uppercase tracking-wider flex items-center gap-1.5">
                <Activity className="w-4 h-4 text-blue-600" />
                Thể trạng & BMI
              </span>
              {getBmiBadge(healthProfile.bmi, healthProfile.bmiClassification)}
            </div>

            {healthProfile.bmi && (
              <div className="relative h-1.5 w-full rounded-full bg-gradient-to-r from-sky-400 via-emerald-400 to-rose-400">
                <span
                  className="absolute top-1/2 -translate-y-1/2 -translate-x-1/2 w-2.5 h-2.5 rounded-full bg-slate-900 ring-2 ring-white shadow-xs"
                  style={{ left: `${bmiPct}%` }}
                />
              </div>
            )}

            <div className="grid grid-cols-3 gap-2 pt-1 text-center">
              <div className="p-2.5 bg-slate-50 rounded-xl border border-slate-100">
                <span className="text-xs font-medium text-slate-500 block">Chiều cao</span>
                <span className="text-sm font-bold text-slate-900 tabular-nums">
                  {healthProfile.height ? `${healthProfile.height} cm` : "—"}
                </span>
              </div>
              <div className="p-2.5 bg-slate-50 rounded-xl border border-slate-100">
                <span className="text-xs font-medium text-slate-500 block">Cân nặng</span>
                <span className="text-sm font-bold text-slate-900 tabular-nums">
                  {healthProfile.weight ? `${healthProfile.weight} kg` : "—"}
                </span>
              </div>
              <div className="p-2.5 bg-slate-50 rounded-xl border border-slate-100">
                <span className="text-xs font-medium text-slate-500 block">Nhóm máu</span>
                <span className="text-sm font-bold text-rose-600">
                  {healthProfile.bloodType || "—"}
                </span>
              </div>
            </div>
          </div>

          {/* 4. BẢO HIỂM Y TẾ (BHYT) */}
          <div className="p-4 space-y-2 text-sm">
            <div className="flex items-center justify-between">
              <span className="font-bold text-slate-700 uppercase tracking-wider text-xs flex items-center gap-1.5">
                <Heart className="w-4 h-4 text-red-500" />
                Thẻ BHYT
              </span>
              <span
                className={`px-2 py-0.5 rounded-md text-xs font-semibold ${
                  healthInsurance.status === "VALID" || !healthInsurance.status
                    ? "bg-emerald-50 text-emerald-700 border border-emerald-200"
                    : "bg-rose-50 text-rose-700 border border-rose-200"
                }`}
              >
                {healthInsurance.statusDescription ||
                  (healthInsurance.cardNumber ? "Hợp lệ" : "Chưa có")}
              </span>
            </div>
            <div className="text-slate-800 font-mono text-sm font-semibold tabular-nums">
              {healthInsurance.cardNumber || "Chưa cập nhật số thẻ"}
            </div>
            {healthInsurance.cardImageUrl && <><button type="button" className="text-xs font-semibold text-blue-600 hover:underline" onClick={() => setViewingInsurance(true)}>Xem ảnh thẻ BHYT đã tải lên</button><Modal isOpen={viewingInsurance} onClose={() => setViewingInsurance(false)} title="Ảnh thẻ BHYT"><img src={healthInsurance.cardImageUrl} alt="Ảnh thẻ BHYT của sinh viên" style={{ maxWidth: "100%", maxHeight: "70vh", objectFit: "contain" }} /></Modal></>}
            {healthInsurance.initialHospital && (
              <p className="text-xs text-slate-600 truncate" title={healthInsurance.initialHospital}>
                KCB: {healthInsurance.initialHospital}
              </p>
            )}
          </div>

          {/* 5. LỊCH SỬ CÁC BUỔI TƯ VẤN TRƯỚC */}
          <div className="p-4 space-y-2.5">
            <div className="flex items-center justify-between">
              <span className="font-bold text-slate-700 uppercase tracking-wider text-xs flex items-center gap-1.5">
                <Clock className="w-4 h-4 text-slate-500" />
                Lịch sử tư vấn ({previousCheckups.length})
              </span>
            </div>

            {previousCheckups.length === 0 ? (
              <p className="text-xs text-slate-500 italic">
                Chưa có lịch sử tư vấn trước đây
              </p>
            ) : (
              <div className="space-y-2 max-h-44 overflow-y-auto pr-1">
                {previousCheckups.slice(0, 3).map((item) => (
                  <div
                    key={item.id || item.checkupCode}
                    className="p-3 rounded-xl bg-slate-50 border border-slate-100"
                  >
                    <div className="flex items-center justify-between text-xs text-slate-500 tabular-nums">
                      <span className="font-medium">{item.checkupCode || "Phiếu tư vấn"}</span>
                      <span>
                        {item.completedAt
                          ? new Date(item.completedAt).toLocaleDateString("vi-VN")
                          : "Đang xử lý"}
                      </span>
                    </div>
                    <p className="text-sm font-medium text-slate-800 truncate mt-1">
                      {item.diagnosisNotes || item.diagnosis || "Chưa có kết luận"}
                    </p>
                  </div>
                ))}
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
}
