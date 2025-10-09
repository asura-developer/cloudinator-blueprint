package istad.co.deliveryservice.domain.status;

public enum HookType {
    SCRIPT,         // Execute shell script
    WEBHOOK,        // HTTP webhook
    SLACK,          // Slack notification
    EMAIL           // Email notification
}