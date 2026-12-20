package pvp.geminiitems;

/** Pure, deterministic probability and max-health math rules for the Pill item. */
public final class PillRules {
    public static final double HEART_HP = 2.0D;
    public static final int ROLL_BOUND = 100;
    public static final int INSTANT_DEATH_THRESHOLD = 1; // roll == 0 -> 1%
    public static final int GAIN_HEART_END_INCLUSIVE = 50; // roll 1..50 -> 50%

    public enum Outcome {
        INSTANT_DEATH,
        GAIN_HEART,
        LOSE_HEART
    }

    private PillRules() {}

    /**
     * Maps a uniform integer roll in [0, 99] to an exact outcome:
     * 0 -> INSTANT_DEATH (1%)
     * 1..50 -> GAIN_HEART (50%)
     * 51..99 -> LOSE_HEART (49%)
     */
    public static Outcome rollOutcome(int roll0To99) {
        if (roll0To99 < 0 || roll0To99 >= ROLL_BOUND) {
            throw new IllegalArgumentException("roll0To99 must be in [0, 99], got: " + roll0To99);
        }
        if (roll0To99 < INSTANT_DEATH_THRESHOLD) {
            return Outcome.INSTANT_DEATH;
        }
        if (roll0To99 <= GAIN_HEART_END_INCLUSIVE) {
            return Outcome.GAIN_HEART;
        }
        return Outcome.LOSE_HEART;
    }

    /**
     * Replicates Minecraft's AttributeInstance.calculateValue() formula without
     * RangedAttribute's [1.0, 1024.0] clamping so zero/negative max health can be detected.
     */
    public static double computeUnclampedMaxHealth(
        double baseValue,
        double otherAdditions,
        double pillDelta,
        double multiplyBaseSum,
        double multiplyTotalProduct
    ) {
        double d0 = baseValue + otherAdditions + pillDelta;
        double d1 = d0 + d0 * multiplyBaseSum;
        return d1 * multiplyTotalProduct;
    }

    public static boolean isLethalMaxHealth(double unclampedMaxHealth) {
        return !Double.isFinite(unclampedMaxHealth) || unclampedMaxHealth <= 0.0D;
    }

    public static String formatHeartDelta(double deltaHp) {
        double hearts = deltaHp / HEART_HP;
        long rounded = Math.round(hearts);
        String sign = hearts > 0.0D ? "+" : "";
        if (Math.abs(hearts - rounded) < 1e-6D) {
            return sign + rounded;
        }
        return String.format(java.util.Locale.ROOT, "%s%.1f", sign, hearts);
    }
}
