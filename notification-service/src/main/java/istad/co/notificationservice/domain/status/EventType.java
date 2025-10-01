package istad.co.notificationservice.domain.status;

public enum EventType {
    // User events
    USER_REGISTERED,
    USER_VERIFIED,
    PASSWORD_RESET,

    // Deployment events
    DEPLOYMENT_STARTED,
    DEPLOYMENT_COMPLETED,
    DEPLOYMENT_FAILED,
    DEPLOYMENT_ROLLBACK,

    // Subscription events
    SUBSCRIPTION_CREATED,
    SUBSCRIPTION_UPGRADED,
    SUBSCRIPTION_CANCELLED,
    SUBSCRIPTION_RENEWED,

    // Billing events
    INVOICE_GENERATED,
    PAYMENT_SUCCESSFUL,
    PAYMENT_FAILED,

    // Alert events
    ALERT_TRIGGERED,
    QUOTA_EXCEEDED,

    // Project events
    PROJECT_CREATED,
    PROJECT_DELETED
}
