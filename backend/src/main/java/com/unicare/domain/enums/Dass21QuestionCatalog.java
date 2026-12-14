package com.unicare.domain.enums;

import java.util.List;

/**
 * Danh mục chuẩn 21 câu hỏi DASS-21 dùng chung giữa tầng đánh giá và tầng phân tích AI.
 */
public final class Dass21QuestionCatalog {

    public static final int QUESTION_NOTHING_TO_LOOK_FORWARD = 10;
    public static final int QUESTION_LIFE_MEANINGLESS = 21;

    private static final List<QuestionEntry> QUESTIONS = List.of(
            new QuestionEntry(1, "Tôi thấy khó mà thoải mái được.", Dass21Subscale.STRESS),
            new QuestionEntry(2, "Tôi bị khô miệng.", Dass21Subscale.ANXIETY),
            new QuestionEntry(3, "Tôi dường như không thấy có chút cảm xúc tích cực nào.", Dass21Subscale.DEPRESSION),
            new QuestionEntry(4, "Tôi bị rối loạn nhịp thở (thở gấp, khó thở dù chẳng làm việc gì nặng).", Dass21Subscale.ANXIETY),
            new QuestionEntry(5, "Tôi thấy khó bắt tay vào công việc.", Dass21Subscale.DEPRESSION),
            new QuestionEntry(6, "Tôi có xu hướng phản ứng thái quá với các tình huống.", Dass21Subscale.STRESS),
            new QuestionEntry(7, "Tôi bị run (ví dụ: tay chân run).", Dass21Subscale.ANXIETY),
            new QuestionEntry(8, "Tôi thấy mình đang tiêu tốn quá nhiều năng lượng cho sự căng thẳng thần kinh.", Dass21Subscale.STRESS),
            new QuestionEntry(9, "Tôi lo lắng về những tình huống có thể khiến mình hoảng sợ và tự làm mình lố bịch.", Dass21Subscale.ANXIETY),
            new QuestionEntry(10, "Tôi thấy mình chẳng có gì để mong đợi cả.", Dass21Subscale.DEPRESSION),
            new QuestionEntry(11, "Tôi thấy bản thân dễ bị kích động.", Dass21Subscale.STRESS),
            new QuestionEntry(12, "Tôi thấy khó thư giãn được.", Dass21Subscale.STRESS),
            new QuestionEntry(13, "Tôi cảm thấy chán nản và buồn bã.", Dass21Subscale.DEPRESSION),
            new QuestionEntry(14, "Tôi không chấp nhận được bất cứ việc gì cản trở tôi tiếp tục công việc đang làm.", Dass21Subscale.STRESS),
            new QuestionEntry(15, "Tôi thấy mình gần như hoảng loạn.", Dass21Subscale.ANXIETY),
            new QuestionEntry(16, "Tôi không thể hào hứng với bất kỳ việc gì.", Dass21Subscale.DEPRESSION),
            new QuestionEntry(17, "Tôi cảm thấy mình chẳng đáng làm người / giá trị bản thân rất thấp.", Dass21Subscale.DEPRESSION),
            new QuestionEntry(18, "Tôi thấy mình khá dễ phật ý, tự ái.", Dass21Subscale.STRESS),
            new QuestionEntry(19, "Tôi nghe thấy rõ tiếng nhịp tim mình dù chẳng làm việc gì nặng (ví dụ: cảm giác nhịp tim tăng, tim đập hẫng).", Dass21Subscale.ANXIETY),
            new QuestionEntry(20, "Tôi cảm thấy sợ hãi vô cớ.", Dass21Subscale.ANXIETY),
            new QuestionEntry(21, "Tôi cảm thấy cuộc sống vô nghĩa.", Dass21Subscale.DEPRESSION)
    );

    private Dass21QuestionCatalog() {
    }

    public static List<QuestionEntry> all() {
        return QUESTIONS;
    }

    public static QuestionEntry byNumber(int questionNumber) {
        if (questionNumber < 1 || questionNumber > QUESTIONS.size()) {
            throw new IllegalArgumentException("Số thứ tự câu hỏi DASS-21 không hợp lệ: " + questionNumber);
        }
        return QUESTIONS.get(questionNumber - 1);
    }

    public static QuestionEntry byIndex(int index) {
        if (index < 0 || index >= QUESTIONS.size()) {
            throw new IllegalArgumentException("Chỉ số câu hỏi DASS-21 không hợp lệ: " + index);
        }
        return QUESTIONS.get(index);
    }

    public record QuestionEntry(int questionNumber, String content, Dass21Subscale subscale) {
    }
}
