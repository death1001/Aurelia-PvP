package pvp.whitenight.entity;

import java.util.UUID;

/** One slot per server round. Only a new start can allocate it, never a chunk load. */
public final class KnightRound {
    public static final double X = 14861.5, Y = 177, Z = -3147.5;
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
}
