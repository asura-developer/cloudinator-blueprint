package istad.co.deliveryservice.domain.status;

public enum StrategyType {
    ROLLING,        // Default Kubernetes rolling update
    BLUE_GREEN,     // Blue-green deployment
    CANARY,         // Canary deployment
    RECREATE        // Stop old, start new
}
