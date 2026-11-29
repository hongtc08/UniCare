# Đặt lịch và lịch hẹn sinh viên

Nhánh: `feature/sp3-student-booking`. Hai màn hình dùng dữ liệu API, không tạo lịch hẹn mẫu hoặc lưu thành công trên giao diện khi máy chủ thất bại.

## Màn hình

- `/lich-kham`: ngày và dịch vụ → bác sĩ và ca khám → triệu chứng và xác nhận.
- `/lich-hen-cua-toi`: lọc trạng thái, mã hẹn, hủy hoặc dời lịch kèm lý do.
- Sinh viên truy cập qua sidebar hoặc tìm kiếm của header. Các route có kiểm tra vai trò.

## API

Các API đã có trong backend tại thời điểm triển khai:

| Thao tác | Endpoint | Dữ liệu gửi |
| --- | --- | --- |
| Ca khám | `GET /api/shifts` | Query `fromDate`, `toDate`, `serviceType` hoặc `date` |
| Lịch của sinh viên | `GET /api/appointments/my-appointments` | Sinh viên được xác định từ JWT |
| Hủy | `PUT /api/appointments/{id}/cancel` | `{ "reason": "…" }` |
| Dời | `PUT /api/appointments/{id}/reschedule` | `{ "newShiftId": 123, "reason": "…" }` |

**API còn thiếu:** backend checkout hiện chưa có endpoint tạo lịch. Frontend đã chuẩn bị `POST /api/appointments` với `{ "shiftId": 123, "reasonSymptoms": "…" }`. Khi endpoint chưa tồn tại, giao diện hiển thị lỗi và giữ dữ liệu người dùng, không báo đã đặt lịch.

Bộ lọc theo ảnh tham chiếu: chuyên khoa (ánh xạ `serviceType`), cơ sở y tế và checkbox chỉ hiện lịch còn trống. Checkbox mặc định bật; bỏ chọn để thấy cả ca đầy/không khả dụng (các ca này bị khóa trong SlotPicker).

**API cơ sở y tế cần bổ sung:** `GET /api/facilities` trả `{ "success": true, "data": [{ "id": 1, "name": "Tên cơ sở y tế" }] }`. `GET /api/shifts` cần nhận query `facilityId` và trả `facilityId` trong mỗi ca khám. Frontend chỉ lấy danh mục từ API, không hardcode tên cơ sở hoặc danh sách bác sĩ. Khi danh mục chưa tải được, bộ lọc ở “Tất cả cơ sở y tế”, có nút thử lại và không chặn các ca khám/dịch vụ khác.

Endpoint tạo lịch cần trả `ApiResponse<AppointmentResponse>` có `data.id`, `appointmentCode`, `status`, `shiftDate`, `startTime`, `endTime`, `doctorName`. Backend phải xác định sinh viên từ JWT, kiểm tra chồng lấn thời gian, giữ chỗ bằng transaction/khóa, từ chối ca đầy/đã qua và xác nhận ngay. Nhóm backend cần triển khai endpoint này trước khi thử đặt mới xuyên suốt.

Giới hạn kiểm tra frontend: chỉ hỗ trợ ngăn chọn ca theo dữ liệu tải về, không thể đảm bảo chống tranh chấp đồng thời. Backend vẫn là nơi quyết định cuối cùng. Backend dời lịch hiện kiểm tra trùng `shiftId`; cần kiểm tra khoảng thời gian giao nhau giữa các ca khác ID để bảo đảm quy tắc không trùng giờ.

## SlotPicker cho màn Bác sĩ

```jsx
// Ví dụ import từ src/pages/SomeDoctorPage.jsx
import SlotPicker from "../components/appointments/SlotPicker";
import { normalizeShift } from "../utils/appointments";

<SlotPicker
  slots={shiftResponses.map(normalizeShift)}
  value={selectedShiftId}
  onChange={(shift) => setSelectedShiftId(shift.id)}
  appointments={targetStudentAppointments}
  excludedAppointmentId={appointment.id}
  excludedShiftId={appointment.shiftId}
  disabled={saving}
/>
```

