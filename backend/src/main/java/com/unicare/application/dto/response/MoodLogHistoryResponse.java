package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * DTO trả về lịch sử nhật ký tâm trạng theo tuần, tháng hoặc khoảng ngày tùy chọn
 * kèm điểm trung bình tâm trạng và điểm trung bình 6 chỉ số áp lực (1–5) phục vụ biểu đồ xu hướng.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MoodLogHistoryResponse {

    private String period;
    private LocalDate fromDate;
    private LocalDate toDate;
    private int totalLogs;
    private Double averageMoodLevel;
    private Double averageStudyPressure;
    private Double averageFinancialPressure;
    private Double averageFamilyPressure;
    private Double averageSocialPressure;
    private Double averageHealthSleepPressure;
    private Double averageFuturePressure;
    private PressureAverages averagePressures;

    @Builder.Default
    private List<MoodLogResponse> logs = Collections.emptyList();

    /**
     * Tổng hợp điểm trung bình 6 chỉ số áp lực trong kỳ (bỏ qua giá trị null của bản ghi cũ).
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PressureAverages {
        private Double studyPressure;
        private Double financialPressure;
        private Double familyPressure;
        private Double socialPressure;
        private Double healthSleepPressure;
        private Double futurePressure;
    }

    public static PressureAverages computePressureAverages(List<MoodLogResponse> logs) {
        return PressureAverages.builder()
                .studyPressure(averageOf(logs, MoodLogResponse::getStudyPressure))
                .financialPressure(averageOf(logs, MoodLogResponse::getFinancialPressure))
                .familyPressure(averageOf(logs, MoodLogResponse::getFamilyPressure))
                .socialPressure(averageOf(logs, MoodLogResponse::getSocialPressure))
                .healthSleepPressure(averageOf(logs, MoodLogResponse::getHealthSleepPressure))
                .futurePressure(averageOf(logs, MoodLogResponse::getFuturePressure))
                .build();
    }

    public static Double averageOf(List<MoodLogResponse> logs, Function<MoodLogResponse, Integer> extractor) {
        if (logs == null || logs.isEmpty()) {
            return null;
        }
        long sum = 0L;
        int count = 0;
        for (MoodLogResponse log : logs) {
            Integer val = log != null ? extractor.apply(log) : null;
            if (val != null) {
                sum += val;
                count++;
            }
        }
        if (count == 0) {
            return null;
        }
        return BigDecimal.valueOf(sum)
                .divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
