package istad.co.notificationservice.app.schedule;


import istad.co.notificationservice.app.email.service.EmailService;
import istad.co.notificationservice.app.notification.repository.NotificationRepository;
import istad.co.notificationservice.app.slack.service.SlackService;
import istad.co.notificationservice.app.sms.sms.SmsService;
import istad.co.notificationservice.domain.Notification;
import istad.co.notificationservice.domain.status.NotificationStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationRetryScheduler {

    private final NotificationRepository notificationRepository;
    private final EmailService emailService;
    private final SmsService smsService;
    private final SlackService slackService;

    @Scheduled(fixedRate = 60000) // Run every minute
    public void retryFailedNotifications() {
        log.debug("Checking for failed notifications to retry");

        List<Notification> failedNotifications = notificationRepository
                .findByStatusAndRetryCountLessThan(NotificationStatus.RETRY, 3);

        if (failedNotifications.isEmpty()) {
            return;
        }

        log.info("Found {} notifications to retry", failedNotifications.size());

        for (Notification notification : failedNotifications) {
            retryNotification(notification);
        }
    }

    private void retryNotification(Notification notification) {
        log.info("Retrying notification: {}, attempt: {}",
                notification.getId(), notification.getRetryCount() + 1);

        try {
            boolean success = false;

            switch (notification.getType()) {
                case EMAIL:
                    success = emailService.sendEmail(
                            notification.getRecipientEmail(),
                            notification.getSubject(),
                            notification.getBody()
                    );
                    break;
                case SMS:
                    success = smsService.sendSms(
                            notification.getRecipientPhone(),
                            notification.getBody()
                    );
                    break;
                case SLACK:
                    success = slackService.sendSlackMessage(
                            notification.getBody()
                    );
                    break;
            }

            if (success) {
                notification.setStatus(NotificationStatus.SENT);
                notification.setSentAt(java.time.LocalDateTime.now());
                log.info("Notification retry successful: {}", notification.getId());
            } else {
                notification.setRetryCount(notification.getRetryCount() + 1);
                if (notification.getRetryCount() >= notification.getMaxRetries()) {
                    notification.setStatus(NotificationStatus.FAILED);
                    log.warn("Notification max retries reached: {}", notification.getId());
                }
            }

            notificationRepository.save(notification);

        } catch (Exception e) {
            log.error("Error retrying notification: {}", notification.getId(), e);
            notification.setRetryCount(notification.getRetryCount() + 1);
            notification.setErrorMessage(e.getMessage());

            if (notification.getRetryCount() >= notification.getMaxRetries()) {
                notification.setStatus(NotificationStatus.FAILED);
            }

            notificationRepository.save(notification);
        }
    }
}

