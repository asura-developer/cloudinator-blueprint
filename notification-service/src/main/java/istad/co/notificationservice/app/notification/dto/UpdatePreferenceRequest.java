package istad.co.notificationservice.app.notification.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePreferenceRequest {
    private Boolean emailEnabled;
    private Boolean smsEnabled;
    private Boolean slackEnabled;
    private Boolean deploymentNotifications;
    private Boolean alertNotifications;
    private Boolean billingNotifications;
    private Boolean marketingNotifications;
}
