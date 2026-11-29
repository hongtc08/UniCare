package com.unicare.domain.enums;

import java.util.List;

/**
 * Enum định nghĩa 3 thang đo thành phần của bài trắc nghiệm DASS-21
 * (Trầm cảm, Lo âu, Căng thẳng), ánh xạ 7 câu hỏi cho mỗi thang, hệ số nhân 2 và ngưỡng phân loại 5 mức độ.
 */
public enum Dass21Subscale {
    DEPRESSION("DEPRESSION", "Trầm cảm", List.of(3, 5, 10, 13, 16, 17, 21), 9, 13, 20, 27),
    ANXIETY("ANXIETY", "Lo âu", List.of(2, 4, 7, 9, 15, 19, 20), 7, 9, 14, 19),
    STRESS("STRESS", "Căng thẳng", List.of(1, 6, 8, 11, 12, 14, 18), 14, 18, 25, 33);

    public static final int TOTAL_QUESTIONS = 21;
    public static final int MIN_ANSWER_SCORE = 0;
    public static final int MAX_ANSWER_SCORE = 3;
    public static final int SCORE_MULTIPLIER = 2;

    private final String code;
    private final String label;
    private final List<Integer> questionNumbers;
    private final int normalMax;
    private final int mildMax;
    private final int moderateMax;
    private final int severeMax;

    Dass21Subscale(
            String code,
            String label,
            List<Integer> questionNumbers,
            int normalMax,
            int mildMax,
            int moderateMax,
            int severeMax
    ) {
        this.code = code;
        this.label = label;
        this.questionNumbers = questionNumbers;
        this.normalMax = normalMax;
        this.mildMax = mildMax;
        this.moderateMax = moderateMax;
        this.severeMax = severeMax;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public List<Integer> getQuestionNumbers() {
        return questionNumbers;
    }

    public int getNormalMax() {
        return normalMax;
    }

    public int getMildMax() {
        return mildMax;
    }

    public int getModerateMax() {
        return moderateMax;
    }

    public int getSevereMax() {
        return severeMax;
    }

    public int calculateScore(List<Integer> answers) {
        if (answers == null || answers.size() != TOTAL_QUESTIONS) {
            throw new IllegalArgumentException("Danh sách câu trả lời DASS-21 phải có đúng 21 phần tử");
        }
        int sum = 0;
        for (int questionNumber : questionNumbers) {
            Integer val = answers.get(questionNumber - 1);
            if (val == null || val < MIN_ANSWER_SCORE || val > MAX_ANSWER_SCORE) {
                throw new IllegalArgumentException(
                        "Điểm câu hỏi số " + questionNumber + " phải là số nguyên từ 0 đến 3");
            }
            sum += val;
        }
        return sum * SCORE_MULTIPLIER;
    }

    public Dass21Severity classify(int multipliedScore) {
        if (multipliedScore < 0) {
            throw new IllegalArgumentException("Điểm DASS-21 không được âm: " + multipliedScore);
        }
        if (multipliedScore <= normalMax) {
            return Dass21Severity.NORMAL;
        }
        if (multipliedScore <= mildMax) {
            return Dass21Severity.MILD;
        }
        if (multipliedScore <= moderateMax) {
            return Dass21Severity.MODERATE;
        }
        if (multipliedScore <= severeMax) {
            return Dass21Severity.SEVERE;
        }
        return Dass21Severity.EXTREMELY_SEVERE;
    }

    public String buildSubscaleAdvice(Dass21Severity severity) {
        Dass21Severity effective = severity != null ? severity : Dass21Severity.NORMAL;
        return switch (effective) {
            case NORMAL -> "Chỉ số " + label + " ở mức Bình thường. Tiếp tục duy trì thói quen sinh hoạt và nghỉ ngơi điều độ.";
            case MILD -> "Chỉ số " + label + " ở mức Nhẹ. Nên dành thời gian thư giãn, vận động nhẹ và tham khảo bài tập trong Cẩm nang sức khỏe.";
            case MODERATE -> "Chỉ số " + label + " ở mức Vừa. Hãy theo dõi cảm xúc hằng ngày, chia sẻ với người tin cậy và cân nhắc đặt lịch tư vấn tâm lý.";
            case SEVERE -> "Chỉ số " + label + " ở mức Nặng. Khuyến nghị bạn đặt lịch tư vấn tâm lý ngay để được chuyên gia hỗ trợ chuyên sâu.";
            case EXTREMELY_SEVERE -> "Chỉ số " + label + " ở mức Rất nặng. Bạn nên đặt lịch gặp Chuyên gia tâm lý của nhà trường ngay trong thời gian sớm nhất.";
        };
    }
}
