package com.unicare.application.dto.response;

import com.unicare.domain.entity.Dass21Result;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Dass21Severity;
import com.unicare.domain.enums.Dass21Subscale;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * DTO trả về chi tiết một lần làm bài đánh giá tâm lý DASS-21 của sinh viên
 * kèm phân loại 5 mức độ, nhận xét từng thang đo và gợi ý hành động.
 */
public class Dass21ResultResponse {

    private static final String DISCLAIMER_TEXT =
            "Kết quả đánh giá DASS-21 chỉ mang tính chất sàng lọc ban đầu, không thay thế cho chẩn đoán y khoa của bác sĩ hoặc chuyên gia tâm lý.";

    private Long id;
    private Long studentId;
    private String studentCode;
    private String studentName;
    private OffsetDateTime testDate;
    private List<Integer> answers = Collections.emptyList();
    private Integer depressionScore;
    private Integer anxietyScore;
    private Integer stressScore;
    private Integer totalScore;
    private String depressionLevel;
    private String anxietyLevel;
    private String stressLevel;
    private String depressionSeverityCode;
    private String anxietySeverityCode;
    private String stressSeverityCode;
    private String depressionAdvice;
    private String anxietyAdvice;
    private String stressAdvice;
    private String overallLevel;
    private String overallSeverityCode;
    private String alertColor;
    private boolean counselingRecommended;
    private String recommendation;
    private String recommendedActionLabel;
    private String recommendedActionPath;
    private String recommendedServiceType;
    private String disclaimer;
    private Dass21AiAnalysisResponse aiAnalysis;

    public Dass21ResultResponse() {
    }

    public static Dass21ResultResponse fromEntity(Dass21Result entity) {
        return fromEntity(entity, false);
    }

    public static Dass21ResultResponse fromEntity(Dass21Result entity, boolean includeExpertView) {
        if (entity == null) {
            return null;
        }
        Dass21ResultResponse response = new Dass21ResultResponse();
        response.setId(entity.getId());
        response.setTestDate(entity.getTestDate());
        response.setAnswers(entity.getAnswers() != null ? List.copyOf(entity.getAnswers()) : Collections.emptyList());
        response.setDepressionScore(entity.getDepressionScore());
        response.setAnxietyScore(entity.getAnxietyScore());
        response.setStressScore(entity.getStressScore());

        int dep = entity.getDepressionScore() != null ? entity.getDepressionScore() : 0;
        int anx = entity.getAnxietyScore() != null ? entity.getAnxietyScore() : 0;
        int str = entity.getStressScore() != null ? entity.getStressScore() : 0;
        response.setTotalScore(dep + anx + str);

        Dass21Severity depSeverity = resolveSeverity(entity.getDepressionLevel(), Dass21Subscale.DEPRESSION, dep);
        Dass21Severity anxSeverity = resolveSeverity(entity.getAnxietyLevel(), Dass21Subscale.ANXIETY, anx);
        Dass21Severity strSeverity = resolveSeverity(entity.getStressLevel(), Dass21Subscale.STRESS, str);

        response.setDepressionLevel(entity.getDepressionLevel() != null ? entity.getDepressionLevel() : depSeverity.getLabel());
        response.setAnxietyLevel(entity.getAnxietyLevel() != null ? entity.getAnxietyLevel() : anxSeverity.getLabel());
        response.setStressLevel(entity.getStressLevel() != null ? entity.getStressLevel() : strSeverity.getLabel());

        response.setDepressionSeverityCode(depSeverity.name());
        response.setAnxietySeverityCode(anxSeverity.name());
        response.setStressSeverityCode(strSeverity.name());
        response.setDepressionAdvice(Dass21Subscale.DEPRESSION.buildSubscaleAdvice(depSeverity));
        response.setAnxietyAdvice(Dass21Subscale.ANXIETY.buildSubscaleAdvice(anxSeverity));
        response.setStressAdvice(Dass21Subscale.STRESS.buildSubscaleAdvice(strSeverity));

        Dass21Severity overallSeverity = Dass21Severity.maxOf(depSeverity, anxSeverity, strSeverity);
        response.setOverallLevel(overallSeverity.getLabel());
        response.setOverallSeverityCode(overallSeverity.name());
        response.setAlertColor(overallSeverity.getAlertColor());
        response.setCounselingRecommended(overallSeverity.isCounselingUrgent());
        response.setRecommendation(buildOverallRecommendation(overallSeverity, depSeverity, anxSeverity, strSeverity));
        response.setRecommendedActionLabel(overallSeverity.getActionLabel());
        response.setRecommendedActionPath(overallSeverity.getActionPath());
        response.setRecommendedServiceType(overallSeverity.getRecommendedServiceType());
        response.setDisclaimer(DISCLAIMER_TEXT);
        response.setAiAnalysis(Dass21AiAnalysisResponse.fromEntity(entity.getAiAnalysis(), includeExpertView));

        Student student = entity.getStudent();
        if (student != null) {
            response.setStudentId(student.getId());
            User user = student.getUser();
            if (student.getStudentCode() != null && !student.getStudentCode().isBlank()) {
                response.setStudentCode(student.getStudentCode());
            } else if (user != null) {
                response.setStudentCode(user.getUsername());
            }
            if (user != null) {
                response.setStudentName(user.getFullName());
            }
        }

        return response;
    }

