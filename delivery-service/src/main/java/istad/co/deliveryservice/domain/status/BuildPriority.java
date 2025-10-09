package istad.co.deliveryservice.domain.status;

public enum BuildPriority {
    LOW(1),
    NORMAL(2),
    HIGH(3),
    URGENT(4);

    private final int level;

    BuildPriority(int level) {
        this.level = level;
    }

    public int getLevel() {
        return level;
    }
}
