import { useEffect, useState } from "react";
import { Activity } from "lucide-react";
import Modal from "../Modal";
import AdminStudentConsultDetailDrawer from "../admin/AdminStudentConsultDetailDrawer";

const scales = [["depression", "Trầm cảm"], ["anxiety", "Lo âu"], ["stress", "Căng thẳng"]];
const levels = [["normal", "Bình thường"], ["mild", "Nhẹ"], ["moderate", "Vừa"], ["severe", "Nặng"], ["extremelySevere", "Rất nặng"]];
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
    <ul className="report-legend">{levels.map(([key, label], index) => <li key={key} data-level={index}>{label}</li>)}</ul>
    <div className="report-bars">
      {scales.map(([key, label]) => {
        const buckets = distribution?.[key] ?? [];
        const ordered = levels.map(([code, name]) => buckets.find((bucket) => bucket.level === name || bucket.level === code));
        const total = ordered.reduce((sum, bucket) => sum + (bucket?.count || 0), 0);
        return <div key={key} className="report-scale">
          <strong className="text-sm font-semibold text-slate-800">{label}</strong>
          <div className="report-stack !h-6 !rounded-lg" role="img" aria-label={total ? ordered.map((bucket, i) => `${levels[i][1]}: ${bucket?.count ?? 0}`).join(", ") : "Chưa có lượt đánh giá"}>
            {ordered.map((bucket, i) => bucket?.count > 0 && <span key={levels[i][0]} data-level={i}
              style={{ flexGrow: bucket.count }} title={`${levels[i][1]}: ${bucket.count} (${bucket.percent ?? (bucket.count / total * 100).toFixed(1)}%)`}>{bucket.count}</span>)}
          </div>
          <small className="text-xs text-slate-500 tabular-nums">{total} lượt</small>
        </div>;
      })}
    </div>
    {distribution?.byFaculty?.length > 0 && <div className="overflow-x-auto rounded-xl border border-slate-200/80"><table className="w-full text-sm text-left">
      <caption className="px-4 py-2.5 text-left text-xs font-semibold text-slate-500 bg-slate-50 border-b border-slate-200">Phân bố theo khoa</caption>
      <thead className="bg-[#F1F5F9] text-xs font-semibold text-slate-600"><tr><th scope="col" className="px-3.5 py-2.5">Khoa</th>{levels.map(([key, label]) => <th key={key} scope="col" className="px-3 py-2.5 whitespace-nowrap text-right">{label}</th>)}<th scope="col" className="px-3.5 py-2.5 whitespace-nowrap text-right">Tổng lượt</th></tr></thead>
      <tbody className="divide-y divide-slate-100">{distribution.byFaculty.map((row) => <tr key={row.facultyId} className="hover:bg-slate-50/70"><th scope="row" className="px-3.5 py-2.5 font-medium text-slate-800">{row.facultyName}</th>
        {levels.map(([key]) => <td key={key} className="px-3 py-2.5 text-right tabular-nums text-slate-700">{row[key] ?? 0}</td>)}
        <td className="px-3.5 py-2.5 text-right tabular-nums"><strong className="text-slate-900">{levels.reduce((sum, [key]) => sum + (row[key] ?? 0), 0)}</strong></td></tr>)}</tbody>
    </table></div>}
    </div>
  </section>
    {listOpen && <Modal isOpen title="Sinh viên mức Nặng / Rất nặng" onClose={() => setListOpen(false)} className="report-risk-dialog">
      <p>Danh sách theo kỳ và phạm vi khoa đang chọn.</p>
      {students == null ? <p role="status">Chưa có dữ liệu danh sách sinh viên nguy cơ cao từ máy chủ.</p>
        : students.length === 0 ? <p role="status">Không có sinh viên mức Nặng / Rất nặng trong phạm vi đã chọn.</p>
        : <div className="report-table-wrap"><table className="report-table">
          <thead><tr><th scope="col">MSSV</th><th scope="col">Họ tên</th><th scope="col">Khoa</th><th scope="col">Hồ sơ</th></tr></thead>
          <tbody>{students.map((student, index) => <tr key={student.studentId ?? index}>
            <td>{student.studentCode || "—"}</td><td>{student.studentName || "Chưa có tên"}</td><td>{student.facultyName || "—"}</td>
            <td><button type="button" className="button secondary" disabled={!student.studentId} onClick={() => {
              setListOpen(false);
              setSelectedStudent(student);
            }}>Xem hồ sơ</button></td>
          </tr>)}</tbody>
        </table></div>}
    </Modal>}
    {selectedStudent && <AdminStudentConsultDetailDrawer isOpen appointment={{
      studentId: selectedStudent.studentId,
      studentCode: selectedStudent.studentCode,
      studentName: selectedStudent.studentName,
      facultyName: selectedStudent.facultyName,
      className: selectedStudent.className,
    }} onClose={() => { setSelectedStudent(null); setListOpen(true); }} />}
  </>;
}
