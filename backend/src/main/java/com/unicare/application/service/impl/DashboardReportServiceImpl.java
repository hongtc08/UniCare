package com.unicare.application.service.impl;

import com.unicare.application.dto.response.DashboardReportResponse;
import com.unicare.application.dto.response.DashboardReportResponse.AppointmentPerformance;
import com.unicare.application.dto.response.DashboardReportResponse.Dass21Distribution;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyCountItem;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyDass21Summary;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyInsuranceSummary;
import com.unicare.application.dto.response.DashboardReportResponse.FilterInfo;
import com.unicare.application.dto.response.DashboardReportResponse.HealthInsuranceStats;
import com.unicare.application.dto.response.DashboardReportResponse.LevelBucket;
import com.unicare.application.dto.response.DashboardReportResponse.MonthCountItem;
import com.unicare.application.dto.response.DashboardReportResponse.SpecialistReferrals;
import com.unicare.application.dto.response.DashboardReportResponse.SummaryKpis;
import com.unicare.application.dto.response.Dass21HighRiskStudentResponse;
import com.unicare.application.service.DashboardReportService;
import com.unicare.application.service.ReportDateRangeHelper;
import com.unicare.application.service.ReportDateRangeHelper.DateRange;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.AcademicClass;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.Dass21AiAnalysis;
import com.unicare.domain.entity.Dass21Result;
import com.unicare.domain.entity.Faculty;
import com.unicare.domain.entity.HealthInsurance;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.TransferRecord;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Dass21Severity;
import com.unicare.domain.repository.AppointmentRepository;
import com.unicare.domain.repository.Dass21ResultRepository;
import com.unicare.domain.repository.FacultyRepository;
import com.unicare.domain.repository.HealthInsuranceRepository;
import com.unicare.domain.repository.StudentRepository;
import com.unicare.domain.repository.TransferRecordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Triển khai tổng hợp Dashboard 4 nhóm Báo cáo Không Ẩn danh theo Tháng/Học kỳ và Khoa (UC-14):
 * 1) Phân bố 5 mức DASS-21 (3 thang đo & theo Khoa)
 * 2) Thống kê Phiếu đề xuất khám chuyên sâu (theo Khoa & Tháng)
 * 3) Hiệu suất lịch hẹn & tỷ lệ vắng mặt (NO_SHOW)
 * 4) Tình trạng khai báo & hạn thẻ BHYT theo Khoa
 */
@Service
public class DashboardReportServiceImpl implements DashboardReportService {

    private static final int UNASSIGNED_FACULTY_ID = 0;
    private static final String UNASSIGNED_FACULTY_NAME = "Chưa phân khoa";
    private static final long EXPIRING_SOON_DAYS = 30L;
    private static final DateTimeFormatter MONTH_LABEL_FORMATTER = DateTimeFormatter.ofPattern("MM/yyyy");

    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;
    private final Dass21ResultRepository dass21ResultRepository;
    private final TransferRecordRepository transferRecordRepository;
    private final AppointmentRepository appointmentRepository;
    private final HealthInsuranceRepository healthInsuranceRepository;
    private final Clock clock;

    @Autowired
    public DashboardReportServiceImpl(
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            Dass21ResultRepository dass21ResultRepository,
            TransferRecordRepository transferRecordRepository,
            AppointmentRepository appointmentRepository,
            HealthInsuranceRepository healthInsuranceRepository
    ) {
        this(
                facultyRepository,
                studentRepository,
                dass21ResultRepository,
                transferRecordRepository,
                appointmentRepository,
                healthInsuranceRepository,
                Clock.system(ReportDateRangeHelper.VIETNAM_ZONE)
        );
    }

