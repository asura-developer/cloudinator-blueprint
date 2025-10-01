package istad.co.notificationservice.app.notification.controller;

import istad.co.notificationservice.app.notification.dto.NotificationDTO;
import istad.co.notificationservice.app.notification.dto.SendNotificationRequest;
import istad.co.notificationservice.app.notification.dto.UpdatePreferenceRequest;
import istad.co.notificationservice.app.notification.dto.UserPreferenceDTO;
import istad.co.notificationservice.app.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @PostMapping
    public ResponseEntity<NotificationDTO> sendNotification(@RequestBody SendNotificationRequest request) {
        NotificationDTO notification = notificationService.sendNotification(request);
        return ResponseEntity.ok(notification);
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<Page<NotificationDTO>> getUserNotifications(
            @PathVariable Long userId,
            Pageable pageable) {
        Page<NotificationDTO> notifications = notificationService.getUserNotifications(userId, pageable);
        return ResponseEntity.ok(notifications);
    }

    @GetMapping("/preferences/{userId}")
    public ResponseEntity<UserPreferenceDTO> getUserPreferences(@PathVariable Long userId) {
        UserPreferenceDTO preferences = notificationService.getUserPreferencesDTO(userId);
        return ResponseEntity.ok(preferences);
    }

    @PutMapping("/preferences/{userId}")
    public ResponseEntity<UserPreferenceDTO> updatePreferences(
            @PathVariable Long userId,
            @RequestBody UpdatePreferenceRequest request) {
        UserPreferenceDTO preferences = notificationService.updateUserPreferences(userId, request);
        return ResponseEntity.ok(preferences);
    }
}

