import { useEffect, useState } from "react";
import { createPortal } from "react-dom";
import { Activity, X } from "lucide-react";
import AdminStudentConsultDetailDrawer from "../admin/AdminStudentConsultDetailDrawer";

const scales = [["depression", "Trầm cảm"], ["anxiety", "Lo âu"], ["stress", "Căng thẳng"]];
const levels = [
  {
    key: "normal",
    label: "Bình thường",
    dotColor: "#34d399",
    dotClass: "bg-emerald-400",
    barGradient: "linear-gradient(to right, #a7f3d0, #5eead4)",
    barClass: "bg-gradient-to-r from-emerald-200 to-teal-300 text-emerald-900",
  },
  {
    key: "mild",
    label: "Nhẹ",
    dotColor: "#38bdf8",
    dotClass: "bg-sky-400",
    barGradient: "linear-gradient(to right, #bae6fd, #93c5fd)",
    barClass: "bg-gradient-to-r from-sky-200 to-blue-300 text-sky-900",
  },
  {
    key: "moderate",
    label: "Vừa",
    dotColor: "#fbbf24",
    dotClass: "bg-amber-400",
    barGradient: "linear-gradient(to right, #fde68a, #fde047)",
    barClass: "bg-gradient-to-r from-amber-200 to-yellow-300 text-amber-900",
  },
  {
    key: "severe",
    label: "Nặng",
    dotColor: "#fb923c",
    dotClass: "bg-orange-400",
    barGradient: "linear-gradient(to right, #fed7aa, #fdba74)",
    barClass: "bg-gradient-to-r from-orange-200 to-orange-300 text-orange-950",
  },
  {
    key: "extremelySevere",
    label: "Rất nặng",
    dotColor: "#fb7185",
    dotClass: "bg-rose-400",
    barGradient: "linear-gradient(to right, #fecdd3, #fda4af)",
    barClass: "bg-gradient-to-r from-rose-200 to-rose-300 text-rose-950",
  },
];

