// Isolated browser QA harness. Not imported by the production app or included in its build.
// No requests reach the real backend; all mutations affect this in-memory test dataset only.
import { createRoot } from "react-dom/client";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import { AuthProvider } from "../../src/context/AuthContext";
import MainLayout from "../../src/components/layout/MainLayout";
import StudentBooking from "../../src/pages/appointments/StudentBooking";
import Dashboard from "../../src/pages/Dashboard";
import StudentHealthProfile from "../../src/pages/health-profile/StudentHealthProfile";
import HealthKnowledgePage from "../../src/pages/knowledge/HealthKnowledgePage";
import StudentConsultations from "../../src/pages/appointments/StudentConsultations";
import StudentMedicalHistory from "../../src/pages/medical-history/StudentMedicalHistory";
import MyAppointments from "../../src/pages/appointments/MyAppointments";
import axiosClient from "../../src/api/axiosClient";
import { todayInVietnam } from "../../src/utils/appointments";
import "../../src/global.css";
import "../../src/App.css";

const date = todayInVietnam(new Date(Date.now() + 2 * 86400000));
const scenario = new URLSearchParams(window.location.search).get("scenario");
const user = { username: "QA_STUDENT", fullName: "Sinh viên kiểm thử", role: "SINH_VIEN", userId: 9001 };
// A fake token is used solely to render the real shell. The adapter below intercepts every request.
localStorage.setItem("user", JSON.stringify(user));
localStorage.setItem("token", `test.${btoa(JSON.stringify({ sub: user.username, role: user.role, userId: user.userId, exp: Math.floor(Date.now() / 1000) + 86400 }))}.test`);
const shifts = [
  { id: 11, doctorId: 81, doctorName: "Nguyễn Minh Anh", shiftDate: date, startTime: "09:00:00", endTime: "09:30:00", room: "Phòng khám 101", serviceType: "TU_VAN_TAM_LY", maxSlots: 10, bookedSlots: 4, status: "OPEN" },
  { id: 12, doctorId: 81, doctorName: "Nguyễn Minh Anh", shiftDate: date, startTime: "09:30:00", endTime: "10:00:00", room: "Phòng khám 101", serviceType: "TU_VAN_TAM_LY", maxSlots: 10, bookedSlots: 10, status: "FULL" },
  { id: 13, doctorId: 81, doctorName: "Nguyễn Minh Anh", shiftDate: date, startTime: "10:30:00", endTime: "11:00:00", room: "Phòng khám 101", serviceType: "TU_VAN_TAM_LY", maxSlots: 10, bookedSlots: 1, status: "OPEN" },
  { id: 14, doctorId: 82, doctorName: "Trần Quốc Huy", shiftDate: date, startTime: "14:00:00", endTime: "14:30:00", room: "Phòng khám 102", serviceType: "TU_VAN_TAM_LY", maxSlots: 8, bookedSlots: 2, status: "OPEN" },
];
let appointments = [{ id: 1, appointmentCode: "QA-LH-001", shiftId: 14, shiftDate: date, startTime: "14:00:00", endTime: "14:30:00", doctorName: "Trần Quốc Huy", shiftType: "TU_VAN_TAM_LY", room: "Phòng khám 102", status: "CONFIRMED", reasonSymptoms: "Dữ liệu kiểm thử giao diện" }];
axiosClient.defaults.adapter = async (config) => {
  await new Promise((resolve) => setTimeout(resolve, 150));
  if (scenario === "error") throw new Error("Lỗi kết nối trong bộ kiểm thử. Thử lại để kiểm tra trạng thái lỗi.");
  if (scenario === "empty" && config.method === "get") return { data: { success: true, data: [] }, status: 200, statusText: "OK", headers: {}, config };
  let data;
  if (config.url === "/health-profile") data = {height:165,weight:55,bloodType:"O"};
  else if (config.url === "/health-profile/personal-info") data = {studentId:9001,fullName:user.fullName,studentCode:"QA9001"};
  else if (config.url === "/health-insurances/card-image") {
    if (!(config.data instanceof FormData)) throw new Error("Upload must be multipart FormData");
    data = {secureUrl:"/tests/ui/test-card.svg"};
  }
  else if (config.url === "/health-insurances/extract-from-image" && scenario === "qr-only") throw new Error("Không đọc được phần chữ: ảnh chỉ chứa QR.");
  else if (config.url === "/health-insurances/extract-from-image") data = {cardNumber:"1234567890",effectiveDate:"2026-01-01",expirationDate:"2026-12-31",initialHospital:"Trạm y tế trường"};
  else if (config.url === "/health-insurances") data = [{id:1,studentId:9001,cardNumber:"1234567890",effectiveDate:"2026-01-01",expirationDate:"2026-12-31",initialHospital:"Trạm y tế trường",cardImageUrl:"/tests/ui/test-card.svg"}];
  else if (config.url === "/health-insurances/1") data = {id:1,...JSON.parse(config.data)};
  else if (config.url?.startsWith("/handbooks")) {
    if (config.url !== "/handbooks") {
      window.__qaHandbookDetailCalls = (window.__qaHandbookDetailCalls || 0) + 1;
      if (scenario === "knowledge-detail-error") throw new Error("Lỗi tải nội dung bài viết trong bộ kiểm thử.");
    }
    const article={id:1,title:"Chăm sóc sức khỏe tinh thần mỗi ngày",topic:"STRESS_MANAGEMENT",publishedAt:"2026-12-14T08:00:00",content:"Đoạn mở đầu.\n\n![Minh họa](/tests/ui/test-card.svg)\n\nĐoạn sau ảnh.",summary:"Những thói quen giúp bạn cân bằng việc học và nghỉ ngơi."};
    const articles = scenario?.startsWith("knowledge") ? [
      {...article, title:"Mùa thi không cần hoàn hảo: học vừa sức, chăm mình đủ đầy", summary:"Những bước nhỏ giúp bạn sắp xếp việc học và dành thời gian cho bản thân trong mùa thi.", content:"## Bắt đầu từ một việc nhỏ\n\nNội dung minh họa cho bộ kiểm thử giao diện.\n\n![Góc học tập](/tests/ui/test-card.svg)\n\n## Dành chỗ cho khoảng nghỉ\n\nĐoạn sau ảnh.\n\n- Việc học\n- Khoảng nghỉ"},
      {...article,id:2,title:"Tạo một khoảng nghỉ giữa ngày bận rộn",topic:"RELAXATION",content:"Nội dung kiểm thử cho bài viết không có ảnh. ".repeat(12) + " Kết thúc bài không ảnh.",summary:"Tìm một khoảng dừng vừa đủ trong lịch học và sinh hoạt của bạn."},
      {...article,id:3,title:"Lắng nghe cảm xúc, bắt đầu từ những điều nhỏ",topic:"EMOTION_BALANCE",content:"Nội dung kiểm thử giao diện và tìm kiếm.",summary:"Một góc nhìn nhẹ nhàng để hiểu và ghi lại cảm xúc mỗi ngày."},
      {...article,id:4,title:"Một buổi tối thư thái trước khi đi ngủ",topic:"SLEEP_HYGIENE",content:"Nội dung kiểm thử cho chủ đề giấc ngủ.",summary:"Sắp xếp lại nhịp sinh hoạt sau một ngày nhiều công việc."},
    ] : [article];
    data=config.url === "/handbooks"
      ? articles.filter(item=>(!config.params?.topic||item.topic===config.params.topic)&&(!config.params?.keyword||item.title.toLowerCase().includes(config.params.keyword.toLowerCase())))
      : articles.find(item=>String(item.id)===config.url.split("/").at(-1)) || article;
  }
  else if (config.url === "/mental-health/dass21/history") data = scenario === "trend" ? {scoreTrend:[{id:1,testDate:"2026-11-16",depressionScore:12,anxietyScore:10,stressScore:18},{id:2,testDate:"2026-12-01",depressionScore:8,anxietyScore:8,stressScore:14},{id:3,testDate:"2026-12-14",depressionScore:6,anxietyScore:4,stressScore:10}],latestResult:{id:3,testDate:"2026-12-14",depressionScore:6,anxietyScore:4,stressScore:10}} : { scoreTrend: [], latestResult: null };
  else if (config.url === "/shifts") data = shifts.filter((shift) => (!config.params.date || shift.shiftDate === config.params.date) && (!config.params.serviceType || shift.serviceType === config.params.serviceType) && (!config.params.fromDate || shift.shiftDate >= config.params.fromDate) && (!config.params.toDate || shift.shiftDate <= config.params.toDate));
  else if (config.url === "/appointments/my-appointments") data = appointments;
  else if (config.method === "post" && config.url === "/appointments") {
    const body = JSON.parse(config.data);
    const slot = shifts.find((shift) => shift.id === body.shiftId);
    slot.bookedSlots += 1;
    data = { ...slot, id: appointments.length + 1, shiftId: slot.id, appointmentCode: `QA-LH-00${appointments.length + 1}`, shiftType: slot.serviceType, reasonSymptoms: body.reasonSymptoms, status: "CONFIRMED" };
    appointments = [...appointments, data];
  } else if (config.method === "put") {
    const id = Number(config.url.split("/")[2]);
    const body = JSON.parse(config.data);
    const original = appointments.find((item) => item.id === id);
    data = config.url.endsWith("/cancel") ? { ...original, status: "CANCELED", cancelRescheduleReason: body.reason } : { ...original, ...shifts.find((shift) => shift.id === body.newShiftId), id, shiftId: body.newShiftId, status: "CONFIRMED", cancelRescheduleReason: body.reason };
    appointments = appointments.map((item) => item.id === id ? data : item);
  } else throw new Error(`Unexpected QA request: ${config.method} ${config.url}`);
  return { data: { success: true, data }, status: 200, statusText: "OK", headers: {}, config };
};

createRoot(document.getElementById("root")).render(<AuthProvider><MemoryRouter initialEntries={[new URLSearchParams(location.search).get("page") || "/lich-kham"]}><Routes><Route element={<MainLayout />}><Route path="/dashboard" element={<Dashboard />} /><Route path="/profile" element={<StudentHealthProfile />} /><Route path="/health-knowledge" element={<HealthKnowledgePage />} /><Route element={<StudentConsultations />}><Route path="/lich-su-kham" element={<StudentMedicalHistory />} /><Route path="/lich-kham" element={<StudentBooking />} /><Route path="/lich-hen-cua-toi" element={<MyAppointments />} /></Route></Route></Routes></MemoryRouter></AuthProvider>);
