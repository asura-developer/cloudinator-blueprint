package istad.co.deliveryservice.domain.status;

public enum DeploymentStatus {
    PENDING,
    QUEUED,
    BUILDING,
    DEPLOYING,
    READY,
    ERROR,
    CANCELLED
}
