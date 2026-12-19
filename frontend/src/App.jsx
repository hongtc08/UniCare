import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";
import { AuthProvider } from "./context/AuthContext";
import { useAuth } from "./hooks/useAuth";
import ProtectedRoute from "./components/ProtectedRoute";
import MainLayout from "./components/layout/MainLayout";
import { ROLE_HOME } from "./config/roles";
import Login from "./pages/Login";
import Dashboard from "./pages/Dashboard";
import Profile from "./pages/Profile";
import MedicalList from "./pages/MedicalList";
import Unauthorized from "./pages/Unauthorized";
import Accounts from "./pages/admin/Accounts";
import ShiftManagement from "./pages/ShiftManagement";
import StudentConsultations from "./pages/appointments/StudentConsultations";
import StudentBooking from "./pages/appointments/StudentBooking";
import MyAppointments from "./pages/appointments/MyAppointments";
import StudentMedicalHistory from "./pages/medical-history/StudentMedicalHistory";
import StudentMentalHealthPage from "./pages/mental-health/StudentMentalHealthPage";
import NotificationsPage from "./pages/notifications/NotificationsPage";
import HealthKnowledgePage from "./pages/knowledge/HealthKnowledgePage";
import GeneralExaminationPage from "./pages/doctor/GeneralExaminationPage";
import DoctorMedicalRecordsPage from "./pages/doctor/DoctorMedicalRecordsPage";
import AdminNotificationsAndHandbooks from "./pages/admin/AdminNotificationsAndHandbooks";
import AdminAppointmentsPage from "./pages/admin/AdminAppointmentsPage";
import AdminCounselingResultsPage from "./pages/admin/AdminCounselingResultsPage";
import AdminReportsPage from "./pages/admin/AdminReportsPage";

function HomeRedirect() {
  const { user } = useAuth();
  return <Navigate to={ROLE_HOME[user?.role] || "/login"} replace />;
}

function UpcomingFeature() {
  return (
    <section className="data-panel upcoming-feature">
      <h1>Chức năng đang được phát triển</h1>
      <p>Phân hệ này sẽ được bổ sung trong sprint tiếp theo.</p>
    </section>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/unauthorized" element={<Unauthorized />} />
          <Route element={<ProtectedRoute />}>
            <Route element={<MainLayout />}>
              <Route path="/notifications" element={<NotificationsPage />} />
              <Route path="/profile" element={<Profile />} />
              <Route path="/health-knowledge" element={<HealthKnowledgePage />} />
              <Route
                element={
                  <ProtectedRoute allowedRoles={["SINH_VIEN", "BAN_QUAN_LY"]} />
                }
              >
                <Route path="/dashboard" element={<Dashboard />} />
              </Route>
              <Route
                element={<ProtectedRoute allowedRoles={["NHAN_VIEN_Y_TE"]} />}
              >
                <Route path="/medical-list" element={<MedicalList />} />
                <Route path="/doctor/appointments" element={<MedicalList />} />
                <Route path="/doctor/checkups/new" element={<GeneralExaminationPage />} />
                <Route path="/doctor/checkups/:id" element={<GeneralExaminationPage />} />
                <Route path="/medical-records" element={<DoctorMedicalRecordsPage />} />
              </Route>
              {/* Phân hệ Quản lý Lịch trực & Mở ca tư vấn: Dành cho Chuyên gia tâm lý và Phòng CTSV */}
              <Route
                element={
                  <ProtectedRoute
                    allowedRoles={["NHAN_VIEN_Y_TE", "BAN_QUAN_LY"]}
                  />
                }
              >
                <Route path="/shifts" element={<ShiftManagement />} />
              </Route>
              <Route element={<ProtectedRoute allowedRoles={["SINH_VIEN"]} />}>
                <Route element={<StudentConsultations />}>
                <Route path="/lich-kham" element={<StudentBooking />} />
                <Route path="/lich-hen-cua-toi" element={<MyAppointments />} />
                <Route path="/lich-su-kham" element={<StudentMedicalHistory />} />
                </Route>
                <Route path="/mental-health" element={<StudentMentalHealthPage />} />
              </Route>
              <Route
                element={<ProtectedRoute allowedRoles={["BAN_QUAN_LY"]} />}
              >
                <Route path="/admin/appointments" element={<AdminAppointmentsPage />} />
                <Route path="/admin/counseling-results" element={<AdminCounselingResultsPage />} />
                <Route path="/admin/reports" element={<AdminReportsPage />} />
                <Route path="/admin/notifications" element={<AdminNotificationsAndHandbooks />} />
                <Route path="/admin/settings" element={<UpcomingFeature />} />
                <Route path="/admin/accounts" element={<Accounts />} />
              </Route>
            </Route>
          </Route>
          <Route path="*" element={<HomeRedirect />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