`appointments` phải là lịch của sinh viên mục tiêu. Không truyền toàn bộ lịch của bác sĩ để kiểm tra trùng giờ. Component tự khóa ca đầy, đã đóng, đã qua giờ, trùng lịch và ca hiện tại khi dời. Dùng `now` để kiểm thử thời gian xác định. `value` là ID; callback trả toàn bộ ca đã chọn.

Đặt `showDoctor` khi hiển thị ca của nhiều bác sĩ cùng lúc.

Đặt `compact` khi chỉ muốn hiển thị giờ bắt đầu trên các ô nhỏ như khung chi tiết lịch khám. Nhãn truy cập và tooltip vẫn có giờ kết thúc, phòng khám và trạng thái/chỗ trống. `BookingSummary` dùng lưới ba cột, thẻ bác sĩ, loại lịch khám và ghi chú tùy chọn theo ảnh tham chiếu. Ghi chú được giữ nguyên giữa bước chọn giờ và bước xác nhận; chỉ gửi yêu cầu tạo lịch ở bước 3.

## Thiết kế và kiểm tra

Kế thừa shell, font, màu xanh và token của UniCare. Ảnh tham chiếu quyết định lịch tháng, chú giải dưới lịch và tóm tắt bên phải; wizard bổ sung tiến trình ba bước. Desktop bố cục ba cột, xuống hai rồi một cột khi thu nhỏ. Các trạng thái chưa có ca, lỗi mạng, đang tải, lưu thất bại và lưu thành công đều có phản hồi. Test fixtures chỉ nằm trong tests.

Chạy `npm test`, `npm run build`, `npm run lint` từ `frontend`.

Bộ kiểm tra UI riêng: `npm run test:ui:build` rồi `npm run test:ui:preview`. Mở `http://127.0.0.1:5176/tests/ui/appointments.html`; thêm `?scenario=empty` hoặc `?scenario=error` để kiểm tra trạng thái trống/lỗi. Chỉ sử dụng origin kiểm thử này, không mở harness trong origin đang dùng cho tài khoản thật. Harness cung cấp phiên đăng nhập giả và chặn mọi API bằng adapter trong bộ nhớ. Các thao tác không tới database; tải lại trang sẽ đặt lại dữ liệu. Bundle kiểm thử nằm trong `.taste-skill/qa-build`, được Git bỏ qua và tách khỏi build sản phẩm.

Đã kiểm tra thủ công trên browser: chọn ngày/dịch vụ, chọn bác sĩ, ca đầy bị khóa, nhập triệu chứng, xác nhận và hiện mã hẹn, danh sách và số lượng trạng thái, từ chối lý do chỉ có khoảng trắng, hủy lịch, dời lịch và hiển thị giờ mới. Kiểm tra responsive ở 1440/768/390px. Ba panel đầu trang có chiều cao theo nội dung như ảnh tham chiếu: không ép bằng nhau để tránh tạo vùng trống nhân tạo.

Kết quả kiểm tra bản build riêng: 23/23 unit/contract test, ESLint và build đạt; kiểm tra bố cục tự động không còn lỗi bắt buộc. Hai cảnh báo được chấp nhận: nhãn phụ/ngày trong lịch dùng chữ 11–12px theo mật độ của giao diện hiện có, và ba panel có chiều cao khác nhau như ảnh tham chiếu. Nội dung nhập và dữ liệu chính dùng 13–14px. Đã xem ảnh desktop/tablet/mobile: không cắt chữ hoặc tràn ngang; thứ tự mobile là dịch vụ, lịch, tóm tắt. Các kịch bản API lỗi có thông báo và nút thử lại; không chuyển thành dữ liệu mẫu.
