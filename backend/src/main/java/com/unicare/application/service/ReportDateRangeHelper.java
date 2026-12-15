package com.unicare.application.service;

import com.unicare.common.exception.BadRequestException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Helper dùng chung (BE1, BE2, BE3) quy đổi bộ lọc thời gian báo cáo (Tháng / Học kỳ)
 * sang khoảng [startDateTime, endDateTime) và [startDate, endDate) theo múi giờ Việt Nam (Asia/Ho_Chi_Minh).
 *
 * Quy tắc Học kỳ (SEMESTER):
 * - HK1 (1): Tháng 9 → 12 năm {@code year} và Tháng 1 năm {@code year + 1}
 * - HK2 (2): Tháng 2 → 6 năm {@code year}
 * - HK Hè (3): Tháng 7 → 8 năm {@code year}
 */
public final class ReportDateRangeHelper {

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final String PERIOD_MONTH = "MONTH";
    public static final String PERIOD_SEMESTER = "SEMESTER";

    private static final int MIN_YEAR = 2000;
    private static final int MAX_YEAR = 2100;

    private ReportDateRangeHelper() {
    }

    /**
     * Quy đổi tham số bộ lọc thời gian theo đồng hồ hệ thống (Asia/Ho_Chi_Minh).
     */
    public static DateRange resolve(String periodType, Integer year, Integer month, String semester) {
        return resolve(periodType, year, month, semester, Clock.system(VIETNAM_ZONE));
    }

    /**
     * Quy đổi tham số bộ lọc thời gian sử dụng {@link Clock} tùy chỉnh (phục vụ kiểm thử đơn vị).
     */
    public static DateRange resolve(String periodType, Integer year, Integer month, String semester, Clock clock) {
        Clock effectiveClock = clock != null ? clock : Clock.system(VIETNAM_ZONE);
        LocalDate today = LocalDate.now(effectiveClock);

        String normalizedPeriod = normalizePeriodType(periodType);
        int effectiveYear = year != null ? year : today.getYear();
        validateYear(effectiveYear);

        if (PERIOD_MONTH.equals(normalizedPeriod)) {
            int effectiveMonth = month != null ? month : today.getMonthValue();
            if (effectiveMonth < 1 || effectiveMonth > 12) {
                throw new BadRequestException("Tháng báo cáo phải nằm trong khoảng từ 1 đến 12.");
            }
            LocalDate startDate = LocalDate.of(effectiveYear, effectiveMonth, 1);
            LocalDate endDateExclusive = startDate.plusMonths(1);
            return buildDateRange(
                    PERIOD_MONTH,
                    effectiveYear,
                    effectiveMonth,
                    null,
                    startDate,
                    endDateExclusive
            );
        }

        int effectiveSemester = resolveSemesterCode(semester, today.getMonthValue());
        LocalDate startDate;
        LocalDate endDateExclusive;
        if (effectiveSemester == 1) {
            startDate = LocalDate.of(effectiveYear, 9, 1);
            endDateExclusive = LocalDate.of(effectiveYear + 1, 2, 1);
        } else if (effectiveSemester == 2) {
            startDate = LocalDate.of(effectiveYear, 2, 1);
            endDateExclusive = LocalDate.of(effectiveYear, 7, 1);
        } else {
            startDate = LocalDate.of(effectiveYear, 7, 1);
            endDateExclusive = LocalDate.of(effectiveYear, 9, 1);
        }

        return buildDateRange(
                PERIOD_SEMESTER,
                effectiveYear,
                null,
                effectiveSemester,
                startDate,
                endDateExclusive
        );
    }

    private static DateRange buildDateRange(
            String periodType,
            int year,
            Integer month,
            Integer semester,
            LocalDate startDate,
            LocalDate endDateExclusive
    ) {
        OffsetDateTime startDateTime = startDate.atStartOfDay(VIETNAM_ZONE).toOffsetDateTime();
        OffsetDateTime endDateTimeExclusive = endDateExclusive.atStartOfDay(VIETNAM_ZONE).toOffsetDateTime();

        List<YearMonth> months = new ArrayList<>();
        YearMonth cursor = YearMonth.from(startDate);
        YearMonth endMonth = YearMonth.from(endDateExclusive);
        while (cursor.isBefore(endMonth)) {
            months.add(cursor);
            cursor = cursor.plusMonths(1);
        }

        return new DateRange(
                periodType,
                year,
                month,
                semester,
                startDate,
                endDateExclusive,
                startDateTime,
                endDateTimeExclusive,
                List.copyOf(months)
        );
    }

    private static String normalizePeriodType(String raw) {
        if (raw == null || raw.isBlank()) {
            return PERIOD_MONTH;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (PERIOD_MONTH.equals(normalized) || PERIOD_SEMESTER.equals(normalized)) {
            return normalized;
        }
        throw new BadRequestException("Loại kỳ báo cáo không hợp lệ (chỉ chấp nhận MONTH hoặc SEMESTER).");
    }

    private static void validateYear(int year) {
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw new BadRequestException("Năm báo cáo phải nằm trong khoảng từ " + MIN_YEAR + " đến " + MAX_YEAR + ".");
        }
    }

    private static int resolveSemesterCode(String rawSemester, int currentMonth) {
        if (rawSemester == null || rawSemester.isBlank()) {
            return inferSemesterFromMonth(currentMonth);
        }
        String normalized = rawSemester.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "1", "HK1" -> 1;
            case "2", "HK2" -> 2;
            case "3", "HK3", "SUMMER", "HE", "HÈ", "HK_HE", "HKHE" -> 3;
            default -> throw new BadRequestException(
                    "Học kỳ không hợp lệ (chỉ chấp nhận 1/HK1, 2/HK2 hoặc 3/HK3/SUMMER)."
            );
        };
    }

    private static int inferSemesterFromMonth(int month) {
        if (month >= 9 || month == 1) {
            return 1;
        }
        if (month >= 7) {
            return 3;
        }
        return 2;
    }

    /**
     * Kết quả quy đổi khoảng thời gian chuẩn hóa cho các truy vấn báo cáo.
     */
    public record DateRange(
            String periodType,
            int year,
            Integer month,
            Integer semester,
            LocalDate startDate,
            LocalDate endDateExclusive,
            OffsetDateTime startDateTime,
            OffsetDateTime endDateTimeExclusive,
            List<YearMonth> monthsInRange
    ) {
    }
}
