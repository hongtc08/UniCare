/**
 * Interface gửi Email thông báo bất đồng bộ đi kèm thông báo In-App (UC-16).
 */
package com.unicare.infrastructure.notification;

import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;

import java.util.List;

public interface EmailNotificationSender {

    void sendNotificationEmailsAsync(Notification notification, List<NotificationRecipient> recipients);
}
