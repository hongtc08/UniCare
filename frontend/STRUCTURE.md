# Cấu trúc phần frontend hồ sơ sức khỏe và lịch hẹn

Giữ các thư mục chính của dự án; gom phần liên quan theo cụm bên trong. Chỉ áp dụng cho phần hồ sơ sức khỏe sinh viên và lịch hẹn trực tuyến.

```text
src/
├── pages/
│   ├── health-profile/
│   │   ├── StudentHealthProfile.jsx
│   │   └── StudentHealthProfile.css
│   └── appointments/
│       ├── DoctorFinder.jsx / DoctorFinder.css
│       ├── BookingSummary.jsx / BookingSummary.css
│       ├── StudentBooking.jsx
│       ├── MyAppointments.jsx
│       └── StudentAppointments.css
├── components/
│   ├── health-profile/
│   │   ├── BmiMeter.jsx / BmiMeter.css
│   │   └── HealthInsuranceCard.jsx / HealthInsuranceCard.css
│   └── appointments/
│       ├── BookingCalendar.jsx
│       ├── SlotPicker.jsx / SlotPicker.css
│       └── AppointmentActionModal.jsx
├── api/
│   ├── healthProfileApi.js
│   └── appointmentApi.js
├── hooks/
│   └── useAppointmentQuery.js
└── utils/
    ├── health-profile/
    │   ├── healthProfile.js
    │   ├── insurance.js
    │   ├── bmi.js
    │   └── profileCompletion.js
    └── appointments.js
```

CSS riêng đi cùng page/component. Hai trang lịch hẹn dùng chung `StudentAppointments.css` trong cụm `pages/appointments`. API và hook mỗi phần hiện chỉ có một file nên giữ trực tiếp trong thư mục chính.

`SlotPicker` dùng được cho sinh viên và màn bác sĩ, nằm trong `components/appointments`. Xem hợp đồng props trong file và hướng dẫn tại `docs/sprint3-student-appointments.md` ở gốc repository.

`pages/Profile.jsx`, Modal, axiosClient, xác thực và session vẫn là thành phần chung. App/Profile chỉ đổi import đến vị trí mới; route và hành vi giữ nguyên. Không di chuyển các cụm quản trị hoặc ca khám của thành viên khác. Test ở `tests/healthProfile.test.mjs`, `tests/appointments.test.mjs` và `tests/ui`.
