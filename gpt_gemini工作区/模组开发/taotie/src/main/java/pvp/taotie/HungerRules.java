package pvp.taotie;

import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/** Engine-independent bounds shared by both authoritative skills and their regression tests. */
final class HungerRules {
    static final double SHADOW_REACH = 16, HARVEST_RADIUS = 9;
    static final int ECHO_TICKS = 25, BUFF_TICKS = 120, PER_TARGET = 2, MAX_STOLEN = 4, MAX_POWER = 6;
    private static final int[] ANGLES = {0, -22, 22, -42, 42};
    record Offset(double x, double z) {}
    record Harvest(int removed, int power) {}
    private HungerRules() {}

    // Positive Minecraft yaw turns left from world +Z; all candidates stay in the back hemisphere.
    static Offset behind(float yaw, double radius, int candidate) {
        double angle = Math.toRadians(yaw + ANGLES[candidate]);
        return new Offset(Math.sin(angle) * radius, -Math.cos(angle) * radius);
    }
    static int candidates() { return ANGLES.length; }
    static boolean eligibleDuration(int ticks, boolean ambient) { return !ambient && ticks >= 20; }
    static boolean eligibleEffect(int ticks, boolean ambient, int amplifier, boolean isJump, boolean isResistance) {
        if (!eligibleDuration(ticks, ambient) || amplifier < 0) return false;
        if (isJump && amplifier >= 128) return false;
        if (isResistance && amplifier >= 4) return false;
        return true;
    }
    static boolean active(long now, long end) { return end > now; }
    static <T,E> Harvest harvest(List<T> nearToFar, Function<T,List<E>> eligibleStrongestFirst,
            java.util.function.BiPredicate<T,E> remove, ToIntFunction<E> amplifier) {
        int removed = 0, power = 0;
        for (T target : nearToFar) {
            int individual = 0;
            for (E effect : eligibleStrongestFirst.apply(target)) {
                if (!remove.test(target, effect)) continue;
                removed++; individual++;
                power = Math.min(MAX_POWER, power + (amplifier.applyAsInt(effect) > 0 ? 2 : 1));
                if (removed >= MAX_STOLEN) return new Harvest(removed, power);
                if (individual >= PER_TARGET) break;
            }
        }
        return new Harvest(removed, power);
    }
}
