import { useEffect, useState } from "react";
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
  return <><section className="report-card" aria-labelledby="risk-report-title">
    <header><h2 id="risk-report-title">Phân bố mức độ DASS-21</h2>
      <button type="button" className="button secondary" onClick={() => setListOpen(true)}>Xem sinh viên Nặng / Rất nặng</button>
    </header>
    <ul className="report-legend">{levels.map(([key, label], index) => <li key={key} data-level={index}>{label}</li>)}</ul>
    <div className="report-bars">
      {scales.map(([key, label]) => {
        const buckets = distribution?.[key] ?? [];
        const ordered = levels.map(([code, name]) => buckets.find((bucket) => bucket.level === name || bucket.level === code));
        const total = ordered.reduce((sum, bucket) => sum + (bucket?.count || 0), 0);
        return <div key={key} className="report-scale">
          <strong>{label}</strong>
          <div className="report-stack" role="img" aria-label={total ? ordered.map((bucket, i) => `${levels[i][1]}: ${bucket?.count ?? 0}`).join(", ") : "Chưa có lượt đánh giá"}>
            {ordered.map((bucket, i) => bucket?.count > 0 && <span key={levels[i][0]} data-level={i}
              style={{ flexGrow: bucket.count }} title={`${levels[i][1]}: ${bucket.count} (${bucket.percent ?? (bucket.count / total * 100).toFixed(1)}%)`}>{bucket.count}</span>)}
          </div>
          <small>{total} lượt</small>
        </div>;
      })}
    </div>
    {distribution?.byFaculty?.length > 0 && <div className="report-table-wrap"><table className="report-table">
      <caption>Phân bố theo khoa</caption>
      <thead><tr><th scope="col">Khoa</th>{levels.map(([key, label]) => <th key={key} scope="col">{label}</th>)}<th scope="col">Tổng lượt</th></tr></thead>
      <tbody>{distribution.byFaculty.map((row) => <tr key={row.facultyId}><th scope="row">{row.facultyName}</th>
        {levels.map(([key]) => <td key={key}>{row[key] ?? 0}</td>)}
        <td><strong>{levels.reduce((sum, [key]) => sum + (row[key] ?? 0), 0)}</strong></td></tr>)}</tbody>
    </table></div>}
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
