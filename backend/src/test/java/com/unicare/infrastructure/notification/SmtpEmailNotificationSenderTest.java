package com.unicare.infrastructure.notification;

import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.NotificationRecipientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SmtpEmailNotificationSenderTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private NotificationRecipientRepository notificationRecipientRepository;

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    private Notification sampleNotification;
    private User userWithEmail;
    private User userBlankNameWithEmail;
    private User userInvalidEmail;

    @BeforeEach
    void setUp() {
        sampleNotification = Notification.builder()
                .id(10L)
                .type("APPOINTMENT_REMINDER")
                .title("Nhắc lịch tư vấn tâm lý")
                .content("Bạn có lịch tư vấn lúc 08:00 ngày mai tại P.102.")
                .status("SENT")
                .build();

        userWithEmail = new User("24520001", "hash", "Nguyễn Văn A", Role.SINH_VIEN, UserStatus.ACTIVE);
        userWithEmail.setId(1L);
        userWithEmail.setEmail("  24520001@gm.uit.edu.vn ");

        userBlankNameWithEmail = new User("24520002", "hash", "   ", Role.SINH_VIEN, UserStatus.ACTIVE);
        userBlankNameWithEmail.setId(2L);
        userBlankNameWithEmail.setEmail("24520002@gm.uit.edu.vn");

        userInvalidEmail = new User("24520003", "hash", "Lê C", Role.SINH_VIEN, UserStatus.ACTIVE);
        userInvalidEmail.setId(3L);
        userInvalidEmail.setEmail("invalid-email");
    }

    @Test
    @DisplayName("Gửi email thành công cho người nhận hợp lệ, đánh dấu isPushed = true và bỏ qua user không có email")
    @SuppressWarnings("unchecked")
    void sendNotificationEmailsAsync_Success_MarksIsPushed() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
        SmtpEmailNotificationSender sender = new SmtpEmailNotificationSender(
                mailSenderProvider,
                notificationRecipientRepository,
                true,
                "smtp.gmail.com",
                "   "
        );

        NotificationRecipient rec1 = NotificationRecipient.builder()
                .id(101L).notification(sampleNotification).user(userWithEmail).isPushed(false).build();
        NotificationRecipient rec2NoId = NotificationRecipient.builder()
                .id(null).notification(sampleNotification).user(userBlankNameWithEmail).isPushed(false).build();
        NotificationRecipient rec3BadEmail = NotificationRecipient.builder()
                .id(103L).notification(sampleNotification).user(userInvalidEmail).isPushed(false).build();
        NotificationRecipient rec4NullEmail = NotificationRecipient.builder()
                .id(104L).notification(sampleNotification)
                .user(new User("24520004", "h", "SV 4", Role.SINH_VIEN, UserStatus.ACTIVE))
                .isPushed(false).build();
        NotificationRecipient rec5NullUser = NotificationRecipient.builder()
                .id(105L).notification(sampleNotification).user(null).isPushed(false).build();

        sender.sendNotificationEmailsAsync(
                sampleNotification,
                Arrays.asList(rec1, rec2NoId, rec3BadEmail, rec4NullEmail, rec5NullUser, null)
        );

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(2)).send(mailCaptor.capture());

        List<SimpleMailMessage> sentMessages = mailCaptor.getAllValues();
        assertThat(sentMessages.get(0).getFrom()).isEqualTo("noreply@unicare.edu.vn");
        assertThat(sentMessages.get(0).getTo()).containsExactly("24520001@gm.uit.edu.vn");
        assertThat(sentMessages.get(0).getSubject()).isEqualTo("[UniCare] Nhắc lịch tư vấn tâm lý");
        assertThat(sentMessages.get(0).getText()).contains("Nguyễn Văn A");

        assertThat(sentMessages.get(1).getText()).contains("24520002");

        assertThat(rec1.getIsPushed()).isTrue();
        assertThat(rec2NoId.getIsPushed()).isTrue();
        assertThat(rec3BadEmail.getIsPushed()).isFalse();

        ArgumentCaptor<List<NotificationRecipient>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(notificationRecipientRepository).saveAll(savedCaptor.capture());
        assertThat(savedCaptor.getValue()).containsExactly(rec1);
    }

    @Test
    @DisplayName("Bỏ qua êm ái khi SMTP đang tắt, thiếu MAIL_HOST, thiếu JavaMailSender hoặc dữ liệu rỗng")
    void sendNotificationEmailsAsync_SkipsSafelyWhenDisabledOrEmpty() {
        SmtpEmailNotificationSender disabledSender = new SmtpEmailNotificationSender(
                (ObjectProvider<JavaMailSender>) null,
                notificationRecipientRepository,
                false,
                null,
                "unicare@uit.edu.vn"
        );
        NotificationRecipient rec = NotificationRecipient.builder()
                .id(101L).notification(sampleNotification).user(userWithEmail).isPushed(false).build();

        disabledSender.sendNotificationEmailsAsync(null, List.of(rec));
        disabledSender.sendNotificationEmailsAsync(sampleNotification, null);
        disabledSender.sendNotificationEmailsAsync(sampleNotification, Collections.emptyList());
        disabledSender.sendNotificationEmailsAsync(sampleNotification, List.of(rec));

        SmtpEmailNotificationSender blankHostSender = new SmtpEmailNotificationSender(
                mailSender, notificationRecipientRepository, true, "   ", "unicare@uit.edu.vn"
        );
        blankHostSender.sendNotificationEmailsAsync(sampleNotification, List.of(rec));

        SmtpEmailNotificationSender nullMailBeanSender = new SmtpEmailNotificationSender(
                (JavaMailSender) null, notificationRecipientRepository, true, "smtp.uit.edu.vn", "unicare@uit.edu.vn"
        );
        nullMailBeanSender.sendNotificationEmailsAsync(sampleNotification, List.of(rec));

        verifyNoInteractions(mailSender, notificationRecipientRepository);
    }

    @Test
    @DisplayName("Bắt mọi lỗi SMTP và lỗi lưu DB, tuyệt đối không ném ngoại lệ ra ngoài làm rollback giao dịch")
    void sendNotificationEmailsAsync_SwallowsSmtpAndRepositoryExceptions() {
        Notification untitledNotif = Notification.builder().id(20L).title(null).content(null).build();
        NotificationRecipient recFail = NotificationRecipient.builder()
                .id(201L).notification(untitledNotif).user(userWithEmail).isPushed(false).build();
        NotificationRecipient recOk = NotificationRecipient.builder()
                .id(202L).notification(untitledNotif).user(userBlankNameWithEmail).isPushed(false).build();

        doThrow(new MailSendException("SMTP timeout"))
                .doNothing()
                .when(mailSender).send(any(SimpleMailMessage.class));
        doThrow(new RuntimeException("DB connection glitch"))
                .when(notificationRecipientRepository).saveAll(anyList());

        SmtpEmailNotificationSender sender = new SmtpEmailNotificationSender(
                mailSender, notificationRecipientRepository, true, "smtp.uit.edu.vn", "ctsv@uit.edu.vn"
        );

        assertThatCode(() -> sender.sendNotificationEmailsAsync(untitledNotif, List.of(recFail, recOk)))
                .doesNotThrowAnyException();

        assertThat(recFail.getIsPushed()).isFalse();
        assertThat(recOk.getIsPushed()).isTrue();

        // Kiểm tra nhánh notificationRecipientRepository == null
        SmtpEmailNotificationSender noRepoSender = new SmtpEmailNotificationSender(
                mailSender, null, true, "smtp.uit.edu.vn", "ctsv@uit.edu.vn"
        );
        reset(mailSender);
        assertThatCode(() -> noRepoSender.sendNotificationEmailsAsync(sampleNotification, List.of(recOk)))
                .doesNotThrowAnyException();
    }
}
