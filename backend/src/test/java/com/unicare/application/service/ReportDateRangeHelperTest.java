package com.unicare.application.service;

import com.unicare.application.service.ReportDateRangeHelper.DateRange;
import com.unicare.common.exception.BadRequestException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Unit Test: ReportDateRangeHelper (Quy đổi kỳ báo cáo Tháng / Học kỳ)")
class ReportDateRangeHelperTest {

    private static final Clock FIXED_DEC_2026 = Clock.fixed(
            Instant.parse("2026-12-14T10:00:00Z"),
            ReportDateRangeHelper.VIETNAM_ZONE
    );

    @Test
    @DisplayName("MONTH: Quy đổi đúng tháng trong năm, tháng 12 sang năm kế tiếp và giá trị mặc định")
    void resolveMonthRangesAndDefaults() {
        DateRange dec = ReportDateRangeHelper.resolve("month", 2026, 12, null, FIXED_DEC_2026);
        assertThat(dec.periodType()).isEqualTo("MONTH");
        assertThat(dec.year()).isEqualTo(2026);
        assertThat(dec.month()).isEqualTo(12);
        assertThat(dec.semester()).isNull();
        assertThat(dec.startDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(dec.endDateExclusive()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(dec.startDateTime()).isEqualTo(OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.ofHours(7)));
        assertThat(dec.endDateTimeExclusive()).isEqualTo(OffsetDateTime.of(2027, 1, 1, 0, 0, 0, 0, ZoneOffset.ofHours(7)));
        assertThat(dec.monthsInRange()).containsExactly(YearMonth.of(2026, 12));

        // Mặc định khi periodType/year/month đều null hoặc blank
        DateRange defaults = ReportDateRangeHelper.resolve("   ", null, null, null, FIXED_DEC_2026);
        assertThat(defaults.periodType()).isEqualTo("MONTH");
        assertThat(defaults.year()).isEqualTo(2026);
        assertThat(defaults.month()).isEqualTo(12);

        // Overload mặc định hệ thống & clock = null
        DateRange sys = ReportDateRangeHelper.resolve(null, 2026, 5, null);
        assertThat(sys.startDate()).isEqualTo(LocalDate.of(2026, 5, 1));
        assertThat(sys.endDateExclusive()).isEqualTo(LocalDate.of(2026, 6, 1));

        DateRange nullClock = ReportDateRangeHelper.resolve("MONTH", 2026, 2, null, null);
        assertThat(nullClock.startDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(nullClock.endDateExclusive()).isEqualTo(LocalDate.of(2026, 3, 1));
    }

    @Test
    @DisplayName("SEMESTER: Quy đổi chính xác HK1 (09→01 năm sau), HK2 (02→06), HK Hè (07→08) và tự suy luận khi trống")
    void resolveSemesterRangesAndAliases() {
        DateRange hk1 = ReportDateRangeHelper.resolve("SEMESTER", 2026, null, "1", FIXED_DEC_2026);
        assertThat(hk1.semester()).isEqualTo(1);
        assertThat(hk1.month()).isNull();
        assertThat(hk1.startDate()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(hk1.endDateExclusive()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(hk1.monthsInRange()).containsExactly(
                YearMonth.of(2026, 9),
                YearMonth.of(2026, 10),
                YearMonth.of(2026, 11),
                YearMonth.of(2026, 12),
                YearMonth.of(2027, 1)
        );

        assertThat(ReportDateRangeHelper.resolve("SEMESTER", 2026, null, "HK1", FIXED_DEC_2026).semester()).isEqualTo(1);

        DateRange hk2 = ReportDateRangeHelper.resolve("semester", 2026, 10, "HK2", FIXED_DEC_2026);
        assertThat(hk2.semester()).isEqualTo(2);
        assertThat(hk2.month()).isNull();
        assertThat(hk2.startDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(hk2.endDateExclusive()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(hk2.monthsInRange()).hasSize(5);

        DateRange summer = ReportDateRangeHelper.resolve("SEMESTER", 2026, null, "SUMMER", FIXED_DEC_2026);
        assertThat(summer.semester()).isEqualTo(3);
        assertThat(summer.startDate()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(summer.endDateExclusive()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(summer.monthsInRange()).isEqualTo(List.of(YearMonth.of(2026, 7), YearMonth.of(2026, 8)));

        for (String alias : List.of("3", "HK3", "HE", "Hè", "HK_HE", "HKHE")) {
            assertThat(ReportDateRangeHelper.resolve("SEMESTER", 2026, null, alias, FIXED_DEC_2026).semester())
                    .isEqualTo(3);
        }

        // Suy luận mặc định theo tháng hiện tại khi semester rỗng
        Clock janClock = Clock.fixed(Instant.parse("2026-01-10T03:00:00Z"), ReportDateRangeHelper.VIETNAM_ZONE);
        Clock aprClock = Clock.fixed(Instant.parse("2026-04-10T03:00:00Z"), ReportDateRangeHelper.VIETNAM_ZONE);
        Clock augClock = Clock.fixed(Instant.parse("2026-08-10T03:00:00Z"), ReportDateRangeHelper.VIETNAM_ZONE);

        assertThat(ReportDateRangeHelper.resolve("SEMESTER", 2026, null, null, FIXED_DEC_2026).semester()).isEqualTo(1);
        assertThat(ReportDateRangeHelper.resolve("SEMESTER", 2026, null, "  ", janClock).semester()).isEqualTo(1);
        assertThat(ReportDateRangeHelper.resolve("SEMESTER", 2026, null, null, aprClock).semester()).isEqualTo(2);
        assertThat(ReportDateRangeHelper.resolve("SEMESTER", 2026, null, null, augClock).semester()).isEqualTo(3);
    }

    @Test
    @DisplayName("Validation: Từ chối periodType, year, month, semester không hợp lệ bằng BadRequestException")
    void rejectInvalidInputs() {
        assertThatThrownBy(() -> ReportDateRangeHelper.resolve("YEARLY", 2026, 12, null, FIXED_DEC_2026))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ReportDateRangeHelper.resolve("MONTH", 1999, 12, null, FIXED_DEC_2026))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ReportDateRangeHelper.resolve("MONTH", 2101, 12, null, FIXED_DEC_2026))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ReportDateRangeHelper.resolve("MONTH", 2026, 0, null, FIXED_DEC_2026))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ReportDateRangeHelper.resolve("MONTH", 2026, 13, null, FIXED_DEC_2026))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ReportDateRangeHelper.resolve("SEMESTER", 2026, null, "HK4", FIXED_DEC_2026))
                .isInstanceOf(BadRequestException.class);
    }
}
