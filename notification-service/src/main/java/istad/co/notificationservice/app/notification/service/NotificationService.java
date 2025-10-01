package istad.co.notificationservice.app.notification.service;

import istad.co.notificationservice.app.email.service.EmailService;
import istad.co.notificationservice.app.notification.dto.NotificationDTO;
import istad.co.notificationservice.app.notification.dto.SendNotificationRequest;
import istad.co.notificationservice.app.notification.dto.UpdatePreferenceRequest;
import istad.co.notificationservice.app.notification.dto.UserPreferenceDTO;
import istad.co.notificationservice.app.notification.repository.NotificationRepository;
import istad.co.notificationservice.app.notification.repository.NotificationTemplateRepository;
import istad.co.notificationservice.app.notification.repository.UserPreferenceRepository;
import istad.co.notificationservice.app.slack.service.SlackService;
import istad.co.notificationservice.app.sms.sms.SmsService;
import istad.co.notificationservice.domain.Notification;
import istad.co.notificationservice.domain.NotificationTemplate;
import istad.co.notificationservice.domain.UserPreference;
import istad.co.notificationservice.domain.status.EventType;
import istad.co.notificationservice.domain.status.NotificationStatus;
import istad.co.notificationservice.domain.status.NotificationType;
import istad.co.notificationservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationTemplateRepository templateRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final EmailService emailService;
    private final SmsService smsService;
    private final SlackService slackService;

    @Transactional
    public NotificationDTO sendNotification(SendNotificationRequest request) {
        log.info("Sending notification to user: {}, type: {}", request.getUserId(), request.getType());

        // Check user preferences
        if (!shouldSendNotification(request.getUserId(), request.getType())) {
            log.info("Notification skipped due to user preferences");
            return null;
        }

        // Create notification record
        Notification notification = Notification.builder()
                .userId(request.getUserId())
                .type(request.getType())
                .subject(request.getSubject())
                .body(request.getBody())
                .recipientEmail(request.getRecipientEmail())
                .recipientPhone(request.getRecipientPhone())
                .status(NotificationStatus.PENDING)
                .metadata(request.getMetadata())
                .build();

        notification = notificationRepository.save(notification);

        // Send notification async
        sendNotificationAsync(notification);

        return mapToDTO(notification);
    }

    @Transactional
    public void sendEventNotification(EventType eventType, Long userId, String recipientEmail,
                                      Map<String, String> variables) {
        log.info("Sending event notification: {} for user: {}", eventType, userId);

        // Get templates for all enabled notification types
        UserPreference preferences = getUserPreferences(userId);

        if (preferences.getEmailEnabled()) {
            sendTemplatedNotification(eventType, NotificationType.EMAIL, userId, recipientEmail, variables);
        }

        if (preferences.getSlackEnabled()) {
            sendTemplatedNotification(eventType, NotificationType.SLACK, userId, recipientEmail, variables);
        }
    }

    @Transactional
    protected void sendTemplatedNotification(EventType eventType, NotificationType notificationType,
                                             Long userId, String recipientEmail, Map<String, String> variables) {

        NotificationTemplate template = templateRepository
                .findByEventTypeAndNotificationTypeAndIsActiveTrue(eventType, notificationType)
                .orElse(null);

        if (template == null) {
            log.warn("No template found for event: {}, type: {}", eventType, notificationType);
            return;
        }

        // Replace variables in template
        String subject = replaceVariables(template.getSubject(), variables);
        String body = replaceVariables(template.getBody(), variables);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(userId)
                .type(notificationType)
                .subject(subject)
                .body(body)
                .recipientEmail(recipientEmail)
                .metadata(Map.of("eventType", eventType.toString()))
                .build();

        sendNotification(request);
    }

    @Transactional(readOnly = true)
    public Page<NotificationDTO> getUserNotifications(Long userId, Pageable pageable) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(this::mapToDTO);
    }

    @Transactional
    public UserPreferenceDTO updateUserPreferences(Long userId, UpdatePreferenceRequest request) {
        log.info("Updating preferences for user: {}", userId);

        UserPreference preference = preferenceRepository.findByUserId(userId)
                .orElse(UserPreference.builder().userId(userId).build());

        if (request.getEmailEnabled() != null) {
            preference.setEmailEnabled(request.getEmailEnabled());
        }
        if (request.getSmsEnabled() != null) {
            preference.setSmsEnabled(request.getSmsEnabled());
        }
        if (request.getSlackEnabled() != null) {
            preference.setSlackEnabled(request.getSlackEnabled());
        }
        if (request.getDeploymentNotifications() != null) {
            preference.setDeploymentNotifications(request.getDeploymentNotifications());
        }
        if (request.getAlertNotifications() != null) {
            preference.setAlertNotifications(request.getAlertNotifications());
        }
        if (request.getBillingNotifications() != null) {
            preference.setBillingNotifications(request.getBillingNotifications());
        }
        if (request.getMarketingNotifications() != null) {
            preference.setMarketingNotifications(request.getMarketingNotifications());
        }

        preference = preferenceRepository.save(preference);

        return mapPreferenceToDTO(preference);
    }

    @Transactional(readOnly = true)
    public UserPreferenceDTO getUserPreferencesDTO(Long userId) {
        UserPreference preference = getUserPreferences(userId);
        return mapPreferenceToDTO(preference);
    }

    private void sendNotificationAsync(Notification notification) {
        new Thread(() -> {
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

                updateNotificationStatus(notification.getId(), success, null);

            } catch (Exception e) {
                log.error("Failed to send notification: {}", notification.getId(), e);
                updateNotificationStatus(notification.getId(), false, e.getMessage());
            }
        }).start();
    }

    @Transactional
    protected void updateNotificationStatus(Long notificationId, boolean success, String errorMessage) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));

        if (success) {
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(LocalDateTime.now());
        } else {
            notification.setRetryCount(notification.getRetryCount() + 1);

            if (notification.getRetryCount() >= notification.getMaxRetries()) {
                notification.setStatus(NotificationStatus.FAILED);
            } else {
                notification.setStatus(NotificationStatus.RETRY);
            }

            notification.setErrorMessage(errorMessage);
        }

        notificationRepository.save(notification);
    }

    private boolean shouldSendNotification(Long userId, NotificationType type) {
        UserPreference preferences = getUserPreferences(userId);

        return switch (type) {
            case EMAIL -> preferences.getEmailEnabled();
            case SMS -> preferences.getSmsEnabled();
            case SLACK -> preferences.getSlackEnabled();
            default -> true;
        };
    }

    private UserPreference getUserPreferences(Long userId) {
        return preferenceRepository.findByUserId(userId)
                .orElse(UserPreference.builder()
                        .userId(userId)
                        .emailEnabled(true)
                        .smsEnabled(false)
                        .slackEnabled(false)
                        .deploymentNotifications(true)
                        .alertNotifications(true)
                        .billingNotifications(true)
                        .marketingNotifications(false)
                        .build());
    }

    private String replaceVariables(String template, Map<String, String> variables) {
        if (template == null || variables == null) {
            return template;
        }

        String result = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            result = result.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return result;
    }

    private NotificationDTO mapToDTO(Notification notification) {
        return NotificationDTO.builder()
                .id(notification.getId())
                .userId(notification.getUserId())
                .type(notification.getType())
                .subject(notification.getSubject())
                .body(notification.getBody())
                .recipientEmail(notification.getRecipientEmail())
                .status(notification.getStatus())
                .sentAt(notification.getSentAt())
                .createdAt(notification.getCreatedAt())
                .build();
    }

    private UserPreferenceDTO mapPreferenceToDTO(UserPreference preference) {
        return UserPreferenceDTO.builder()
                .userId(preference.getUserId())
                .emailEnabled(preference.getEmailEnabled())
                .smsEnabled(preference.getSmsEnabled())
                .slackEnabled(preference.getSlackEnabled())
                .deploymentNotifications(preference.getDeploymentNotifications())
                .alertNotifications(preference.getAlertNotifications())
                .billingNotifications(preference.getBillingNotifications())
                .marketingNotifications(preference.getMarketingNotifications())
                .build();
    }
}
