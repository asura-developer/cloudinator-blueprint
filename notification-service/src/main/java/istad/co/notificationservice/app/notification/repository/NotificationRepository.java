package istad.co.notificationservice.app.notification.repository;

import istad.co.notificationservice.domain.Notification;
import istad.co.notificationservice.domain.status.NotificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<Notification> findByStatusAndRetryCountLessThan(
            NotificationStatus status,
            Integer maxRetries
    );

    List<Notification> findByStatusAndCreatedAtBefore(
            NotificationStatus status,
            LocalDateTime before
    );

    Long countByUserIdAndStatus(Long userId, NotificationStatus status);
}

