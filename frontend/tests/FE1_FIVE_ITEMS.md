# FE1 — Phân công sửa 5 hạng mục (27/12/2026)

Nhánh triển khai: `feat/fe1-mood-results-insurance`.
Phạm vi: ba task của Trần Thị Hồng Thanh trong `PHAN_CONG_FIX_5_HANG_MUC.md`.

## Checklist frontend

### FE1-1 — Nhật ký tâm trạng
- [x] Ghi mới và sửa đủ 6 khía cạnh, mỗi điểm là số nguyên 1–5 hoặc `null`.
- [x] Chọn lại điểm để bỏ đánh giá; giữ nguyên điểm khi mở chỉnh sửa.
- [x] Gửi đủ 6 trường trong POST/PUT, bao gồm `null` khi xóa điểm đã lưu.
- [x] Hiện chip điểm theo mức áp lực trong lịch sử.
- [x] Biểu đồ SVG so sánh trung bình và xu hướng theo kỳ tuần/tháng.
- [x] Bỏ qua giá trị trống của nhật ký cũ khi tính trung bình; không biến thành điểm 0.
- [x] Component dùng chung: `src/components/mental-health/MoodPressureChart.jsx`. FE2 truyền `logs`, `period`, `fromDate`, `toDate`, `loading`, `error`, `onRetry` từ truy vấn của màn hình tư vấn.

### FE1-2 — Kết quả sau CTSV xác nhận
- [x] Lịch sử tư vấn: phiếu chưa xác nhận hiện thông báo chờ, không có nút mở nội dung.
- [x] Chỉ mở kết quả khi `ctsvVerified === true` và `status === "COMPLETED"`.
- [x] `false`, `null`, thiếu cờ hoặc giá trị không phải boolean đều được xử lý theo hướng chưa duyệt.
- [x] Loại nội dung chuyên môn khỏi dữ liệu frontend sử dụng đối với phiếu chưa duyệt; modal cũng kiểm tra độc lập.
- [x] Modal tách nhận xét, đề xuất tự chăm sóc, hỗ trợ từ nhà trường và phiếu khám chuyên sâu.
- [x] Lịch hẹn đã hoàn tất: đối chiếu theo `appointmentId` để mở đúng phiếu đã duyệt.
- [x] Lỗi tải trạng thái kết quả có nút thử lại; không hiển thị sai thành trạng thái chờ duyệt.

### FE1-3 — OCR thẻ BHYT
- [x] Bỏ toàn bộ mã quét QR/ZXing và hai dependency ZXing.
- [x] Gửi ảnh trực tiếp đến `/health-insurances/extract-from-image`; tải ảnh gốc chạy độc lập.
- [x] Điền đủ 5 trường qua mapping `effectiveDate → validFrom`, `expirationDate → validUntil`, `initialHospital → initialProvider`, `issueAt → issuedAt`.
- [x] Panel kết quả liệt kê cả 5 trường: đã đọc/tự điền hoặc chưa đọc được, bao gồm nơi cấp.
- [x] Chấp nhận mã 10 chữ số, 12 chữ số định danh cá nhân/CCCD hoặc 15 ký tự theo hợp đồng backend hiện tại; giữ nguyên số 0 đầu. Chặn số thẻ sai định dạng, ngày sai hoặc ngày hết hạn trước ngày hiệu lực.
- [x] Ảnh mới không kế thừa giá trị từ thẻ cũ. Thiếu ngày hết hạn trên VssID được giải thích để người dùng bổ sung.
- [x] Lỗi OCR cho phép thử ảnh khác/nhập tay; lỗi lưu ảnh không làm mất dữ liệu OCR đã đọc.

## Kiểm tra và giới hạn tích hợp

- Unit test: `npm test`.
- ESLint: `npm run lint`.
- Ứng dụng chính: `npm run build`.
- Bộ kiểm tra giao diện riêng: `npm run test:ui:build`, sau đó `npm run test:ui:preview` và mở `/tests/ui/fe1FiveItems.html`.
- Tham số `route` chọn `/mental-health?tab=journal`, `/lich-su-kham`, `/lich-hen-cua-toi` hoặc `/profile`.
- Tham số `scenario`: `normal`, `empty`, `loading`, `mood-error`, `results-error`, `ocr-partial`, `ocr-12-digit` (alias `ocr-cccd`), `ocr-error`, `upload-error`.
- Bộ giao diện dùng adapter dữ liệu giả lập, không ghi vào backend thật và không được import vào bản build ứng dụng chính.

Backend không thuộc thay đổi này. Có hai phần cần BE1/BE2 hoàn tất hoặc xác nhận khi tích hợp:

1. **BE1:** `MedicalCheckupServiceImpl` hiện vẫn trả nội dung chuyên môn của phiếu chưa được CTSV duyệt cho sinh viên. Frontend đã chặn hiển thị, nhưng BE1 phải lọc payload ở server theo phân công; chặn frontend không thay thế phân quyền dữ liệu tại API.
2. **BE2:** Kiểm thử Gemini/Cloudinary thật để xác nhận kết quả OCR và cấu hình model. Frontend đã xử lý đúng DTO 5 trường và các trạng thái thiếu/lỗi; bộ kiểm tra giả lập không chứng minh độ chính xác đọc ảnh của Gemini.

Giữ nguyên design system hiện tại, không thêm thư viện UI/chart. Trang đang dùng `StudentMentalHealthPage.css` (khác tên file trong phân công), nên CSS mới của nhật ký được đặt tại `MoodJournal.css` và import trực tiếp vào component để áp dụng được ở cả hai trang tái sử dụng.

## Modal kết quả và bản in

- Tình trạng trao đổi được đặt trước nhận xét; các đoạn đề xuất được hiển thị thành danh sách mà không viết lại nội dung của chuyên gia.
- Ngày tư vấn/thời điểm đề xuất dùng năm đầy đủ và múi giờ Việt Nam. Chức danh được hiển thị khi API cung cấp, không suy diễn từ tên viết tắt.
- Phiếu chuyên sâu có badge “Có đề xuất”, chi tiết hai cột ở desktop và một cột ở mobile.
- Nút In phiếu / Lưu PDF gọi API `/medical-records/{id}/transfer/print` và tái sử dụng mẫu in hiện tại. Chế độ native dialog đặt bản xem trước lên trên modal kết quả, hỗ trợ đóng/quay lại và thử lại khi tải lỗi.
- Chọn lưu thành PDF trong cửa sổ in của trình duyệt. CSS in chỉ đưa tờ phiếu ra giấy/PDF; phần giao diện nền được loại khỏi bố cục in.
