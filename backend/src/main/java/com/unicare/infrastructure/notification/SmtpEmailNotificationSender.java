/**
 * Triển khai gửi Email thông báo qua SMTP chạy bất đồng bộ (@Async - UC-16).
 * Mọi lỗi SMTP đều được bắt an toàn để tuyệt đối không làm rollback thông báo In-App hoặc giao dịch lịch hẹn.
 */
package com.unicare.infrastructure.notification;

import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;
import com.unicare.domain.entity.User;
import com.unicare.domain.repository.NotificationRecipientRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class SmtpEmailNotificationSender implements EmailNotificationSender {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailNotificationSender.class);
    private static final String DEFAULT_FROM_ADDRESS = "noreply@unicare.edu.vn";

    private final JavaMailSender mailSender;
    private final NotificationRecipientRepository notificationRecipientRepository;
    private final boolean mailEnabled;
    private final String mailHost;
    private final String fromAddress;

    @Autowired
    public SmtpEmailNotificationSender(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            NotificationRecipientRepository notificationRecipientRepository,
            @Value("${app.mail.enabled:false}") boolean mailEnabled,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.mail.from:" + DEFAULT_FROM_ADDRESS + "}") String fromAddress
    ) {
        this(
                mailSenderProvider != null ? mailSenderProvider.getIfAvailable() : null,
                notificationRecipientRepository,
                mailEnabled,
                mailHost,
                fromAddress
        );
    }

    public SmtpEmailNotificationSender(
            JavaMailSender mailSender,
            NotificationRecipientRepository notificationRecipientRepository,
            boolean mailEnabled,
            String mailHost,
            String fromAddress
    ) {
        this.mailSender = mailSender;
        this.notificationRecipientRepository = notificationRecipientRepository;
        this.mailEnabled = mailEnabled;
        this.mailHost = mailHost != null ? mailHost.trim() : "";
        this.fromAddress = (fromAddress != null && !fromAddress.isBlank())
                ? fromAddress.trim()
                : DEFAULT_FROM_ADDRESS;
    }

    @Override
    @Async
    public void sendNotificationEmailsAsync(Notification notification, List<NotificationRecipient> recipients) {
        try {
            if (notification == null || recipients == null || recipients.isEmpty()) {
                return;
            }
            if (!mailEnabled || mailHost.isEmpty() || mailSender == null) {
                log.debug("Bỏ qua gửi email thông báo #{}: SMTP đang tắt hoặc chưa cấu hình MAIL_HOST.",
                        notification.getId());
                return;
            }

            List<NotificationRecipient> pushedRecipients = new ArrayList<>();
            String subject = "[UniCare] " + (notification.getTitle() != null ? notification.getTitle() : "Thông báo mới");

            for (NotificationRecipient recipient : recipients) {
                if (sendSingleEmailSafely(notification, recipient, subject)) {
                    recipient.setIsPushed(true);
                    if (recipient.getId() != null) {
                        pushedRecipients.add(recipient);
                    }
                }
            }

            if (!pushedRecipients.isEmpty() && notificationRecipientRepository != null) {
                notificationRecipientRepository.saveAll(pushedRecipients);
            }
        } catch (Exception ex) {
            log.warn("Không thể hoàn tất tiến trình gửi email bất đồng bộ: {}", ex.getMessage());
        }
    }

    private boolean sendSingleEmailSafely(Notification notification, NotificationRecipient recipient, String subject) {
        if (recipient == null || recipient.getUser() == null) {
            return false;
        }
        User user = recipient.getUser();
        String email = user.getEmail() != null ? user.getEmail().trim() : "";
        if (email.isEmpty() || email.indexOf('@') <= 0) {
            return false;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(email);
            message.setSubject(subject);
            message.setText(buildEmailBody(user, notification));
            mailSender.send(message);
            return true;
        } catch (Exception ex) {
            log.warn("Gửi email thông báo #{} tới '{}' thất bại: {}",
                    notification.getId(), email, ex.getMessage());
            return false;
        }
    }

    private String buildEmailBody(User user, Notification notification) {
        String recipientName = (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName().trim()
                : user.getUsername();
        String content = notification.getContent() != null ? notification.getContent() : "";
        return "Xin chào " + recipientName + ",\n\n"
                + content + "\n\n"
                + "---\n"
                + "Hệ thống Tư vấn & Chăm sóc Sức khỏe Tinh thần Sinh viên - UniCare";
    }
}
