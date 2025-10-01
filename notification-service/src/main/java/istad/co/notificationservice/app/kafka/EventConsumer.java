package istad.co.notificationservice.app.kafka;

import istad.co.notificationservice.app.notification.service.NotificationService;
import istad.co.notificationservice.domain.status.EventType;
import istad.co.notificationservice.event.DeploymentEvent;
import istad.co.notificationservice.event.SubscriptionEvent;
import istad.co.notificationservice.event.UserEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class EventConsumer {

    private final NotificationService notificationService;

    @KafkaListener(topics = "deployment-events", groupId = "notification-service")
    public void consumeDeploymentEvent(DeploymentEvent event) {
        log.info("Received deployment event: {}", event.getEventType());

        try {
            EventType eventType = mapDeploymentEventType(event.getEventType());
            if (eventType == null) {
                return;
            }

            Map<String, String> variables = new HashMap<>();
            variables.put("deploymentId", String.valueOf(event.getDeploymentId()));
            variables.put("projectId", String.valueOf(event.getProjectId()));
            variables.put("status", event.getStatus());
            variables.put("commitSha", event.getCommitSha());

            // Get user email from user service (simplified here)
            String userEmail = "user@example.com"; // Fetch from user service

            notificationService.sendEventNotification(
                    eventType,
                    event.getUserId(),
                    userEmail,
                    variables
            );

        } catch (Exception e) {
            log.error("Error processing deployment event", e);
        }
    }

    @KafkaListener(topics = "subscription-events", groupId = "notification-service")
    public void consumeSubscriptionEvent(SubscriptionEvent event) {
        log.info("Received subscription event: {}", event.getEventType());

        try {
            EventType eventType = mapSubscriptionEventType(event.getEventType());
            if (eventType == null) {
                return;
            }

            Map<String, String> variables = new HashMap<>();
            variables.put("subscriptionId", String.valueOf(event.getSubscriptionId()));
            variables.put("status", event.getStatus());

            String userEmail = "user@example.com"; // Fetch from user service

            notificationService.sendEventNotification(
                    eventType,
                    event.getUserId(),
                    userEmail,
                    variables
            );

        } catch (Exception e) {
            log.error("Error processing subscription event", e);
        }
    }

    @KafkaListener(topics = "user-events", groupId = "notification-service")
    public void consumeUserEvent(UserEvent event) {
        log.info("Received user event: {}", event.getEventType());

        try {
            EventType eventType = mapUserEventType(event.getEventType());
            if (eventType == null) {
                return;
            }

            Map<String, String> variables = new HashMap<>();
            variables.put("userId", String.valueOf(event.getUserId()));
            variables.put("email", event.getEmail());

            notificationService.sendEventNotification(
                    eventType,
                    event.getUserId(),
                    event.getEmail(),
                    variables
            );

        } catch (Exception e) {
            log.error("Error processing user event", e);
        }
    }

    private EventType mapDeploymentEventType(String eventType) {
        return switch (eventType) {
            case "deployment.started" -> EventType.DEPLOYMENT_STARTED;
            case "deployment.completed" -> EventType.DEPLOYMENT_COMPLETED;
            case "deployment.failed" -> EventType.DEPLOYMENT_FAILED;
            case "deployment.rollback.triggered" -> EventType.DEPLOYMENT_ROLLBACK;
            default -> null;
        };
    }

    private EventType mapSubscriptionEventType(String eventType) {
        return switch (eventType) {
            case "subscription.created" -> EventType.SUBSCRIPTION_CREATED;
            case "subscription.upgraded" -> EventType.SUBSCRIPTION_UPGRADED;
            case "subscription.cancelled" -> EventType.SUBSCRIPTION_CANCELLED;
            case "subscription.renewed" -> EventType.SUBSCRIPTION_RENEWED;
            default -> null;
        };
    }

    private EventType mapUserEventType(String eventType) {
        return switch (eventType) {
            case "user.registered" -> EventType.USER_REGISTERED;
            case "user.verified" -> EventType.USER_VERIFIED;
            default -> null;
        };
    }
}