    public DashboardReportServiceImpl(
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            Dass21ResultRepository dass21ResultRepository,
            TransferRecordRepository transferRecordRepository,
            AppointmentRepository appointmentRepository,
            HealthInsuranceRepository healthInsuranceRepository,
            Clock clock
    ) {
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.dass21ResultRepository = dass21ResultRepository;
        this.transferRecordRepository = transferRecordRepository;
        this.appointmentRepository = appointmentRepository;
        this.healthInsuranceRepository = healthInsuranceRepository;
        this.clock = clock != null ? clock : Clock.system(ReportDateRangeHelper.VIETNAM_ZONE);
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardReportResponse getDashboardReport(
            String periodType,
            Integer year,
            Integer month,
            String semester,
            Integer facultyId
    ) {
        DateRange range = ReportDateRangeHelper.resolve(periodType, year, month, semester, clock);
        List<Faculty> scopedFaculties = resolveScopedFaculties(facultyId);

        List<Object[]> studentGroupRows = studentRepository.countStudentsGroupedByFaculty(facultyId);
        List<Dass21Result> dass21Results = dass21ResultRepository.findForDashboardReport(
                range.startDateTime(), range.endDateTimeExclusive(), facultyId
        );
        List<TransferRecord> transferRecords = transferRecordRepository.findForDashboardReport(
                range.startDateTime(), range.endDateTimeExclusive(), facultyId
        );
        List<Object[]> appointmentStatusRows = appointmentRepository.countStatusForDashboardReport(
                range.startDate(), range.endDateExclusive(), facultyId
        );
        List<HealthInsurance> healthInsurances = healthInsuranceRepository.findForDashboardReport(facultyId);

        Dass21Aggregation dass21Agg = aggregateDass21(dass21Results);
        SpecialistReferrals referrals = aggregateReferrals(transferRecords, range.monthsInRange());
        AppointmentPerformance appointmentPerf = aggregateAppointments(appointmentStatusRows);
        InsuranceAggregation insuranceAgg = aggregateHealthInsurance(
                scopedFaculties, studentGroupRows, healthInsurances
        );

        double insuranceCoverageRate = calculatePercent(
                Math.min(insuranceAgg.stats().getDeclaredCount(), insuranceAgg.totalStudents()),
                insuranceAgg.totalStudents()
        );
        long expiringOrExpired = insuranceAgg.stats().getExpiringSoonCount()
                + insuranceAgg.stats().getExpiredCount();

        SummaryKpis summaryKpis = SummaryKpis.builder()
                .totalStudents(insuranceAgg.totalStudents())
                .totalDass21Tests(dass21Results.size())
                .highRiskStudentCount(dass21Agg.highRiskStudentCount())
                .totalAppointments(appointmentPerf.getTotal())
                .completedAppointments(appointmentPerf.getCompleted())
                .noShowRate(appointmentPerf.getNoShowRate())
                .totalSpecialistReferrals(referrals.getTotalCount())
                .insuranceCoverageRate(insuranceCoverageRate)
                .expiringOrExpiredInsuranceCount(expiringOrExpired)
                .build();

        FilterInfo filterInfo = FilterInfo.builder()
                .periodType(range.periodType())
                .year(range.year())
                .month(range.month())
                .semester(range.semester())
                .facultyId(facultyId)
                .build();

        return DashboardReportResponse.builder()
                .filter(filterInfo)
                .summaryKpis(summaryKpis)
                .dass21Distribution(dass21Agg.distribution())
                .specialistReferrals(referrals)
                .appointmentPerformance(appointmentPerf)
                .healthInsuranceStats(insuranceAgg.stats())
                .highRiskStudents(buildHighRiskStudents(dass21Results))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Dass21HighRiskStudentResponse> getHighRiskDass21Students(
            String periodType,
            Integer year,
            Integer month,
            String semester,
            Integer facultyId
    ) {
        DateRange range = ReportDateRangeHelper.resolve(periodType, year, month, semester, clock);
        if (facultyId != null) {
            resolveScopedFaculties(facultyId);
        }
        List<Dass21Result> dass21Results = dass21ResultRepository.findForDashboardReport(
                range.startDateTime(), range.endDateTimeExclusive(), facultyId
        );
        return buildHighRiskStudents(dass21Results);
    }

    private List<Dass21HighRiskStudentResponse> buildHighRiskStudents(List<Dass21Result> dass21Results) {
        if (dass21Results == null || dass21Results.isEmpty()) {
            return List.of();
        }

        Map<Long, HighRiskEntry> latestByStudent = new LinkedHashMap<>();
        for (Dass21Result result : dass21Results) {
            if (result == null || result.getStudent() == null || result.getStudent().getId() == null) {
                continue;
            }
            Dass21Severity dep = parseSeverity(result.getDepressionLevel());
            Dass21Severity anx = parseSeverity(result.getAnxietyLevel());
            Dass21Severity str = parseSeverity(result.getStressLevel());
            Dass21Severity overall = Dass21Severity.maxOf(dep, anx, str);
            if (!overall.isCounselingUrgent()) {
                continue;
            }

            Long studentId = result.getStudent().getId();
            HighRiskEntry existing = latestByStudent.get(studentId);
            if (existing == null || isNewerResult(result, existing.result())) {
                latestByStudent.put(studentId, new HighRiskEntry(result, overall));
            }
        }

        if (latestByStudent.isEmpty()) {
            return List.of();
        }

        Map<Long, Appointment> preferredAppointments = resolvePreferredAppointments(
                new ArrayList<>(latestByStudent.keySet())
        );

        return latestByStudent.values().stream()
                .sorted(Comparator
                        .comparingInt((HighRiskEntry e) -> e.severity().getRank()).reversed()
                        .thenComparing(e -> e.result().getTestDate(), Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(e -> e.result().getStudent().getId()))
                .map(entry -> toHighRiskStudentResponse(
                        entry.result(),
                        entry.severity(),
                        preferredAppointments.get(entry.result().getStudent().getId())
                ))
                .toList();
    }

    private Map<Long, Appointment> resolvePreferredAppointments(List<Long> studentIds) {
        List<Appointment> appointments = appointmentRepository.findLatestByStudentIdsForReport(studentIds);
        Map<Long, Appointment> preferred = new LinkedHashMap<>();
        if (appointments == null || appointments.isEmpty()) {
            return preferred;
        }
        for (Appointment appointment : appointments) {
            if (appointment == null || appointment.getStudent() == null || appointment.getStudent().getId() == null) {
                continue;
            }
            Long studentId = appointment.getStudent().getId();
            Appointment existing = preferred.get(studentId);
            if (existing == null || (!isConfirmed(existing) && isConfirmed(appointment))) {
                preferred.put(studentId, appointment);
            }
        }
        return preferred;
    }

    private static boolean isConfirmed(Appointment appointment) {
        return appointment.getStatus() != null
                && "CONFIRMED".equalsIgnoreCase(appointment.getStatus().trim());
    }

    private static boolean isNewerResult(Dass21Result candidate, Dass21Result existing) {
        if (candidate.getTestDate() != null && existing.getTestDate() != null) {
            int dateCmp = candidate.getTestDate().compareTo(existing.getTestDate());
            if (dateCmp != 0) {
                return dateCmp > 0;
            }
        } else if (candidate.getTestDate() != null) {
            return true;
        } else if (existing.getTestDate() != null) {
            return false;
        }
        long candidateId = candidate.getId() != null ? candidate.getId() : 0L;
        long existingId = existing.getId() != null ? existing.getId() : 0L;
        return candidateId > existingId;
    }

    private static Dass21HighRiskStudentResponse toHighRiskStudentResponse(
            Dass21Result result,
            Dass21Severity highestSeverity,
            Appointment appointment
    ) {
        Student student = result.getStudent();
        User studentUser = student.getUser();
        AcademicClass academicClass = student.getAcademicClass();
        Faculty faculty = academicClass != null ? academicClass.getFaculty() : null;
        Dass21AiAnalysis ai = result.getAiAnalysis();
        Shift shift = appointment != null ? appointment.getShift() : null;

        return Dass21HighRiskStudentResponse.builder()
                .studentId(student.getId())
                .studentCode(student.getStudentCode())
                .studentName(studentUser != null ? studentUser.getFullName() : null)
                .className(academicClass != null ? academicClass.getClassName() : null)
                .facultyName(faculty != null ? faculty.getFacultyName() : null)
                .latestResultId(result.getId())
                .testDate(result.getTestDate())
                .depressionScore(result.getDepressionScore())
                .depressionLevel(result.getDepressionLevel())
                .anxietyScore(result.getAnxietyScore())
                .anxietyLevel(result.getAnxietyLevel())
                .stressScore(result.getStressScore())
                .stressLevel(result.getStressLevel())
                .highestSeverity(highestSeverity.getLabel())
                .highestSeverityCode(highestSeverity.name())
                .aiAnalyzed(ai != null)
                .aiRecommendationLevel(ai != null ? ai.getRecommendationLevel() : null)
                .aiFallback(ai != null ? ai.getIsFallback() : null)
                .aiAnalyzedAt(ai != null ? ai.getAnalyzedAt() : null)
                .hasAppointment(appointment != null)
                .latestAppointmentStatus(appointment != null ? appointment.getStatus() : "NONE")
                .latestAppointmentCode(appointment != null ? appointment.getAppointmentCode() : null)
                .latestAppointmentDate(shift != null ? shift.getShiftDate() : null)
                .build();
    }

    private record HighRiskEntry(Dass21Result result, Dass21Severity severity) {
    }

    private List<Faculty> resolveScopedFaculties(Integer facultyId) {
        if (facultyId != null) {
            Faculty faculty = facultyRepository.findById(facultyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Khoa với mã ID: " + facultyId));
            return List.of(faculty);
        }
        return facultyRepository.findAll().stream()
                .sorted(Comparator.comparing(Faculty::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private Dass21Aggregation aggregateDass21(List<Dass21Result> results) {
        EnumMap<Dass21Severity, Long> depCounts = initSeverityCounter();
        EnumMap<Dass21Severity, Long> anxCounts = initSeverityCounter();
        EnumMap<Dass21Severity, Long> strCounts = initSeverityCounter();
        Set<Long> highRiskStudentIds = new HashSet<>();
        Map<Integer, FacultyDass21Accumulator> facultyMap = new LinkedHashMap<>();

        for (Dass21Result result : results) {
            Dass21Severity dep = parseSeverity(result.getDepressionLevel());
            Dass21Severity anx = parseSeverity(result.getAnxietyLevel());
            Dass21Severity str = parseSeverity(result.getStressLevel());

            depCounts.merge(dep, 1L, Long::sum);
            anxCounts.merge(anx, 1L, Long::sum);
            strCounts.merge(str, 1L, Long::sum);

            Dass21Severity overall = Dass21Severity.maxOf(dep, anx, str);
            if (overall.isCounselingUrgent() && result.getStudent() != null && result.getStudent().getId() != null) {
                highRiskStudentIds.add(result.getStudent().getId());
            }

            FacultyKey facultyKey = extractFacultyKey(result.getStudent());
            FacultyDass21Accumulator acc = facultyMap.computeIfAbsent(
                    facultyKey.id(),
                    id -> new FacultyDass21Accumulator(facultyKey.id(), facultyKey.name())
            );
            acc.increment(overall);
        }

        long totalTests = results.size();
        List<FacultyDass21Summary> byFaculty = facultyMap.values().stream()
                .sorted(Comparator.comparingLong(FacultyDass21Accumulator::total).reversed()
                        .thenComparing(FacultyDass21Accumulator::facultyId))
                .map(FacultyDass21Accumulator::toDto)
                .toList();

        Dass21Distribution distribution = Dass21Distribution.builder()
                .depression(toLevelBuckets(depCounts, totalTests))
                .anxiety(toLevelBuckets(anxCounts, totalTests))
                .stress(toLevelBuckets(strCounts, totalTests))
                .byFaculty(byFaculty)
                .build();

        return new Dass21Aggregation(distribution, highRiskStudentIds.size());
    }

    private SpecialistReferrals aggregateReferrals(List<TransferRecord> records, List<YearMonth> monthsInRange) {
        if (records.isEmpty()) {
            return SpecialistReferrals.builder()
                    .totalCount(0L)
                    .byFaculty(List.of())
                    .byMonth(List.of())
                    .build();
        }

        Map<Integer, FacultyCountAccumulator> facultyMap = new LinkedHashMap<>();
        Map<YearMonth, Long> monthMap = new LinkedHashMap<>();
        for (YearMonth ym : monthsInRange) {
            monthMap.put(ym, 0L);
        }

        for (TransferRecord record : records) {
            MedicalCheckup checkup = record.getMedicalCheckup();
            Student student = checkup != null ? checkup.getStudent() : null;
            FacultyKey facultyKey = extractFacultyKey(student);
            facultyMap.computeIfAbsent(
                    facultyKey.id(),
                    id -> new FacultyCountAccumulator(facultyKey.id(), facultyKey.name())
            ).increment();

            if (record.getTransferredAt() != null) {
                YearMonth ym = YearMonth.from(
                        record.getTransferredAt().atZoneSameInstant(ReportDateRangeHelper.VIETNAM_ZONE)
                );
                monthMap.merge(ym, 1L, Long::sum);
            }
        }

        List<FacultyCountItem> byFaculty = facultyMap.values().stream()
                .sorted(Comparator.comparingLong(FacultyCountAccumulator::count).reversed()
                        .thenComparing(FacultyCountAccumulator::facultyName))
                .map(acc -> FacultyCountItem.builder()
                        .facultyId(acc.facultyId())
                        .facultyName(acc.facultyName())
                        .count(acc.count())
                        .build())
                .toList();

        List<MonthCountItem> byMonth = monthMap.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> MonthCountItem.builder()
                        .label(entry.getKey().format(MONTH_LABEL_FORMATTER))
                        .count(entry.getValue())
                        .build())
                .toList();

        return SpecialistReferrals.builder()
                .totalCount(records.size())
                .byFaculty(byFaculty)
                .byMonth(byMonth)
                .build();
    }

    private AppointmentPerformance aggregateAppointments(List<Object[]> statusRows) {
        long confirmed = 0L;
        long completed = 0L;
        long canceled = 0L;
        long noShow = 0L;

        for (Object[] row : statusRows) {
            if (row == null || row.length < 2 || row[0] == null || row[1] == null) {
                continue;
            }
            String status = row[0].toString().trim().toUpperCase(Locale.ROOT);
            long count = ((Number) row[1]).longValue();
            switch (status) {
                case "CONFIRMED" -> confirmed += count;
                case "COMPLETED" -> completed += count;
                case "CANCELED", "CANCELLED" -> canceled += count;
                case "NO_SHOW" -> noShow += count;
                default -> {
                    // Bỏ qua các trạng thái không nằm trong 4 trạng thái chuẩn v2.2
                }
            }
        }

        long total = confirmed + completed + canceled + noShow;
        return AppointmentPerformance.builder()
                .total(total)
                .confirmed(confirmed)
                .completed(completed)
                .canceled(canceled)
                .noShow(noShow)
                .completedRate(calculatePercent(completed, total))
                .canceledRate(calculatePercent(canceled, total))
                .noShowRate(calculatePercent(noShow, total))
                .build();
    }

    private InsuranceAggregation aggregateHealthInsurance(
            List<Faculty> scopedFaculties,
            List<Object[]> studentGroupRows,
            List<HealthInsurance> insurances
    ) {
        Map<Integer, FacultyInsuranceAccumulator> facultyMap = initFacultyInsuranceMap(scopedFaculties);
        long totalStudents = accumulateStudentCountsByFaculty(studentGroupRows, facultyMap);
        InsuranceCounters counters = classifyHealthInsurances(insurances, facultyMap);

        long undeclaredCount = Math.max(0L, totalStudents - counters.declared());
        List<FacultyInsuranceSummary> byFaculty = facultyMap.values().stream()
                .sorted(Comparator.comparingInt(acc ->
                        acc.facultyId() == UNASSIGNED_FACULTY_ID ? Integer.MAX_VALUE : acc.facultyId()))
                .map(FacultyInsuranceAccumulator::toDto)
                .toList();

        HealthInsuranceStats stats = HealthInsuranceStats.builder()
                .declaredCount(counters.declared())
                .undeclaredCount(undeclaredCount)
                .activeCount(counters.active())
                .expiringSoonCount(counters.expiringSoon())
                .expiredCount(counters.expired())
                .byFaculty(byFaculty)
                .build();

        return new InsuranceAggregation(totalStudents, stats);
    }

    private Map<Integer, FacultyInsuranceAccumulator> initFacultyInsuranceMap(List<Faculty> scopedFaculties) {
        Map<Integer, FacultyInsuranceAccumulator> facultyMap = new LinkedHashMap<>();
        for (Faculty faculty : scopedFaculties) {
            if (faculty.getId() != null) {
                facultyMap.put(
                        faculty.getId(),
                        new FacultyInsuranceAccumulator(faculty.getId(), faculty.getFacultyName())
                );
            }
        }
        return facultyMap;
    }

    private long accumulateStudentCountsByFaculty(
            List<Object[]> studentGroupRows,
            Map<Integer, FacultyInsuranceAccumulator> facultyMap
    ) {
        long totalStudents = 0L;
        for (Object[] row : studentGroupRows) {
            if (row == null || row.length < 3 || row[2] == null) {
                continue;
            }
            long count = ((Number) row[2]).longValue();
            totalStudents += count;

            Integer fId = row[0] != null ? ((Number) row[0]).intValue() : UNASSIGNED_FACULTY_ID;
            String fName = row[1] != null ? row[1].toString() : UNASSIGNED_FACULTY_NAME;
            facultyMap.computeIfAbsent(fId, id -> new FacultyInsuranceAccumulator(fId, fName))
                    .addTotalStudents(count);
        }
        return totalStudents;
    }

    private InsuranceCounters classifyHealthInsurances(
            List<HealthInsurance> insurances,
            Map<Integer, FacultyInsuranceAccumulator> facultyMap
    ) {
        LocalDate today = LocalDate.now(clock);
        LocalDate soonThreshold = today.plusDays(EXPIRING_SOON_DAYS);

        long declaredCount = 0L;
        long activeCount = 0L;
        long expiringSoonCount = 0L;
        long expiredCount = 0L;

        for (HealthInsurance insurance : insurances) {
            declaredCount++;
            FacultyKey facultyKey = extractFacultyKey(insurance.getStudent());
            FacultyInsuranceAccumulator acc = facultyMap.computeIfAbsent(
                    facultyKey.id(),
                    id -> new FacultyInsuranceAccumulator(facultyKey.id(), facultyKey.name())
            );
            acc.incrementDeclared();

            LocalDate exp = insurance.getExpirationDate();
            if (exp == null || exp.isBefore(today)) {
                expiredCount++;
                acc.incrementExpired();
            } else if (exp.isBefore(soonThreshold)) {
                expiringSoonCount++;
                acc.incrementExpiringSoon();
            } else {
                activeCount++;
            }
        }
        return new InsuranceCounters(declaredCount, activeCount, expiringSoonCount, expiredCount);
    }

    private static EnumMap<Dass21Severity, Long> initSeverityCounter() {
        EnumMap<Dass21Severity, Long> map = new EnumMap<>(Dass21Severity.class);
        for (Dass21Severity severity : Dass21Severity.values()) {
            map.put(severity, 0L);
        }
        return map;
    }

    private static Dass21Severity parseSeverity(String rawLevel) {
        return Dass21Severity.fromLabelOrCode(rawLevel).orElse(Dass21Severity.NORMAL);
    }

    private static List<LevelBucket> toLevelBuckets(EnumMap<Dass21Severity, Long> counts, long total) {
        List<LevelBucket> buckets = new ArrayList<>(Dass21Severity.values().length);
        for (Dass21Severity severity : Dass21Severity.values()) {
            long count = counts.getOrDefault(severity, 0L);
            buckets.add(LevelBucket.builder()
                    .level(severity.getLabel())
                    .count(count)
                    .percent(calculatePercent(count, total))
                    .build());
        }
        return buckets;
    }

    private static FacultyKey extractFacultyKey(Student student) {
        if (student != null) {
            AcademicClass academicClass = student.getAcademicClass();
            if (academicClass != null && academicClass.getFaculty() != null
                    && academicClass.getFaculty().getId() != null) {
                Faculty faculty = academicClass.getFaculty();
                String name = faculty.getFacultyName() != null ? faculty.getFacultyName() : UNASSIGNED_FACULTY_NAME;
                return new FacultyKey(faculty.getId(), name);
            }
        }
        return new FacultyKey(UNASSIGNED_FACULTY_ID, UNASSIGNED_FACULTY_NAME);
    }

    private static double calculatePercent(long part, long total) {
        if (total <= 0L || part <= 0L) {
            return 0.0;
        }
        return Math.round((part * 1000.0) / total) / 10.0;
    }

    private record FacultyKey(int id, String name) {
    }

    private record Dass21Aggregation(Dass21Distribution distribution, long highRiskStudentCount) {
    }

    private record InsuranceAggregation(long totalStudents, HealthInsuranceStats stats) {
    }

    private record InsuranceCounters(long declared, long active, long expiringSoon, long expired) {
    }

    private static final class FacultyDass21Accumulator {
        private final int facultyId;
        private final String facultyName;
        private long normal;
        private long mild;
        private long moderate;
        private long severe;
        private long extremelySevere;

        private FacultyDass21Accumulator(int facultyId, String facultyName) {
            this.facultyId = facultyId;
            this.facultyName = facultyName;
        }

        private void increment(Dass21Severity severity) {
            switch (severity) {
                case NORMAL -> normal++;
                case MILD -> mild++;
                case MODERATE -> moderate++;
                case SEVERE -> severe++;
                case EXTREMELY_SEVERE -> extremelySevere++;
            }
        }

        private int facultyId() {
            return facultyId;
        }

        private long total() {
            return normal + mild + moderate + severe + extremelySevere;
        }

        private FacultyDass21Summary toDto() {
            return FacultyDass21Summary.builder()
                    .facultyId(facultyId)
                    .facultyName(facultyName)
                    .normal(normal)
                    .mild(mild)
                    .moderate(moderate)
                    .severe(severe)
                    .extremelySevere(extremelySevere)
                    .build();
        }
    }

    private static final class FacultyCountAccumulator {
        private final int facultyId;
        private final String facultyName;
        private long count;

        private FacultyCountAccumulator(int facultyId, String facultyName) {
            this.facultyId = facultyId;
            this.facultyName = facultyName;
        }

        private void increment() {
            count++;
        }

        private int facultyId() {
            return facultyId;
        }

        private String facultyName() {
            return facultyName;
        }

        private long count() {
            return count;
        }
    }

    private static final class FacultyInsuranceAccumulator {
        private final int facultyId;
        private final String facultyName;
        private long totalStudents;
        private long declaredCount;
        private long expiringSoonCount;
        private long expiredCount;

        private FacultyInsuranceAccumulator(int facultyId, String facultyName) {
            this.facultyId = facultyId;
            this.facultyName = facultyName;
        }

        private void addTotalStudents(long count) {
            totalStudents += count;
        }

        private void incrementDeclared() {
            declaredCount++;
        }

        private void incrementExpiringSoon() {
            expiringSoonCount++;
        }

        private void incrementExpired() {
            expiredCount++;
        }

        private int facultyId() {
            return facultyId;
        }

        private FacultyInsuranceSummary toDto() {
            return FacultyInsuranceSummary.builder()
                    .facultyId(facultyId)
                    .facultyName(facultyName)
                    .totalStudents(totalStudents)
                    .declaredCount(declaredCount)
                    .expiringSoonCount(expiringSoonCount)
                    .expiredCount(expiredCount)
                    .build();
        }
    }
}
