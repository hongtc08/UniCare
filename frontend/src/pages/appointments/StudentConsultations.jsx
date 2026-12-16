import { NavLink, Outlet } from "react-router-dom";
import "./StudentConsultations.css";
const tabs = [["/lich-kham", "Đặt lịch tư vấn"], ["/lich-hen-cua-toi", "Lịch hẹn của tôi"], ["/lich-su-kham", "Lịch sử tư vấn"]];
export default function StudentConsultations() {
  return <div className="student-consultations"><nav className="consultation-tabs" aria-label="Tư vấn và lịch hẹn">{tabs.map(([to, label]) => <NavLink key={to} to={to}>{label}</NavLink>)}</nav><Outlet /></div>;
}
