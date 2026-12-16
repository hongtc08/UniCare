# Cải thiện giao diện sinh viên UniCare

Nhánh `feat/student-ui-ux-improvements` dựa trên `origin/main` tại `ca6cd05`, đã bao gồm PR #62 (`416316d`).

## Thay đổi

- BHYT: upload ảnh JPG/PNG/WebP tối đa 5 MB; quét QR/barcode bằng ZXing, thử các vùng ảnh khi nhận ảnh chụp màn hình dài; gọi API OCR hiện có khi thiếu dữ liệu. Hỗ trợ ngày có dấu phân cách, ngày dạng ddMMyyyy và ISO. Điền kết quả QR trước khi chờ mạng, xóa thông tin cũ khi chọn ảnh mới và báo rõ trường chưa đọc được.
- Giữ nguyên số thẻ ngoài định dạng để kiểm tra, không cắt số hoặc đoán ngày hết hạn. Validation lưu 10/15 ký tự của backend giữ nguyên. Lưu URL ảnh, xem ảnh gốc từ hồ sơ sinh viên và hồ sơ tham chiếu của chuyên gia.
- Đặt lịch: chọn ngày riêng, chọn chuyên gia và lưới giờ 30 phút riêng, ghi chú ở bước xác nhận. Giữ kiểm tra ca đầy, ca hết hạn và trùng lịch.
- Gom tư vấn/lịch hẹn/lịch sử vào một menu với ba tab, giữ URL cũ và trạng thái chọn trên Sidebar.
- Dashboard: BMI dùng hàm tính chung, trạng thái BHYT, lịch hẹn sắp tới, biểu đồ DASS-21 dùng chung với phân hệ chuyên gia và thao tác nhanh. Sinh viên đăng nhập được chuyển tới dashboard.
- Cẩm nang: feed bài đăng với nhận diện UniCare, ngày đăng và chủ đề. Chữ nằm trên ảnh; Xem thêm nối ngay cuối đoạn xem trước và Thu gọn ngay tại bài. Bài ngắn hiện đầy đủ. Nội dung chi tiết tải khi mở lần đầu và được giữ khi thu gọn. Ảnh luôn nằm dưới chữ; giữ tìm kiếm, bộ lọc và trạng thái lỗi/thử lại.
- Căn lề biểu mẫu cá nhân/BHYT, bỏ đường kẻ trên nút lưu, giảm khoảng cách hàng nút và căn nút xem ảnh sang phải.

Dùng token và kiểu chữ hiện có của phân hệ chuyên gia; không thay đổi backend.

## Kiểm chứng

- `npm test`: 65 kiểm thử, gồm định dạng ngày QR, payload có số thẻ ngoài định dạng và vùng quét ảnh.
- `npm run lint` và `npm run build`: đạt; build còn cảnh báo kích thước bundle.
- Kiểm tra trình duyệt ở 1440/768/390px: luồng đặt lịch, ảnh BHYT, bố cục form, tìm kiếm/lọc cẩm nang, mở/thu gọn bài có và không có ảnh, giữ ảnh dưới chữ, cache nội dung, lỗi tải và focus bàn phím.
- Đã xác minh khả năng giải mã ảnh QR thực tế được cung cấp, không đưa ảnh/payload cá nhân vào source hoặc fixture.

## Chạy bộ dữ liệu giao diện độc lập

Chạy Vite rồi mở `/tests/ui/fe1.html?page=/health-knowledge&scenario=knowledge`.

Các trang khác: `?page=/profile`, `?page=/dashboard&scenario=trend`.

Các tình huống: `scenario=qr-only`, `scenario=knowledge-detail-error`, `scenario=error`.

Harness dùng dữ liệu giả và adapter chặn request tới backend thật. Fixture QR dùng số giả. Khi kiểm thử tích hợp cần backend, cấu hình Cloudinary và khóa AI hợp lệ; OCR có thể không đọc được thông tin không có trong ảnh.
