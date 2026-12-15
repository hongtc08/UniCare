package com.unicare.application.service;

import com.unicare.application.dto.response.DashboardReportResponse;
import com.unicare.application.dto.response.DashboardReportResponse.AppointmentPerformance;
import com.unicare.application.dto.response.DashboardReportResponse.Dass21Distribution;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyDass21Summary;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyInsuranceSummary;
import com.unicare.application.dto.response.DashboardReportResponse.HealthInsuranceStats;
import com.unicare.application.dto.response.DashboardReportResponse.LevelBucket;
import com.unicare.application.dto.response.DashboardReportResponse.SpecialistReferrals;
import com.unicare.application.service.impl.DashboardReportServiceImpl;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.AcademicClass;
import com.unicare.domain.entity.Dass21Result;
import com.unicare.domain.entity.Faculty;
import com.unicare.domain.entity.HealthInsurance;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.TransferRecord;
import com.unicare.domain.repository.AppointmentRepository;
import com.unicare.domain.repository.Dass21ResultRepository;
import com.unicare.domain.repository.FacultyRepository;
import com.unicare.domain.repository.HealthInsuranceRepository;
import com.unicare.domain.repository.StudentRepository;
import com.unicare.domain.repository.TransferRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test: DashboardReportServiceImpl (4 Nhóm Báo cáo Tổng hợp UC-14)")
class DashboardReportServiceImplTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-14T03:00:00Z"), // 2026-12-14 10:00 +07:00
            ReportDateRangeHelper.VIETNAM_ZONE
    );

    @Mock
    private FacultyRepository facultyRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private Dass21ResultRepository dass21ResultRepository;

    @Mock
    private TransferRecordRepository transferRecordRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private HealthInsuranceRepository healthInsuranceRepository;

    private DashboardReportServiceImpl service;

    private Faculty itFaculty;
    private Faculty seFaculty;
    private Student studentIt1;
    private Student studentIt2;
    private Student studentSe1;
    private Student studentNoFaculty;

    @BeforeEach
    void setUp() {
        service = new DashboardReportServiceImpl(
                facultyRepository,
                studentRepository,
                dass21ResultRepository,
                transferRecordRepository,
                appointmentRepository,
                healthInsuranceRepository,
                FIXED_CLOCK
        );

        itFaculty = Faculty.builder().id(1).facultyCode("CNTT").facultyName("Khoa Công nghệ Thông tin").build();
        seFaculty = Faculty.builder().id(2).facultyCode("KTPM").facultyName("Khoa Kỹ thuật Phần mềm").build();

        AcademicClass itClass = AcademicClass.builder().id(10).classCode("KTPM2024").faculty(itFaculty).build();
        AcademicClass seClass = AcademicClass.builder().id(20).classCode("SE2024").faculty(seFaculty).build();

        studentIt1 = Student.builder().id(101L).studentCode("24520001").academicClass(itClass).build();
        studentIt2 = Student.builder().id(102L).studentCode("24520002").academicClass(itClass).build();
        studentSe1 = Student.builder().id(201L).studentCode("24520003").academicClass(seClass).build();
        studentNoFaculty = Student.builder().id(301L).studentCode("24520004").academicClass(null).build();
    }

    @Test
    @DisplayName("Tổng hợp đầy đủ 4 nhóm báo cáo toàn trường theo Học kỳ 1 (gồm cả phân nhóm Khoa, Tháng & ranh giới BHYT 30 ngày)")
    void getDashboardReport_SemesterSchoolWide_Success() {
        Faculty unnamedFaculty = Faculty.builder().id(3).facultyCode("KHMT").facultyName(null).build();
        when(facultyRepository.findAll()).thenReturn(List.of(seFaculty, itFaculty, unnamedFaculty));

        // 4 SV CNTT, 3 SV KTPM, 1 SV chưa phân khoa => Tổng 8 SV
        when(studentRepository.countStudentsGroupedByFaculty(null)).thenReturn(Arrays.asList(
                new Object[]{1, "Khoa Công nghệ Thông tin", 4L},
                new Object[]{2, "Khoa Kỹ thuật Phần mềm", 3L},
                new Object[]{null, null, 1L},
                null,
                new Object[]{1, "Khoa Công nghệ Thông tin", null}
        ));

        // 5 lượt DASS-21:
        // - studentIt1 có 2 bài Nặng & Rất nặng => chỉ tính 1 SV nguy cơ cao
        // - studentIt2 có 1 bài Vừa
        // - studentSe1 có 1 bài Nhẹ
        // - studentNoFaculty có 1 bài Bình thường (giá trị chuỗi không hợp lệ fallback NORMAL)
        Dass21Result r1 = Dass21Result.builder().id(1L).student(studentIt1)
                .depressionLevel("Nặng").anxietyLevel("Vừa").stressLevel("Nhẹ").build();
        Dass21Result r2 = Dass21Result.builder().id(2L).student(studentIt1)
                .depressionLevel("Rất nặng").anxietyLevel("Nặng").stressLevel("Rất nặng").build();
        Dass21Result r3 = Dass21Result.builder().id(3L).student(studentIt2)
                .depressionLevel("Bình thường").anxietyLevel("Vừa").stressLevel("Nhẹ").build();
        Dass21Result r4 = Dass21Result.builder().id(4L).student(studentSe1)
                .depressionLevel("Nhẹ").anxietyLevel("Bình thường").stressLevel("Bình thường").build();
        Dass21Result r5 = Dass21Result.builder().id(5L).student(studentNoFaculty)
                .depressionLevel(null).anxietyLevel("UNKNOWN").stressLevel("Bình thường").build();
        when(dass21ResultRepository.findForDashboardReport(any(), any(), eq(null)))
                .thenReturn(List.of(r1, r2, r3, r4, r5));

        // 3 Phiếu đề xuất khám chuyên sâu (2 CNTT ở tháng 12/2026 và 01/2027, 1 KTPM ở tháng 10/2026)
        TransferRecord tr1 = TransferRecord.builder().id(1L)
                .medicalCheckup(MedicalCheckup.builder().student(studentIt1).build())
                .transferredAt(OffsetDateTime.of(2026, 12, 10, 9, 0, 0, 0, ZoneOffset.ofHours(7)))
                .build();
        TransferRecord tr2 = TransferRecord.builder().id(2L)
                .medicalCheckup(MedicalCheckup.builder().student(studentIt2).build())
                .transferredAt(OffsetDateTime.of(2027, 1, 5, 14, 0, 0, 0, ZoneOffset.ofHours(7)))
                .build();
        TransferRecord tr3 = TransferRecord.builder().id(3L)
                .medicalCheckup(MedicalCheckup.builder().student(studentSe1).build())
                .transferredAt(OffsetDateTime.of(2026, 10, 20, 8, 30, 0, 0, ZoneOffset.ofHours(7)))
                .build();
        when(transferRecordRepository.findForDashboardReport(any(), any(), eq(null)))
                .thenReturn(List.of(tr1, tr2, tr3));

        // Lịch hẹn: 2 CONFIRMED, 6 COMPLETED, 1 CANCELED, 1 CANCELLED, 2 NO_SHOW => tổng 12
        when(appointmentRepository.countStatusForDashboardReport(
                eq(LocalDate.of(2026, 9, 1)), eq(LocalDate.of(2027, 2, 1)), eq(null)
        )).thenReturn(Arrays.asList(
                new Object[]{"CONFIRMED", 2L},
                new Object[]{"COMPLETED", 6L},
                new Object[]{"CANCELED", 1L},
                new Object[]{"CANCELLED", 1L},
                new Object[]{"NO_SHOW", 2L},
                new Object[]{"OTHER", 5L},
                null,
                new Object[]{null, 1L}
        ));

        // Thẻ BHYT (today = 2026-12-14, soonThreshold = 2027-01-13):
        // - expired: 2026-12-13 (today - 1) & null
        // - expiringSoon: 2026-12-14 (today) & 2027-01-12 (today + 29)
        // - active: 2027-01-13 (today + 30) & 2027-06-30
        LocalDate today = LocalDate.of(2026, 12, 14);
        HealthInsurance hiExpired = HealthInsurance.builder().student(studentIt1).expirationDate(today.minusDays(1)).build();
        HealthInsurance hiNullExp = HealthInsurance.builder().student(studentIt2).expirationDate(null).build();
        HealthInsurance hiToday = HealthInsurance.builder().student(studentSe1).expirationDate(today).build();
        HealthInsurance hiDay29 = HealthInsurance.builder().student(studentSe1).expirationDate(today.plusDays(29)).build();
        HealthInsurance hiDay30 = HealthInsurance.builder().student(studentIt1).expirationDate(today.plusDays(30)).build();
        HealthInsurance hiActive = HealthInsurance.builder().student(studentNoFaculty).expirationDate(today.plusDays(120)).build();
        when(healthInsuranceRepository.findForDashboardReport(null))
                .thenReturn(List.of(hiExpired, hiNullExp, hiToday, hiDay29, hiDay30, hiActive));

        DashboardReportResponse response = service.getDashboardReport("SEMESTER", 2026, null, "1", null);

        // 1. Filter & KPIs
        assertThat(response.getFilter().getPeriodType()).isEqualTo("SEMESTER");
        assertThat(response.getFilter().getSemester()).isEqualTo(1);
        assertThat(response.getFilter().getMonth()).isNull();
        assertThat(response.getSummaryKpis().getTotalStudents()).isEqualTo(8L);
        assertThat(response.getSummaryKpis().getTotalDass21Tests()).isEqualTo(5L);
        assertThat(response.getSummaryKpis().getHighRiskStudentCount()).isEqualTo(1L); // studentIt1 duy nhất
        assertThat(response.getSummaryKpis().getTotalAppointments()).isEqualTo(12L);
        assertThat(response.getSummaryKpis().getCompletedAppointments()).isEqualTo(6L);
        assertThat(response.getSummaryKpis().getNoShowRate()).isEqualTo(16.7);
        assertThat(response.getSummaryKpis().getTotalSpecialistReferrals()).isEqualTo(3L);
        assertThat(response.getSummaryKpis().getInsuranceCoverageRate()).isEqualTo(75.0);
        assertThat(response.getSummaryKpis().getExpiringOrExpiredInsuranceCount()).isEqualTo(4L);

        // 2. Báo cáo 1: DASS-21
        Dass21Distribution dass = response.getDass21Distribution();
        assertThat(dass.getDepression()).extracting(LevelBucket::getLevel)
                .containsExactly("Bình thường", "Nhẹ", "Vừa", "Nặng", "Rất nặng");
        assertThat(dass.getDepression()).extracting(LevelBucket::getCount)
                .containsExactly(2L, 1L, 0L, 1L, 1L);
        assertThat(dass.getDepression().get(0).getPercent()).isEqualTo(40.0);
        assertThat(dass.getByFaculty()).hasSize(3);
        FacultyDass21Summary topFaculty = dass.getByFaculty().get(0);
        assertThat(topFaculty.getFacultyId()).isEqualTo(1);
        assertThat(topFaculty.getModerate()).isEqualTo(1L);
        assertThat(topFaculty.getSevere()).isEqualTo(1L);
        assertThat(topFaculty.getExtremelySevere()).isEqualTo(1L);

        // 3. Báo cáo 2: Đề xuất khám chuyên sâu
        SpecialistReferrals referrals = response.getSpecialistReferrals();
        assertThat(referrals.getTotalCount()).isEqualTo(3L);
        assertThat(referrals.getByFaculty()).hasSize(2);
        assertThat(referrals.getByFaculty().get(0).getFacultyName()).isEqualTo("Khoa Công nghệ Thông tin");
        assertThat(referrals.getByFaculty().get(0).getCount()).isEqualTo(2L);
        assertThat(referrals.getByMonth()).extracting(DashboardReportResponse.MonthCountItem::getLabel)
                .containsExactly("09/2026", "10/2026", "11/2026", "12/2026", "01/2027");
        assertThat(referrals.getByMonth()).extracting(DashboardReportResponse.MonthCountItem::getCount)
                .containsExactly(0L, 1L, 0L, 1L, 1L);

        // 4. Báo cáo 3: Hiệu suất lịch hẹn
        AppointmentPerformance perf = response.getAppointmentPerformance();
        assertThat(perf.getTotal()).isEqualTo(12L);
        assertThat(perf.getConfirmed()).isEqualTo(2L);
        assertThat(perf.getCompleted()).isEqualTo(6L);
        assertThat(perf.getCanceled()).isEqualTo(2L);
        assertThat(perf.getNoShow()).isEqualTo(2L);
        assertThat(perf.getCompletedRate()).isEqualTo(50.0);
        assertThat(perf.getCanceledRate()).isEqualTo(16.7);
        assertThat(perf.getNoShowRate()).isEqualTo(16.7);

        // 5. Báo cáo 4: BHYT
        HealthInsuranceStats ins = response.getHealthInsuranceStats();
        assertThat(ins.getDeclaredCount()).isEqualTo(6L);
        assertThat(ins.getUndeclaredCount()).isEqualTo(2L);
        assertThat(ins.getActiveCount()).isEqualTo(2L);
        assertThat(ins.getExpiringSoonCount()).isEqualTo(2L);
        assertThat(ins.getExpiredCount()).isEqualTo(2L);
        assertThat(ins.getByFaculty()).extracting(FacultyInsuranceSummary::getFacultyId)
                .containsExactly(1, 2, 3, 0);
        assertThat(ins.getByFaculty().get(0).getTotalStudents()).isEqualTo(4L);
        assertThat(ins.getByFaculty().get(0).getDeclaredCount()).isEqualTo(3L);
        assertThat(ins.getByFaculty().get(0).getExpiredCount()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Lọc theo Khoa cụ thể và xử lý an toàn trường hợp chưa có dữ liệu (không chia cho 0)")
    void getDashboardReport_ScopedFaculty_And_EmptyData_SafeDivision() {
        when(facultyRepository.findById(1)).thenReturn(Optional.of(itFaculty));
        when(studentRepository.countStudentsGroupedByFaculty(1)).thenReturn(List.of());
        when(dass21ResultRepository.findForDashboardReport(any(), any(), eq(1))).thenReturn(List.of());
        when(transferRecordRepository.findForDashboardReport(any(), any(), eq(1))).thenReturn(List.of());
        when(appointmentRepository.countStatusForDashboardReport(any(), any(), eq(1))).thenReturn(List.of());
        when(healthInsuranceRepository.findForDashboardReport(1)).thenReturn(List.of());

        DashboardReportResponse response = service.getDashboardReport("MONTH", 2026, 12, null, 1);

        assertThat(response.getFilter().getFacultyId()).isEqualTo(1);
        assertThat(response.getSummaryKpis().getTotalStudents()).isZero();
        assertThat(response.getSummaryKpis().getNoShowRate()).isZero();
        assertThat(response.getSummaryKpis().getInsuranceCoverageRate()).isZero();
        assertThat(response.getDass21Distribution().getDepression()).hasSize(5);
        assertThat(response.getDass21Distribution().getDepression())
                .allSatisfy(bucket -> {
                    assertThat(bucket.getCount()).isZero();
                    assertThat(bucket.getPercent()).isZero();
                });
        assertThat(response.getDass21Distribution().getByFaculty()).isEmpty();
        assertThat(response.getSpecialistReferrals().getTotalCount()).isZero();
        assertThat(response.getSpecialistReferrals().getByFaculty()).isEmpty();
        assertThat(response.getSpecialistReferrals().getByMonth()).isEmpty();
        assertThat(response.getAppointmentPerformance().getTotal()).isZero();
        assertThat(response.getAppointmentPerformance().getCompletedRate()).isZero();
        assertThat(response.getHealthInsuranceStats().getDeclaredCount()).isZero();
        assertThat(response.getHealthInsuranceStats().getUndeclaredCount()).isZero();
        assertThat(response.getHealthInsuranceStats().getByFaculty()).hasSize(1);
        assertThat(response.getHealthInsuranceStats().getByFaculty().get(0).getFacultyName())
                .isEqualTo("Khoa Công nghệ Thông tin");
    }

    @Test
    @DisplayName("Báo lỗi 404 khi facultyId không tồn tại và kiểm tra constructor mặc định + edge case null")
    void getDashboardReport_NotFoundFaculty_And_DefaultConstructor() {
        when(facultyRepository.findById(999)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getDashboardReport("MONTH", 2026, 12, null, 999))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");

        // Kiểm tra 6-arg constructor và 7-arg constructor với clock = null + transferRecord thiếu checkup/transferredAt
        DashboardReportServiceImpl defaultClockSvc = new DashboardReportServiceImpl(
                facultyRepository,
                studentRepository,
                dass21ResultRepository,
                transferRecordRepository,
                appointmentRepository,
                healthInsuranceRepository
        );
        DashboardReportServiceImpl nullClockSvc = new DashboardReportServiceImpl(
                facultyRepository,
                studentRepository,
                dass21ResultRepository,
                transferRecordRepository,
                appointmentRepository,
                healthInsuranceRepository,
                null
        );

        Faculty noNameFaculty = Faculty.builder().id(5).facultyName(null).build();
        Student studentUnnamedFac = Student.builder()
                .id(501L)
                .academicClass(AcademicClass.builder().id(50).faculty(noNameFaculty).build())
                .build();

        when(facultyRepository.findAll()).thenReturn(List.of(Faculty.builder().id(null).build(), noNameFaculty));
        when(studentRepository.countStudentsGroupedByFaculty(null)).thenReturn(List.of());
        when(dass21ResultRepository.findForDashboardReport(any(), any(), eq(null)))
                .thenReturn(List.of(Dass21Result.builder().id(9L).student(null)
                        .depressionLevel("Nặng").anxietyLevel("Bình thường").stressLevel("Bình thường").build()));
        when(transferRecordRepository.findForDashboardReport(any(), any(), eq(null)))
                .thenReturn(List.of(
                        TransferRecord.builder().id(10L).medicalCheckup(null).transferredAt(null).build(),
                        TransferRecord.builder().id(11L)
                                .medicalCheckup(MedicalCheckup.builder().student(studentUnnamedFac).build())
                                .transferredAt(OffsetDateTime.of(2026, 12, 5, 8, 0, 0, 0, ZoneOffset.ofHours(7)))
                                .build()
                ));
        when(appointmentRepository.countStatusForDashboardReport(any(), any(), eq(null))).thenReturn(List.of());
        when(healthInsuranceRepository.findForDashboardReport(null)).thenReturn(List.of());

        DashboardReportResponse res1 = defaultClockSvc.getDashboardReport("MONTH", 2026, 12, null, null);
        DashboardReportResponse res2 = nullClockSvc.getDashboardReport("MONTH", 2026, 12, null, null);

        assertThat(res1.getSummaryKpis().getHighRiskStudentCount()).isZero();
        assertThat(res1.getSpecialistReferrals().getTotalCount()).isEqualTo(2L);
        assertThat(res2.getFilter().getYear()).isEqualTo(2026);
    }
}
