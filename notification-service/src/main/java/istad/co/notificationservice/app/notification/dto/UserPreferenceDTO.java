package istad.co.notificationservice.app.notification.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserPreferenceDTO {
    private Long userId;
    private Boolean emailEnabled;
    private Boolean smsEnabled;
    private Boolean slackEnabled;
    private Boolean deploymentNotifications;
    private Boolean alertNotifications;
    private Boolean billingNotifications;
    private Boolean marketingNotifications;
}

