package istad.co.notificationservice.app.notification.repository;
import istad.co.notificationservice.domain.NotificationTemplate;
import istad.co.notificationservice.domain.status.EventType;
import istad.co.notificationservice.domain.status.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, Long> {

    Optional<NotificationTemplate> findByEventTypeAndNotificationTypeAndIsActiveTrue(
            EventType eventType,
            NotificationType notificationType
    );
}

