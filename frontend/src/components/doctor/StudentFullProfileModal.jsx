import { AlertTriangle, CheckCircle, Heart, Mail, Phone, ShieldCheck, User, X } from "lucide-react";
import { bmiPosition, formatMeasurement, measurementNumber } from "../../utils/health-profile/measurements";
import { formatDay } from "../../utils/appointments";

export default function StudentFullProfileModal({ isOpen, appointment, onClose }) {
  if (!isOpen || !appointment) return null;

  const studentName = appointment.studentName || appointment.full_name || "Sinh viên";
  const studentCode = String(appointment.studentCode || appointment.student_code || "").trim();
  const studentEmail = String(appointment.studentEmail || appointment.student_email || "").trim() || (studentCode ? `${studentCode}@gm.uit.edu.vn` : "Chưa cập nhật");
  const studentPhone = appointment.studentPhone || appointment.phone_number || "Chưa cập nhật";
  const gender = appointment.gender || "Chưa cập nhật";
  const dateOfBirth = appointment.dateOfBirth || appointment.date_of_birth;
  const classCode = appointment.classCode || appointment.class_code || "Chưa cập nhật";
  const className = appointment.className || appointment.class_name || "";
  const facultyName = appointment.facultyName || appointment.faculty_name || "Chưa cập nhật";
  const health = appointment.health_records || {};

  const initials = studentName
    .split(" ")
    .filter(Boolean)
    .slice(-2)
    .map((p) => p[0])
    .join("");

  const formatUpdatedAt = (val) => {
    if (!val) return "Mới nhất";
    if (/^\d{4}-\d{2}-\d{2}/.test(String(val))) {
      return formatDay(String(val).slice(0, 10));
    }
    return val;
  };

  const bmiVal = measurementNumber(health.bmi);
  const bmiPct = bmiPosition(health.bmi);

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-[1px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="student-profile-modal-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="bg-white rounded-2xl shadow-2xl w-full max-w-2xl max-h-[92vh] flex flex-col overflow-hidden border border-slate-200/90">
        {/* Header — Banner Gradient Xanh Navy Đậm */}
        <div className="flex items-center justify-between px-6 py-5 bg-gradient-to-br from-[#1E2547] via-[#26346B] to-[#3B5BDB] text-white relative overflow-hidden">
          <div className="pointer-events-none absolute -top-12 -right-10 w-44 h-44 rounded-full bg-white/10 blur-2xl" />
          <div className="relative z-10 flex items-center gap-3.5">
            <div className="w-12 h-12 rounded-full bg-white/15 backdrop-blur-sm border border-white/25 text-white font-bold flex items-center justify-center text-base shadow-sm">
              {initials || "SV"}
            </div>
            <div>
              <h2 id="student-profile-modal-title" className="text-lg font-bold text-white">
                {studentName}
              </h2>
              <p className="text-xs text-blue-100/90 tabular-nums mt-0.5">
                MSSV: <strong className="text-white">{studentCode}</strong> · {facultyName}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="relative z-10 w-9 h-9 text-white/80 hover:text-white rounded-lg hover:bg-white/15 flex items-center justify-center transition"
            aria-label="Đóng"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Scrollable body */}
        <div className="p-6 overflow-y-auto space-y-6">
          {/* Thông tin cá nhân & học vụ */}
          <div>
            <h3 className="text-xs font-bold text-slate-400 uppercase tracking-wider mb-3 flex items-center gap-1.5">
              <User className="w-3.5 h-3.5" /> Thông tin cá nhân & học vụ
            </h3>
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 text-sm">
              <div className="p-3 bg-slate-50 rounded-xl">
                <span className="text-xs text-slate-400 block mb-0.5">Giới tính</span>
                <span className="font-semibold text-slate-800">{gender}</span>
              </div>
              <div className="p-3 bg-slate-50 rounded-xl">
                <span className="text-xs text-slate-400 block mb-0.5">Ngày sinh</span>
                <span className="font-semibold text-slate-800">{formatDay(dateOfBirth)}</span>
              </div>
              <div className="p-3 bg-slate-50 rounded-xl">
                <span className="text-xs text-slate-400 block mb-0.5">Số điện thoại</span>
                <span className="font-semibold text-slate-800 flex items-center gap-1">
                  <Phone className="w-3 h-3 text-slate-400" />
                  {studentPhone}
                </span>
              </div>
              <div className="p-3 bg-slate-50 rounded-xl">
                <span className="text-xs text-slate-400 block mb-0.5">Lớp sinh hoạt</span>
                <span className="font-semibold text-slate-800">{classCode}</span>
                {className && className !== classCode && <small className="block text-[11px] text-slate-500">{className}</small>}
              </div>
              <div className="p-3 bg-slate-50 rounded-xl col-span-2">
                <span className="text-xs text-slate-400 block mb-0.5">Email trường</span>
                <span className="font-semibold text-slate-800 flex items-center gap-1">
                  <Mail className="w-3 h-3 text-slate-400" />
                  {studentEmail}
                </span>
              </div>
            </div>
          </div>

          {/* Hồ sơ sức khỏe thể chất */}
          <div>
            <div className="flex items-center justify-between mb-3">
              <h3 className="text-xs font-bold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
                <Heart className="w-4 h-4 text-rose-500" /> Chỉ số sinh học & thể lực
              </h3>
              <span className="text-xs text-slate-500 tabular-nums">Cập nhật: {formatUpdatedAt(health.updated_at)}</span>
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-sm">
              <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-100">
                <span className="text-xs font-medium text-slate-500 block mb-1">Chiều cao</span>
                <span className="text-[15px] font-bold text-slate-900 tabular-nums">{formatMeasurement(health.height, "cm")}</span>
              </div>
              <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-100">
                <span className="text-xs font-medium text-slate-500 block mb-1">Cân nặng</span>
                <span className="text-[15px] font-bold text-slate-900 tabular-nums">{formatMeasurement(health.weight, "kg")}</span>
              </div>
              <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-200/80">
                <span className="text-xs font-medium text-slate-500 block mb-1">Chỉ số BMI</span>
                <span className="text-[15px] font-bold text-slate-900 tabular-nums">
                  {bmiVal == null ? "Chưa đo" : bmiVal.toLocaleString("vi-VN")}{" "}
                  <span className="text-xs font-semibold text-emerald-600">({health.bmi_classification || health.bmiClassification || "Chưa phân loại"})</span>
                </span>
                <div className="relative mt-2.5 h-1.5 w-full rounded-full bg-gradient-to-r from-sky-400 via-emerald-400 to-rose-400">
                  {bmiPct != null && <span
                    className="absolute top-1/2 -translate-y-1/2 -translate-x-1/2 w-2.5 h-2.5 rounded-full bg-slate-900 ring-2 ring-white shadow-xs"
                    style={{ left: `${bmiPct}%` }}
                  />}
                </div>
              </div>
              <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-100">
                <span className="text-xs font-medium text-slate-500 block mb-1">Nhóm máu</span>
                <span className="text-[15px] font-bold text-rose-600">{health.blood_type || health.bloodType || "—"}</span>
              </div>
            </div>
          </div>

          {/* Cảnh báo dị ứng (nếu có) */}
          {health.allergies && health.allergies !== "Không ghi nhận" ? (
            <div className="p-4 bg-[#FEF2F2] border border-red-200/90 border-l-4 border-l-red-500 rounded-xl flex items-start gap-2.5 shadow-2xs">
              <AlertTriangle className="w-5 h-5 text-red-600 flex-shrink-0 mt-0.5" />
              <div>
                <h4 className="font-bold text-sm text-red-800">
                  {health.allergy_alert_title || "Lưu ý dị ứng quan trọng"}
                </h4>
                <p className="text-sm text-red-700 mt-1 leading-relaxed">
                  {health.allergy_alert_desc || health.allergies}
                </p>
              </div>
            </div>
          ) : (
            <div className="p-3.5 bg-emerald-50 border border-emerald-200 rounded-xl text-emerald-800 text-sm flex items-center gap-2">
              <CheckCircle className="w-4 h-4 text-emerald-600 flex-shrink-0" />
              <span>Không ghi nhận tiền sử dị ứng thuốc hoặc thực phẩm.</span>
            </div>
          )}

          {/* Bệnh lý nền & Tiền sử */}
          <div className="space-y-3">
            <h3 className="text-xs font-bold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
              <ShieldCheck className="w-3.5 h-3.5 text-blue-600" /> Bệnh nền & Lịch sử y khoa
            </h3>
            <div className="space-y-2 text-sm">
              <div className="p-3 bg-slate-50 rounded-xl flex items-start justify-between">
                <div>
                  <span className="text-xs font-semibold text-slate-500 block">Bệnh nền mạn tính:</span>
                  <span className="text-slate-800">{health.underlying_diseases || health.underlyingDiseases || "Không ghi nhận"}</span>
                </div>
              </div>
              <div className="p-3 bg-slate-50 rounded-xl flex items-start justify-between">
                <div>
                  <span className="text-xs font-semibold text-slate-500 block">Tiền sử tiêm chủng:</span>
                  <span className="text-slate-800">{health.vaccination_history || "Đã tiêm đủ các mũi cơ bản"}</span>
                </div>
              </div>
              <div className="p-3 bg-slate-50 rounded-xl flex items-start justify-between">
                <div>
                  <span className="text-xs font-semibold text-slate-500 block">Tiền sử bệnh án / phẫu thuật:</span>
                  <span className="text-slate-800">{health.medical_history || "Không có"}</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* Footer */}
        <div className="flex items-center justify-end px-6 py-3.5 border-t border-slate-100 bg-slate-50">
          <button
            type="button"
            onClick={onClose}
            className="px-5 py-2 text-sm font-semibold text-slate-700 bg-white border border-slate-200 hover:bg-slate-100 rounded-xl transition"
          >
            Đóng hồ sơ
          </button>
        </div>
      </div>
    </div>
  );
}
