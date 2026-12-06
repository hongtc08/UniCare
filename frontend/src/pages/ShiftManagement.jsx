import ShiftManagementView from "../components/shifts/ShiftManagementView";
import { useAuth } from "../hooks/useAuth";
import { readSession } from "../utils/session";

/**
 * Trang Quản lý Lịch trực & Mở ca tư vấn tuần
 * - Tích hợp trực tiếp với authentication state từ `useAuth()`.
 * - Tự động trích xuất `userRole` và `userId`.
 * - Không còn bất kỳ UI Mock hay switcher nào.
 */
export default function ShiftManagement() {
  const { user } = useAuth();

  // Chuẩn hóa role sang 'ADMIN' hoặc 'DOCTOR'
  // Dự án hỗ trợ role 'BAN_QUAN_LY' (Phòng CTSV) và 'NHAN_VIEN_Y_TE' (Chuyên gia tâm lý)
  const userRole =
    user?.role === "ADMIN" || user?.role === "BAN_QUAN_LY"
      ? "ADMIN"
      : user?.role === "DOCTOR" || user?.role === "NHAN_VIEN_Y_TE"
      ? "DOCTOR"
      : "ADMIN";

  // Lấy userId từ user profile hoặc decode từ JWT token (readSession)
  let numericUserId = user?.id || user?.userId || user?.doctorId;
  if (!numericUserId || typeof numericUserId === "string" && !/^\d+$/.test(numericUserId)) {
    const session = readSession();
    if (session?.userId) {
      numericUserId = session.userId;
    }
  }

  const currentUserId = numericUserId || null;
  const currentUserName = user?.fullName || user?.name || user?.username || "Chuyên gia tâm lý";

  return (
    <div className="min-h-screen bg-slate-50/50 pb-12">
      <ShiftManagementView
        userRole={userRole}
        currentUserId={currentUserId}
        currentUserName={currentUserName}
        onShiftSelect={(shift) => {
          console.log("Ca tư vấn được chọn:", shift);
        }}
      />
    </div>
  );
}
