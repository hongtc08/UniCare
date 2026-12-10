package com.unicare.application.service.impl;

import com.unicare.application.dto.request.Dass21AnswerItemRequest;
import com.unicare.application.dto.request.SubmitDass21Request;
import com.unicare.application.dto.response.Dass21AiAnalysisResponse;
import com.unicare.application.dto.response.Dass21HistoryResponse;
import com.unicare.application.dto.response.Dass21OptionResponse;
import com.unicare.application.dto.response.Dass21QuestionResponse;
import com.unicare.application.dto.response.Dass21QuestionnaireResponse;
import com.unicare.application.dto.response.Dass21ResultResponse;
import com.unicare.application.dto.response.Dass21ScorePointResponse;
import com.unicare.application.service.AiAnalysisService;
import com.unicare.application.service.Dass21Service;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Dass21Result;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Dass21Severity;
import com.unicare.domain.enums.Dass21Subscale;
import com.unicare.domain.enums.Role;
import com.unicare.domain.repository.Dass21ResultRepository;
import com.unicare.domain.repository.StudentRepository;
import com.unicare.domain.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Triển khai nghiệp vụ Bài trắc nghiệm Tâm lý DASS-21, tự động chấm điểm 3 thang đo (x2),
 * phân loại 5 mức độ, sinh gợi ý hành động và gọi AI phân tích (bên ngoài transaction).
 */
@Service
public class Dass21ServiceImpl implements Dass21Service {

    private static final Logger log = LoggerFactory.getLogger(Dass21ServiceImpl.class);
    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final long FUTURE_TOLERANCE_MINUTES = 5L;

