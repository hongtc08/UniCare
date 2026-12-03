import { Link } from "react-router-dom";

import { emergencySteps } from "../../api/emergencyIntakeApi";

const dateTime = new Intl.DateTimeFormat("vi-VN", {
  dateStyle: "short", timeStyle: "short", timeZone: "Asia/Ho_Chi_Minh",
});
const metrics = [
  ["inProgressCount", "Ca đang xử lý"],
  ["firstAidCount", "Đang sơ cứu"],
  ["transferringCount", "Đang chuyển viện"],
  ["completedTodayCount", "Đã kết thúc hôm nay"],
];

export function EmergencyStats({ query }) {
  return <section aria-label="Thống kê ca cấp cứu">
    {query.error
      ? <EmergencyError query={query} />
      : <dl className="emergency-stats">
        {metrics.map(([key, label]) => <div key={key}>
          <dt>{label}</dt><dd>{query.data[key] ?? "—"}</dd>
        </div>)}
      </dl>}
  </section>;
}

export function EmergencyError({ query }) {
  return <div className="emergency-query-error">
    <p role="alert">{query.error}</p>
    <button type="button" className="emergency-button" onClick={query.reload}>Thử lại</button>
  </div>;
}

export function EmergencyCaseTable({ query, page, onPageChange, onChangeProgress, clinicianId }) {
  if (query.loading) return <p role="status">Đang tải danh sách ca cấp cứu…</p>;
  if (query.error) return <EmergencyError query={query} />;
  const { items, totalElements, totalPages, hasNext, hasPrevious } = query.data;

  return <>
    {items.length ? <div className="emergency-table-scroll" role="region" tabIndex={0} aria-label="Bảng ca cấp cứu">
      <table className="emergency-table">
        <thead><tr>{["Mã ca", "Sinh viên", "Tiếp nhận", "Loại cấp cứu", "Mức độ", "Bước xử lý", "Thao tác"]
          .map((label) => <th key={label} scope="col">{label}</th>)}</tr></thead>
        <tbody>{items.map((item) => <tr key={item.id}>
          <th scope="row">{item.checkupCode || item.id}</th>
          <td>{item.studentName || "—"}<small>{item.studentCode}</small></td>
          <td>{item.createdAt ? dateTime.format(new Date(item.createdAt)) : "—"}</td>
          <td>{item.emergencyType || "—"}</td>
          <td>{item.emergencyLevel || "—"}</td>
          <td>{item.currentStepLabel || emergencySteps[item.currentStep] || "—"}</td>
          <td><div className="emergency-row-actions">
            <Link to={`/doctor/checkups/${encodeURIComponent(item.id)}`}>Xử trí / Mở phiếu khám</Link>
            {item.status === "DRAFT" && (clinicianId == null || item.staffId == null || String(item.staffId) === String(clinicianId)) && <button type="button" className="emergency-button"
              onClick={() => onChangeProgress(item)}>Cập nhật bước xử lý</button>}
          </div></td>
        </tr>)}</tbody>
      </table>
    </div> : <p role="status" className="emergency-muted">Không có ca cấp cứu trên trang này.</p>}
    <div className="emergency-pagination">
      <span>{totalElements} ca · Trang {totalPages ? page + 1 : 0}/{totalPages}</span>
      <div>
        <button type="button" className="emergency-button" disabled={!hasPrevious} onClick={() => onPageChange(page - 1)}>Trang trước</button>
        <button type="button" className="emergency-button" disabled={!hasNext} onClick={() => onPageChange(page + 1)}>Trang sau</button>
      </div>
    </div>
  </>;
}