    private static Dass21Severity resolveSeverity(String rawLevel, Dass21Subscale subscale, int score) {
        return Dass21Severity.fromLabelOrCode(rawLevel)
                .orElseGet(() -> subscale.classify(Math.max(0, score)));
    }

    private static String buildOverallRecommendation(
            Dass21Severity overall,
            Dass21Severity dep,
            Dass21Severity anx,
            Dass21Severity str
    ) {
        String affectedScales = joinAffectedSubscales(overall, dep, anx, str);
        return switch (overall) {
            case EXTREMELY_SEVERE -> "Cảnh báo đỏ: Chỉ số " + affectedScales
                    + " đang ở mức Rất nặng. Bạn được khuyến nghị đặt lịch gặp Chuyên gia tâm lý của nhà trường ngay trong thời gian sớm nhất để được lắng nghe và hỗ trợ kịp thời.";
            case SEVERE -> "Cảnh báo cam: Chỉ số " + affectedScales
                    + " đang ở mức Nặng. Khuyến nghị bạn đặt lịch tư vấn tâm lý ngay để được chuyên gia đồng hành và hướng dẫn giải tỏa.";
            case MODERATE -> "Chỉ số " + affectedScales
                    + " đang ở mức Vừa. Bạn nên theo dõi sát tâm trạng hằng ngày, nghỉ ngơi hợp lý và cân nhắc đặt lịch tư vấn tâm lý nếu tình trạng kéo dài.";
            case MILD -> "Chỉ số " + affectedScales
                    + " đang ở mức Nhẹ. Bạn có thể tham khảo các bài tập hít thở, thư giãn và cân bằng cảm xúc trong mục Cẩm nang sức khỏe.";
            case NORMAL -> "Cả 3 chỉ số Trầm cảm, Lo âu và Căng thẳng của bạn đều ở mức Bình thường. Hãy tiếp tục duy trì chế độ học tập, nghỉ ngơi lành mạnh và ghi nhật ký tâm trạng hằng ngày.";
        };
    }