    private static final Comparator<Dass21Result> CHRONOLOGICAL_COMPARATOR = Comparator
            .comparing(Dass21Result::getTestDate, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(Dass21Result::getId, Comparator.nullsFirst(Comparator.naturalOrder()));

    private static final List<Dass21OptionResponse> STANDARD_OPTIONS = List.of(
            new Dass21OptionResponse(0, "Không đúng với tôi chút nào cả"),
            new Dass21OptionResponse(1, "Đúng với tôi phần nào, hoặc thỉnh thoảng mới đúng"),
            new Dass21OptionResponse(2, "Đúng với tôi phần nhiều, hoặc phần lớn thời gian là đúng"),
            new Dass21OptionResponse(3, "Hoàn toàn đúng với tôi, hoặc hầu hết thời gian là đúng")
    );

    private static final List<Dass21QuestionResponse> STANDARD_QUESTIONS = List.of(
            question(1, "Tôi thấy khó mà thoải mái được.", Dass21Subscale.STRESS),
            question(2, "Tôi bị khô miệng.", Dass21Subscale.ANXIETY),
            question(3, "Tôi dường như không thấy có chút cảm xúc tích cực nào.", Dass21Subscale.DEPRESSION),
            question(4, "Tôi bị rối loạn nhịp thở (thở gấp, khó thở dù chẳng làm việc gì nặng).", Dass21Subscale.ANXIETY),
            question(5, "Tôi thấy khó bắt tay vào công việc.", Dass21Subscale.DEPRESSION),
            question(6, "Tôi có xu hướng phản ứng thái quá với các tình huống.", Dass21Subscale.STRESS),
            question(7, "Tôi bị run (ví dụ: tay chân run).", Dass21Subscale.ANXIETY),
            question(8, "Tôi thấy mình đang tiêu tốn quá nhiều năng lượng cho sự căng thẳng thần kinh.", Dass21Subscale.STRESS),
            question(9, "Tôi lo lắng về những tình huống có thể khiến mình hoảng sợ và tự làm mình lố bịch.", Dass21Subscale.ANXIETY),
            question(10, "Tôi thấy mình chẳng có gì để mong đợi cả.", Dass21Subscale.DEPRESSION),
            question(11, "Tôi thấy bản thân dễ bị kích động.", Dass21Subscale.STRESS),
            question(12, "Tôi thấy khó thư giãn được.", Dass21Subscale.STRESS),
            question(13, "Tôi cảm thấy chán nản và buồn bã.", Dass21Subscale.DEPRESSION),
            question(14, "Tôi không chấp nhận được bất cứ việc gì cản trở tôi tiếp tục công việc đang làm.", Dass21Subscale.STRESS),
            question(15, "Tôi thấy mình gần như hoảng loạn.", Dass21Subscale.ANXIETY),
            question(16, "Tôi không thể hào hứng với bất kỳ việc gì.", Dass21Subscale.DEPRESSION),
            question(17, "Tôi cảm thấy mình chẳng đáng làm người / giá trị bản thân rất thấp.", Dass21Subscale.DEPRESSION),
            question(18, "Tôi thấy mình khá dễ phật ý, tự ái.", Dass21Subscale.STRESS),
            question(19, "Tôi nghe thấy rõ tiếng nhịp tim mình dù chẳng làm việc gì nặng (ví dụ: cảm giác nhịp tim tăng, tim đập hẫng).", Dass21Subscale.ANXIETY),
            question(20, "Tôi cảm thấy sợ hãi vô cớ.", Dass21Subscale.ANXIETY),
            question(21, "Tôi cảm thấy cuộc sống vô nghĩa.", Dass21Subscale.DEPRESSION)
    );

    private final Dass21ResultRepository dass21ResultRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final AiAnalysisService aiAnalysisService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public Dass21ServiceImpl(
            Dass21ResultRepository dass21ResultRepository,
            StudentRepository studentRepository,
            UserRepository userRepository
    ) {
        this(dass21ResultRepository, studentRepository, userRepository, null, (TransactionTemplate) null, Clock.system(VIETNAM_ZONE));
    }

    public Dass21ServiceImpl(
            Dass21ResultRepository dass21ResultRepository,
            StudentRepository studentRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this(dass21ResultRepository, studentRepository, userRepository, null, (TransactionTemplate) null, clock);
    }

    @Autowired
    public Dass21ServiceImpl(
            Dass21ResultRepository dass21ResultRepository,
            StudentRepository studentRepository,
            UserRepository userRepository,
            AiAnalysisService aiAnalysisService,
            PlatformTransactionManager transactionManager
    ) {
        this(
                dass21ResultRepository,
                studentRepository,
                userRepository,
                aiAnalysisService,
                transactionManager != null ? new TransactionTemplate(transactionManager) : null,
                Clock.system(VIETNAM_ZONE)
        );
    }

    public Dass21ServiceImpl(
            Dass21ResultRepository dass21ResultRepository,
            StudentRepository studentRepository,
            UserRepository userRepository,
            AiAnalysisService aiAnalysisService,
            TransactionTemplate transactionTemplate,
            Clock clock
    ) {
        this.dass21ResultRepository = dass21ResultRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.aiAnalysisService = aiAnalysisService;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock != null ? clock : Clock.system(VIETNAM_ZONE);
    }

    @Override
    @Transactional(readOnly = true)
    public Dass21QuestionnaireResponse getQuestionnaire(String currentUsername) {
        User currentUser = resolveAuthenticatedUser(currentUsername);
        if (currentUser.getRole() != Role.SINH_VIEN
                && currentUser.getRole() != Role.NHAN_VIEN_Y_TE
                && currentUser.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Bạn không có quyền truy cập bộ câu hỏi DASS-21");
        }

        return Dass21QuestionnaireResponse.builder()
                .code("DASS-21")
                .title("Thang đánh giá Trầm cảm - Lo âu - Căng thẳng (DASS-21)")
                .instruction("Hãy đọc mỗi câu và chọn mức độ từ 0 đến 3 mô tả đúng nhất tình trạng của bạn trong 1 tuần (7 ngày) vừa qua.")
                .disclaimer("Kết quả bài test DASS-21 chỉ mang tính chất sàng lọc ban đầu, không thay thế cho chẩn đoán y khoa.")
                .totalQuestions(Dass21Subscale.TOTAL_QUESTIONS)
                .minScorePerQuestion(Dass21Subscale.MIN_ANSWER_SCORE)
                .maxScorePerQuestion(Dass21Subscale.MAX_ANSWER_SCORE)
                .scoreMultiplier(Dass21Subscale.SCORE_MULTIPLIER)
                .options(STANDARD_OPTIONS)
                .questions(STANDARD_QUESTIONS)
                .build();
    }

    /**
     * Không đặt @Transactional ở method này để tách biệt transaction lưu Dass21Result
     * và bước gọi LLM qua HTTP trong AiAnalysisService.
     */
    @Override
    public Dass21ResultResponse submitAssessment(SubmitDass21Request request, String currentUsername) {
        List<Integer> normalizedAnswers = extractAndValidateAnswers(request);

        Dass21Result saved = executeInTransaction(() -> {
            User currentUser = resolveCurrentStudentUser(currentUsername);
            OffsetDateTime effectiveTestDate = resolveEffectiveTestDate(request.getTestDate(), OffsetDateTime.now(clock));

            Student student = resolveOrCreateStudent(currentUser);

            int depressionScore = Dass21Subscale.DEPRESSION.calculateScore(normalizedAnswers);
            int anxietyScore = Dass21Subscale.ANXIETY.calculateScore(normalizedAnswers);
            int stressScore = Dass21Subscale.STRESS.calculateScore(normalizedAnswers);

            Dass21Severity depressionSeverity = Dass21Subscale.DEPRESSION.classify(depressionScore);
            Dass21Severity anxietySeverity = Dass21Subscale.ANXIETY.classify(anxietyScore);
            Dass21Severity stressSeverity = Dass21Subscale.STRESS.classify(stressScore);

            Dass21Result entity = Dass21Result.builder()
                    .student(student)
                    .testDate(effectiveTestDate)
                    .answers(normalizedAnswers)
                    .depressionScore(depressionScore)
                    .anxietyScore(anxietyScore)
                    .stressScore(stressScore)
                    .depressionLevel(depressionSeverity.getLabel())
                    .anxietyLevel(anxietySeverity.getLabel())
                    .stressLevel(stressSeverity.getLabel())
                    .build();

            return dass21ResultRepository.save(entity);
        });

        Dass21ResultResponse response = Dass21ResultResponse.fromEntity(saved);
        if (aiAnalysisService != null && saved != null && saved.getId() != null) {
            try {
                Dass21AiAnalysisResponse aiAnalysis = aiAnalysisService.analyzeAndSave(saved.getId());
                if (aiAnalysis != null) {
                    response.setAiAnalysis(aiAnalysis);
                }
            } catch (Exception ex) {
                log.warn("Không thể chạy phân tích AI cho DASS-21 #{}: {}", saved.getId(), ex.getMessage());
            }
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Dass21HistoryResponse getMyHistory(
            String currentUsername,
            Long requestedStudentId,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        User currentUser = resolveAuthenticatedUser(currentUsername);
        Long targetStudentId;
        if (currentUser.getRole() == Role.SINH_VIEN) {
            if (requestedStudentId != null && !requestedStudentId.equals(currentUser.getId())) {
                throw new AccessDeniedException("Sinh viên chỉ được phép xem kết quả DASS-21 của chính mình");
            }
            targetStudentId = currentUser.getId();
        } else if (currentUser.getRole() == Role.NHAN_VIEN_Y_TE || currentUser.getRole() == Role.BAN_QUAN_LY) {
            if (requestedStudentId == null) {
                throw new BadRequestException("Vui lòng truyền mã ID sinh viên (studentId) để xem lịch sử DASS-21");
            }
            User targetStudent = userRepository.findById(requestedStudentId)
                    .or(() -> userRepository.findByUsername(String.valueOf(requestedStudentId)))
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Không tìm thấy sinh viên với mã ID/MSSV: " + requestedStudentId));
            if (targetStudent.getRole() != Role.SINH_VIEN) {
                throw new BadRequestException(
                        "Tài khoản mục tiêu (ID: " + requestedStudentId + ") không phải là sinh viên");
            }
            targetStudentId = targetStudent.getId();
        } else {
            throw new AccessDeniedException("Bạn không có quyền xem lịch sử đánh giá DASS-21");
        }

        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw new BadRequestException("Ngày kết thúc (toDate) không được nhỏ hơn ngày bắt đầu (fromDate)");
        }

        List<Dass21Result> entities = queryStudentResults(targetStudentId, fromDate, toDate);
        List<Dass21ResultResponse> resultsDesc = entities.stream()
                .map(Dass21ResultResponse::fromEntity)
                .toList();
        Dass21ResultResponse latestResult = resultsDesc.isEmpty() ? null : resultsDesc.get(0);
        List<Dass21ScorePointResponse> scoreTrendAsc = entities.stream()
                .sorted(CHRONOLOGICAL_COMPARATOR)
                .map(Dass21ScorePointResponse::fromEntity)
                .toList();

        return Dass21HistoryResponse.builder()
                .totalTests(resultsDesc.size())
                .latestResult(latestResult)
                .scoreTrend(scoreTrendAsc)
                .results(resultsDesc)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Dass21ResultResponse getMyResultById(Long id, String currentUsername) {
        if (id == null) {
            throw new BadRequestException("Vui lòng cung cấp mã kết quả DASS-21 hợp lệ");
        }
        User currentUser = resolveAuthenticatedUser(currentUsername);
        if (currentUser.getRole() != Role.SINH_VIEN
                && currentUser.getRole() != Role.NHAN_VIEN_Y_TE
                && currentUser.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Bạn không có quyền xem chi tiết kết quả DASS-21");
        }

        Dass21Result result = dass21ResultRepository.findByIdWithStudent(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kết quả DASS-21 với mã ID: " + id));

        if (currentUser.getRole() == Role.SINH_VIEN
                && (result.getStudent() == null || !currentUser.getId().equals(result.getStudent().getId()))) {
            throw new AccessDeniedException("Sinh viên chỉ được phép xem kết quả DASS-21 của chính mình");
        }

        return Dass21ResultResponse.fromEntity(result);
    }

    @Override
    public Dass21ResultResponse reanalyzeResult(Long id, String currentUsername) {
        if (id == null) {
            throw new BadRequestException("Vui lòng cung cấp mã kết quả DASS-21 hợp lệ");
        }

        Dass21Result result = executeReadInTransaction(() -> {
            User currentUser = resolveCurrentStudentUser(currentUsername);
            Dass21Result found = dass21ResultRepository.findByIdWithStudent(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kết quả DASS-21 với mã ID: " + id));
            if (found.getStudent() == null || !currentUser.getId().equals(found.getStudent().getId())) {
                throw new AccessDeniedException("Sinh viên chỉ được phép phân tích lại kết quả DASS-21 của chính mình");
            }
            return found;
        });

        Dass21ResultResponse response = Dass21ResultResponse.fromEntity(result);
        if (aiAnalysisService != null) {
            Dass21AiAnalysisResponse aiAnalysis = aiAnalysisService.analyzeAndSave(id);
            if (aiAnalysis != null) {
                response.setAiAnalysis(aiAnalysis);
            }
        }
        return response;
    }

    private <T> T executeInTransaction(java.util.function.Supplier<T> action) {
        if (transactionTemplate == null) {
            return action.get();
        }
        return transactionTemplate.execute(status -> action.get());
    }

    private <T> T executeReadInTransaction(java.util.function.Supplier<T> action) {
        if (transactionTemplate == null) {
            return action.get();
        }
        TransactionTemplate readTemplate = new TransactionTemplate(transactionTemplate.getTransactionManager());
        readTemplate.setReadOnly(true);
        return readTemplate.execute(status -> action.get());
    }

    private static Dass21QuestionResponse question(int questionNumber, String content, Dass21Subscale subscale) {
        return Dass21QuestionResponse.builder()
                .questionNumber(questionNumber)
                .index(questionNumber - 1)
                .content(content)
                .subscale(subscale.getCode())
                .subscaleLabel(subscale.getLabel())
                .build();
    }

    private User resolveAuthenticatedUser(String currentUsername) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này");
        }
        return userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản: " + currentUsername));
    }

    private User resolveCurrentStudentUser(String currentUsername) {
        User currentUser = resolveAuthenticatedUser(currentUsername);
        if (currentUser.getRole() == Role.BAN_QUAN_LY) {
            throw new AccessDeniedException(
                    "Ban quản lý không được phép thực hiện hoặc xem chi tiết bài đánh giá DASS-21 cá nhân");
        }
        if (currentUser.getRole() != Role.SINH_VIEN) {
            throw new AccessDeniedException(
                    "Chỉ tài khoản sinh viên mới có quyền làm bài và xem kết quả DASS-21 cá nhân");
        }
        return currentUser;
    }

    private Student resolveOrCreateStudent(User user) {
        return studentRepository.findById(user.getId())
                .orElseGet(() -> {
                    Student newStudent = new Student(user.getId(), user, user.getUsername(), null);
                    return studentRepository.save(newStudent);
                });
    }

    private OffsetDateTime resolveEffectiveTestDate(OffsetDateTime requestedTestDate, OffsetDateTime now) {
        if (requestedTestDate == null) {
            return now;
        }
        if (requestedTestDate.isAfter(now.plusMinutes(FUTURE_TOLERANCE_MINUTES))) {
            throw new BadRequestException("Thời điểm nộp bài DASS-21 không được ở trong tương lai");
        }
        return requestedTestDate.atZoneSameInstant(VIETNAM_ZONE).toOffsetDateTime();
    }

    private List<Dass21Result> queryStudentResults(Long studentId, LocalDate fromDate, LocalDate toDate) {
        List<Dass21Result> rawList;
        if (fromDate != null || toDate != null) {
            LocalDate effectiveFrom = fromDate != null ? fromDate : LocalDate.of(2000, 1, 1);
            LocalDate effectiveTo = toDate != null ? toDate : LocalDate.now(clock);
            OffsetDateTime startTime = effectiveFrom.atStartOfDay(VIETNAM_ZONE).toOffsetDateTime();
            OffsetDateTime endTime = effectiveTo.plusDays(1).atStartOfDay(VIETNAM_ZONE).toOffsetDateTime();
            rawList = dass21ResultRepository.findByStudentIdAndTestDateRange(studentId, startTime, endTime);
        } else {
            rawList = dass21ResultRepository.findByStudentIdWithStudentOrderByTestDateDesc(studentId);
        }
        return rawList != null ? rawList : Collections.emptyList();
    }

    private List<Integer> extractAndValidateAnswers(SubmitDass21Request request) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu bài làm DASS-21 không được để trống");
        }

        List<Integer> rawAnswers = resolveRawAnswerList(request);
        if (rawAnswers.size() < Dass21Subscale.TOTAL_QUESTIONS) {
            throw new BadRequestException(
                    "Vui lòng trả lời đầy đủ 21 câu hỏi DASS-21 (mới nhận được " + rawAnswers.size() + "/21 câu)");
        }
        if (rawAnswers.size() > Dass21Subscale.TOTAL_QUESTIONS) {
            throw new BadRequestException(
                    "Bài đánh giá DASS-21 chỉ gồm đúng 21 câu hỏi (nhận được " + rawAnswers.size() + " câu)");
        }

        validateAnswerValues(rawAnswers);
        return List.copyOf(rawAnswers);
    }

    private List<Integer> resolveRawAnswerList(SubmitDass21Request request) {
        if (request.getAnswers() != null) {
            return request.getAnswers();
        }
        List<Dass21AnswerItemRequest> items = request.getResponses();
        if (items == null || items.isEmpty()) {
            throw new BadRequestException("Vui lòng trả lời đầy đủ 21 câu hỏi DASS-21 trước khi nộp bài");
        }
        return mapResponseItemsToOrderedAnswers(items);
    }

    private List<Integer> mapResponseItemsToOrderedAnswers(List<Dass21AnswerItemRequest> items) {
        List<Integer> ordered = new ArrayList<>(Collections.nCopies(Dass21Subscale.TOTAL_QUESTIONS, null));
        for (Dass21AnswerItemRequest item : items) {
            if (item == null || item.getQuestionNumber() == null) {
                throw new BadRequestException("Mỗi câu trả lời cần có số thứ tự câu hỏi từ 1 đến 21");
            }
            int qNum = item.getQuestionNumber();
            if (qNum < 1 || qNum > Dass21Subscale.TOTAL_QUESTIONS) {
                throw new BadRequestException("Số thứ tự câu hỏi không hợp lệ: " + qNum + " (chỉ chấp nhận 1 đến 21)");
            }
            if (ordered.get(qNum - 1) != null) {
                throw new BadRequestException("Câu hỏi số " + qNum + " bị gửi trùng lặp");
            }
            ordered.set(qNum - 1, item.getScore());
        }
        return ordered;
    }

    private void validateAnswerValues(List<Integer> rawAnswers) {
        List<Integer> missingQuestions = new ArrayList<>();
        List<Integer> invalidRangeQuestions = new ArrayList<>();

        for (int i = 0; i < Dass21Subscale.TOTAL_QUESTIONS; i++) {
            Integer score = rawAnswers.get(i);
            int questionNumber = i + 1;
            if (score == null) {
                missingQuestions.add(questionNumber);
            } else if (score < Dass21Subscale.MIN_ANSWER_SCORE || score > Dass21Subscale.MAX_ANSWER_SCORE) {
                invalidRangeQuestions.add(questionNumber);
            }
        }

        if (!missingQuestions.isEmpty()) {
            throw new BadRequestException(
                    "Vui lòng trả lời đầy đủ 21 câu hỏi DASS-21. Các câu còn thiếu: " + formatNumbers(missingQuestions));
        }
        if (!invalidRangeQuestions.isEmpty()) {
            throw new BadRequestException(
                    "Điểm mỗi câu hỏi DASS-21 phải nằm trong thang 0 đến 3. Câu không hợp lệ: "
                            + formatNumbers(invalidRangeQuestions));
        }
    }

    private String formatNumbers(List<Integer> numbers) {
        return numbers.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }
}
