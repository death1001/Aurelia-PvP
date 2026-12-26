package pvp.zulantitan.entity;

import java.util.UUID;

/** One slot per server round. Only a new start can allocate it, never a chunk load. */
public final class TitanRound {
    public static final double X = 14334.5, Y = 68, Z = -1515.5, RADIUS = 38.5;
    private long round = Long.MIN_VALUE;
    private UUID id;
    private boolean defeated;

    public boolean begin(long serial) {
        if (serial <= round) return false;
        round = serial;
        defeated = false;
        id = UUID.randomUUID();
        return true;
    }

    public UUID id() { return id; }

    public void end() { id = null; }

    public void defeated(UUID candidate) {
        if (accepts(candidate)) defeated = true;
    }

    public boolean accepts(UUID candidate) {
        return !defeated && id != null && id.equals(candidate);
    }

    public static boolean inside(double x, double z) {
        return Math.hypot(x-X, z-Z) <= RADIUS;
    }

    // Keep all four corners of the square collision box within the circle.
    public static double scale(double x, double z, double width) {
        double distance = Math.hypot(x-X, z-Z);
        double limit = RADIUS - width / Math.sqrt(2) - 0.01;
        return distance <= limit ? 1 : limit / distance;
    }
}
