package pvp.crescentbow;

/** Client-side hold-to-draw state machine (keep-alive while held, immediate release packet). */
public final class HoldInput {
    public static final int NONE = 0;
    public static final int START_OR_REFRESH = 1;
    public static final int STOP = 2;
    public static final int REFRESH_TICKS = 4;

    private boolean active;
    private long lastSent = Long.MIN_VALUE / 4;

    public int sample(boolean canHold, boolean down, long tick) {
        boolean want = canHold && down;
        if (want) {
            if (!active || tick - lastSent >= REFRESH_TICKS) {
                active = true;
                lastSent = tick;
                return START_OR_REFRESH;
            }
            return NONE;
        }
        if (active) {
            active = false;
            lastSent = tick;
            return STOP;
        }
        return NONE;
    }

    public boolean isActive() {
        return active;
    }

    public void reset() {
        active = false;
        lastSent = Long.MIN_VALUE / 4;
    }
}
