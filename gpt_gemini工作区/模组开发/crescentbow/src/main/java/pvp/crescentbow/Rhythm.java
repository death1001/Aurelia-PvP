package pvp.crescentbow;

public record Rhythm(int full, int start, int end, int max) {
    public Rhythm {
        max = Math.max(1, max);
        end = Math.max(1, Math.min(end, max));
        start = Math.max(1, Math.min(start, end));
        full = Math.max(1, Math.min(full, start));
    }

    public int phase(int ticks, boolean hover) {
        if ((ticks >= start && ticks <= end) || (hover && ticks >= full)) return 3;
        if (ticks > end) return 4;
        return ticks * 2 < start ? 1 : 2;
    }
}
