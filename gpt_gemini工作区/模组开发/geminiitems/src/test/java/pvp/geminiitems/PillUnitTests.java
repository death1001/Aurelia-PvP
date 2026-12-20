package pvp.geminiitems;

public final class PillUnitTests {
    public static void main(String[] args) {
        testExactProbabilityDistribution();
        testOutOfRangeRollsThrow();
        testUnclampedMaxHealthAndLethalThreshold();
        testHeartDeltaFormatting();
        System.out.println("PillUnitTests: ALL PASSED");
    }

    private static void testExactProbabilityDistribution() {
        int deaths = 0;
        int gains = 0;
        int losses = 0;
        for (int roll = 0; roll < 100; roll++) {
            PillRules.Outcome outcome = PillRules.rollOutcome(roll);
            switch (outcome) {
                case INSTANT_DEATH -> deaths++;
                case GAIN_HEART -> gains++;
                case LOSE_HEART -> losses++;
            }
        }
        check(deaths == 1, "Expected 1% instant death, got " + deaths);
        check(gains == 50, "Expected 50% gain heart, got " + gains);
        check(losses == 49, "Expected 49% lose heart, got " + losses);
    }

    private static void testOutOfRangeRollsThrow() {
        expectThrows(() -> PillRules.rollOutcome(-1));
        expectThrows(() -> PillRules.rollOutcome(100));
    }

    private static void testUnclampedMaxHealthAndLethalThreshold() {
        // Vanilla 20 HP (10 hearts): losing 9 hearts leaves 1 heart (2.0 HP, alive).
        double oneHeartLeft = PillRules.computeUnclampedMaxHealth(20.0, 0.0, -18.0, 0.0, 1.0);
        check(Math.abs(oneHeartLeft - 2.0) < 1e-9, "Expected 2.0 HP left, got " + oneHeartLeft);
        check(!PillRules.isLethalMaxHealth(oneHeartLeft), "1 heart left must survive");

        // Losing 1 more heart drops unclamped max health to 0.0 -> lethal (no floor).
        double zeroHp = PillRules.computeUnclampedMaxHealth(20.0, 0.0, -20.0, 0.0, 1.0);
        check(Math.abs(zeroHp) < 1e-9, "Expected 0.0 HP, got " + zeroHp);
        check(PillRules.isLethalMaxHealth(zeroHp), "0 HP must be lethal");

        // Extra +4 HP from equipment/skills means -20 is still alive (4.0 HP), -24 is lethal.
        double withGearAlive = PillRules.computeUnclampedMaxHealth(20.0, 4.0, -20.0, 0.0, 1.0);
        check(Math.abs(withGearAlive - 4.0) < 1e-9 && !PillRules.isLethalMaxHealth(withGearAlive),
            "Should respect external +4 HP bonus");
        double withGearDead = PillRules.computeUnclampedMaxHealth(20.0, 4.0, -24.0, 0.0, 1.0);
        check(PillRules.isLethalMaxHealth(withGearDead), "Should die when total unclamped HP hits 0");

        // Multiply-base (+25%) and multiply-total (x1.1) stacking works identically to Minecraft.
        double scaled = PillRules.computeUnclampedMaxHealth(20.0, 0.0, 4.0, 0.25, 1.1);
        check(Math.abs(scaled - 33.0) < 1e-9, "Expected 33.0 scaled HP, got " + scaled);

        // Unlimited positive stacking works cleanly.
        double stacked = PillRules.computeUnclampedMaxHealth(20.0, 0.0, 60.0, 0.0, 1.0);
        check(Math.abs(stacked - 80.0) < 1e-9, "Expected 80.0 HP with +30 hearts, got " + stacked);
    }

    private static void testHeartDeltaFormatting() {
        check("+1".equals(PillRules.formatHeartDelta(2.0)), "Expected +1");
        check("-3".equals(PillRules.formatHeartDelta(-6.0)), "Expected -3");
        check("0".equals(PillRules.formatHeartDelta(0.0)), "Expected 0");
    }

    private static void expectThrows(Runnable r) {
        try {
            r.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected IllegalArgumentException");
    }

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }
}
