package model;

/**
 * Lifecycle statuses for a cafe order on the barista order board.
 */
public enum OrderStatus {
    QUEUED,
    BREWING,
    READY,
    CANCELLED;

    public static OrderStatus fromString(String value) {
        if (value == null) {
            return QUEUED;
        }
        return OrderStatus.valueOf(value.trim().toUpperCase());
    }
}