    private static String joinAffectedSubscales(
            Dass21Severity target,
            Dass21Severity dep,
            Dass21Severity anx,
            Dass21Severity str
    ) {
        List<String> names = new ArrayList<>();
        if (dep == target) {
            names.add(Dass21Subscale.DEPRESSION.getLabel());
        }
        if (anx == target) {
            names.add(Dass21Subscale.ANXIETY.getLabel());
        }
        if (str == target) {
            names.add(Dass21Subscale.STRESS.getLabel());
        }
        return String.join(", ", names);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public String getStudentCode() {
        return studentCode;
    }

    public void setStudentCode(String studentCode) {
        this.studentCode = studentCode;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public OffsetDateTime getTestDate() {
        return testDate;
    }

    public void setTestDate(OffsetDateTime testDate) {
        this.testDate = testDate;
    }

    public List<Integer> getAnswers() {
        return answers;
    }

    public void setAnswers(List<Integer> answers) {
        this.answers = answers != null ? answers : Collections.emptyList();
    }

    public Integer getDepressionScore() {
        return depressionScore;
    }

    public void setDepressionScore(Integer depressionScore) {
        this.depressionScore = depressionScore;
    }

    public Integer getAnxietyScore() {
        return anxietyScore;
    }

    public void setAnxietyScore(Integer anxietyScore) {
        this.anxietyScore = anxietyScore;
    }

    public Integer getStressScore() {
        return stressScore;
    }

    public void setStressScore(Integer stressScore) {
        this.stressScore = stressScore;
    }

    public Integer getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(Integer totalScore) {
        this.totalScore = totalScore;
    }

    public String getDepressionLevel() {
        return depressionLevel;
    }

    public void setDepressionLevel(String depressionLevel) {
        this.depressionLevel = depressionLevel;
    }

    public String getAnxietyLevel() {
        return anxietyLevel;
    }

    public void setAnxietyLevel(String anxietyLevel) {
        this.anxietyLevel = anxietyLevel;
    }

    public String getStressLevel() {
        return stressLevel;
    }

    public void setStressLevel(String stressLevel) {
        this.stressLevel = stressLevel;
    }

    public String getDepressionSeverityCode() {
        return depressionSeverityCode;
    }

    public void setDepressionSeverityCode(String depressionSeverityCode) {
        this.depressionSeverityCode = depressionSeverityCode;
    }

    public String getAnxietySeverityCode() {
        return anxietySeverityCode;
    }

    public void setAnxietySeverityCode(String anxietySeverityCode) {
        this.anxietySeverityCode = anxietySeverityCode;
    }

    public String getStressSeverityCode() {
        return stressSeverityCode;
    }

    public void setStressSeverityCode(String stressSeverityCode) {
        this.stressSeverityCode = stressSeverityCode;
    }

    public String getDepressionAdvice() {
        return depressionAdvice;
    }

    public void setDepressionAdvice(String depressionAdvice) {
        this.depressionAdvice = depressionAdvice;
    }

    public String getAnxietyAdvice() {
        return anxietyAdvice;
    }

    public void setAnxietyAdvice(String anxietyAdvice) {
        this.anxietyAdvice = anxietyAdvice;
    }

    public String getStressAdvice() {
        return stressAdvice;
    }

    public void setStressAdvice(String stressAdvice) {
        this.stressAdvice = stressAdvice;
    }

    public String getOverallLevel() {
        return overallLevel;
    }

    public void setOverallLevel(String overallLevel) {
        this.overallLevel = overallLevel;
    }

    public String getOverallSeverityCode() {
        return overallSeverityCode;
    }

    public void setOverallSeverityCode(String overallSeverityCode) {
        this.overallSeverityCode = overallSeverityCode;
    }

    public String getAlertColor() {
        return alertColor;
    }

    public void setAlertColor(String alertColor) {
        this.alertColor = alertColor;
    }

    public boolean isCounselingRecommended() {
        return counselingRecommended;
    }

    public void setCounselingRecommended(boolean counselingRecommended) {
        this.counselingRecommended = counselingRecommended;
    }

    public String getRecommendation() {
        return recommendation;
    }

    public void setRecommendation(String recommendation) {
        this.recommendation = recommendation;
    }

    public String getRecommendedActionLabel() {
        return recommendedActionLabel;
    }

    public void setRecommendedActionLabel(String recommendedActionLabel) {
        this.recommendedActionLabel = recommendedActionLabel;
    }

    public String getRecommendedActionPath() {
        return recommendedActionPath;
    }

    public void setRecommendedActionPath(String recommendedActionPath) {
        this.recommendedActionPath = recommendedActionPath;
    }

    public String getRecommendedServiceType() {
        return recommendedServiceType;
    }

    public void setRecommendedServiceType(String recommendedServiceType) {
        this.recommendedServiceType = recommendedServiceType;
    }

    public String getDisclaimer() {
        return disclaimer;
    }

    public void setDisclaimer(String disclaimer) {
        this.disclaimer = disclaimer;
    }

    public Dass21AiAnalysisResponse getAiAnalysis() {
        return aiAnalysis;
    }

    public void setAiAnalysis(Dass21AiAnalysisResponse aiAnalysis) {
        this.aiAnalysis = aiAnalysis;
    }
}
