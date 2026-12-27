package vn.graphplatform.graphdata.model;

/** Chiều của cạnh khi nhìn từ một đỉnh. */
public enum Direction {
    OUT,
    IN,
    BOTH;

    /** Chiều khi nhìn từ đầu kia. */
    public Direction opposite() {
        return switch (this) {
            case OUT -> IN;
            case IN -> OUT;
            case BOTH -> BOTH;
        };
    }
}