export default function Dass21RiskReportCard({ distribution = {}, highRiskStudents }) {
  const [listOpen, setListOpen] = useState(false);
  const [selectedStudent, setSelectedStudent] = useState(null);
  useEffect(() => {
    if (!selectedStudent) return;
    const previous = document.activeElement;
    const overflow = document.body.style.overflow;
    const drawer = document.querySelector('[aria-labelledby="admin-drawer-title"]');
    const controls = () => [...(drawer?.querySelectorAll('button:not(:disabled), a[href], select, input, textarea, [tabindex="0"]') ?? [])];
    controls()[0]?.focus();
    document.body.style.overflow = "hidden";
    function handleKey(event) {
      if (event.key === "Escape") {
        event.preventDefault();
        setSelectedStudent(null);
        setListOpen(true);
      }
      if (event.key === "Tab") {
        const buttons = controls();
        const first = buttons[0];
        const last = buttons.at(-1);
        if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last?.focus(); }
        else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first?.focus(); }
      }
    }
    document.addEventListener("keydown", handleKey);
    return () => {
      document.removeEventListener("keydown", handleKey);
      document.body.style.overflow = overflow;
      if (previous?.isConnected) previous.focus();
    };
  }, [selectedStudent]);
  const students = Array.isArray(highRiskStudents) ? highRiskStudents : null;
  return <><section className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden" aria-labelledby="risk-report-title">
    <header className="px-6 py-4 bg-rose-50/70 border-b border-rose-100 rounded-t-2xl flex flex-wrap items-center justify-between gap-3">
      <div className="flex items-center gap-3">
        <div className="w-9 h-9 rounded-xl bg-white border border-rose-100 text-rose-600 shadow-xs flex items-center justify-center shrink-0">
          <Activity className="w-5 h-5" />
        </div>
        <div>
          <h2 id="risk-report-title" className="text-[15px] font-bold text-rose-950">Phân bố mức độ DASS-21</h2>
          <p className="text-xs text-slate-600 mt-0.5">Tỷ lệ các mức độ Trầm cảm, Lo âu và Căng thẳng</p>
        </div>
      </div>
      <button type="button" className="h-9 px-3.5 text-xs font-semibold text-rose-700 bg-white hover:bg-rose-50 border border-rose-200 rounded-xl transition-colors" onClick={() => setListOpen(true)}>Xem sinh viên Nặng / Rất nặng</button>
    </header>
    <div className="p-6 space-y-4">
      <ul className="flex flex-wrap items-center gap-x-4 gap-y-2 list-none p-0 m-0">
        {levels.map((level) => (
          <li key={level.key} className="inline-flex items-center gap-2 text-xs font-medium text-slate-600">
            <span
              className={`w-2.5 h-2.5 rounded-full shrink-0 ${level.dotClass}`}
              style={{ backgroundColor: level.dotColor }}
              aria-hidden="true"
            />
            <span>{level.label}</span>
          </li>
        ))}
      </ul>
      <div className="space-y-3">
        {scales.map(([key, label]) => {
          const buckets = distribution?.[key] ?? [];
          const ordered = levels.map((level) =>
            buckets.find((bucket) => bucket.level === level.label || bucket.level === level.key)
          );
          const total = ordered.reduce((sum, bucket) => sum + (bucket?.count || 0), 0);
          return (
            <div key={key} className="grid grid-cols-[minmax(88px,auto)_minmax(0,1fr)_auto] items-center gap-3">
              <strong className="text-sm font-semibold text-slate-800">{label}</strong>
              <div
                className="flex items-center gap-1 h-8 p-1 w-full rounded-xl bg-slate-100/80"
                role="img"
                aria-label={
                  total
                    ? ordered.map((bucket, i) => `${levels[i].label}: ${bucket?.count ?? 0}`).join(", ")
                    : "Chưa có lượt đánh giá"
                }
              >
                {ordered.map((bucket, i) => {
                  if (!(bucket?.count > 0)) return null;
                  const level = levels[i];
                  const pct = bucket.percent ?? ((bucket.count / total) * 100).toFixed(1);
                  return (
                    <span
                      key={level.key}
                      className={`h-full flex items-center justify-center min-w-0 overflow-hidden rounded-lg text-xs font-bold tabular-nums transition-all hover:brightness-95 ${level.barClass}`}
                      style={{ flexGrow: bucket.count, flexBasis: 0, background: level.barGradient }}
                      title={`${label} - ${level.label}: ${bucket.count} lượt (${pct}%)`}
                    >
                      {bucket.count}
                    </span>
                  );
                })}
              </div>
              <small className="text-xs font-medium text-slate-500 tabular-nums whitespace-nowrap">
                {total} lượt
              </small>
            </div>
          );
        })}
      </div>
      {distribution?.byFaculty?.length > 0 && (
        <div className="overflow-x-auto rounded-xl border border-slate-200/80">
          <table className="w-full text-sm text-left">
            <caption className="px-4 py-2.5 text-left text-xs font-semibold text-slate-500 bg-slate-50 border-b border-slate-200">Phân bố theo khoa</caption>
            <thead className="bg-[#F1F5F9] text-xs font-semibold text-slate-600">
              <tr>
                <th scope="col" className="px-3.5 py-2.5">Khoa</th>
                {levels.map((level) => (
                  <th key={level.key} scope="col" className="px-3.5 py-2.5 whitespace-nowrap text-right">
                    {level.label}
                  </th>
                ))}
                <th scope="col" className="px-3.5 py-2.5 whitespace-nowrap text-right">Tổng lượt</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {distribution.byFaculty.map((row) => (
                <tr key={row.facultyId} className="hover:bg-slate-50/70">
                  <th scope="row" className="px-3.5 py-2.5 font-medium text-slate-800">{row.facultyName}</th>
                  {levels.map((level) => (
                    <td key={level.key} className="px-3.5 py-2.5 text-right tabular-nums text-slate-700">
                      {row[level.key] ?? 0}
                    </td>
                  ))}
                  <td className="px-3.5 py-2.5 text-right tabular-nums">
                    <strong className="text-slate-900">
                      {levels.reduce((sum, level) => sum + (row[level.key] ?? 0), 0)}
                    </strong>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  </section>
    {listOpen &&
      createPortal(
        <div
          className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
          role="dialog"
          aria-modal="true"
          aria-labelledby="risk-student-modal-title"
          onClick={(e) => {
            if (e.target === e.currentTarget) setListOpen(false);
          }}
        >
          <div className="report-risk-dialog bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-4xl w-full max-h-[88vh] flex flex-col overflow-hidden">
            <div className="px-6 py-4 bg-rose-50/80 border-b border-rose-200/80 flex items-center justify-between gap-3 shrink-0">
              <div className="flex items-center gap-3">
                <div className="w-9 h-9 rounded-xl bg-white border border-rose-200 text-rose-600 shadow-xs flex items-center justify-center shrink-0">
                  <Activity className="w-5 h-5" />
                </div>
                <div>
                  <h3 id="risk-student-modal-title" className="text-base font-bold text-rose-950 m-0">
                    Sinh viên mức Nặng / Rất nặng
                  </h3>
                  <p className="text-xs text-rose-700 mt-0.5 mb-0">
                    Danh sách theo kỳ và phạm vi khoa đang chọn.
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setListOpen(false)}
                className="w-9 h-9 text-rose-700 hover:bg-rose-100/80 rounded-lg flex items-center justify-center shrink-0 transition-colors"
                aria-label="Đóng"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="p-6 overflow-y-auto flex-1">
              {students == null ? (
                <p role="status" className="text-sm text-slate-600 text-center py-8">
                  Chưa có dữ liệu danh sách sinh viên nguy cơ cao từ máy chủ.
                </p>
              ) : students.length === 0 ? (
                <p role="status" className="text-sm text-slate-600 text-center py-8">
                  Không có sinh viên mức Nặng / Rất nặng trong phạm vi đã chọn.
                </p>
              ) : (
                <div className="overflow-x-auto rounded-xl border border-slate-200/90">
                  <table className="w-full text-left border-collapse text-sm">
                    <thead>
                      <tr className="bg-[#F1F5F9] border-b border-slate-200 text-xs font-bold uppercase tracking-wider text-slate-500">
                        <th scope="col" className="px-4 py-3 whitespace-nowrap">MSSV</th>
                        <th scope="col" className="px-4 py-3">Họ tên</th>
                        <th scope="col" className="px-4 py-3">Khoa</th>
                        <th scope="col" className="px-4 py-3 text-right whitespace-nowrap">Hồ sơ</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {students.map((student, index) => (
                        <tr key={student.studentId ?? index} className="hover:bg-slate-50/70 transition-colors">
                          <td className="px-4 py-3 font-mono text-xs font-semibold text-slate-700 whitespace-nowrap tabular-nums">
                            {student.studentCode || "—"}
                          </td>
                          <td className="px-4 py-3 font-semibold text-slate-900 whitespace-nowrap">
                            {student.studentName || "Chưa có tên"}
                          </td>
                          <td className="px-4 py-3 text-slate-700">
                            {student.facultyName || "—"}
                          </td>
                          <td className="px-4 py-3 text-right whitespace-nowrap">
                            <button
                              type="button"
                              disabled={!student.studentId}
                              onClick={() => {
                                setListOpen(false);
                                setSelectedStudent(student);
                              }}
                              className="h-9 px-3.5 rounded-xl border border-slate-200 bg-white hover:border-blue-300 hover:bg-blue-50/70 hover:text-blue-700 text-xs font-semibold text-slate-700 whitespace-nowrap shrink-0 transition-colors disabled:opacity-45"
                            >
                              Xem hồ sơ
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="px-6 py-3.5 bg-slate-50/80 border-t border-slate-200/80 flex justify-end shrink-0">
              <button
                type="button"
                onClick={() => setListOpen(false)}
                className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
              >
                Đóng
              </button>
            </div>
          </div>
        </div>,
        document.body
      )}
    {selectedStudent && <AdminStudentConsultDetailDrawer isOpen appointment={{
      studentId: selectedStudent.studentId,
      studentCode: selectedStudent.studentCode,
      studentName: selectedStudent.studentName,
      facultyName: selectedStudent.facultyName,
      className: selectedStudent.className,
    }} onClose={() => { setSelectedStudent(null); setListOpen(true); }} />}
  </>;
}
