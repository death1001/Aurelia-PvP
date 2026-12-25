package pvp.flashbang;

public final class FlashbangUnitTests {
    public static void main(String[] args) {
        testBounce();
        testGazeAndDistance();
        testAlphaCurve();
        testFlashMerge();
        System.out.println("FlashbangUnitTests PASSED");
    }

    private static void testBounce() {
        double[] b = FlashbangMath.computeBounceVelocity(1.0, -2.0, 0.0, 0.0, 1.0, 0.0, 0.45, 0.78);
        assertNear(b[0], 0.78, 1e-6, "tangent x friction");
        assertNear(b[1], 0.90, 1e-6, "normal y restitution");
        assertNear(b[2], 0.0, 1e-6, "tangent z");

        // Moving away from wall should not flip velocity.
        double[] away = FlashbangMath.computeBounceVelocity(0.0, 1.0, 0.0, 0.0, 1.0, 0.0, 0.45, 0.78);
        assertNear(away[1], 1.0, 1e-6, "moving away untouched");
    }

    private static void testGazeAndDistance() {
        // Direct gaze within 16 blocks -> 1.0
        assertNear(FlashbangMath.computeFlashIntensity(10.0, 32.0, 1.0), 1.0, 1e-6, "direct close");
        // Direct gaze at 32 blocks -> 0.65
        assertNear(FlashbangMath.computeFlashIntensity(32.0, 32.0, 1.0), 0.65, 1e-6, "direct far");
        // Beyond 32 blocks -> 0.0
        assertNear(FlashbangMath.computeFlashIntensity(32.5, 32.0, 1.0), 0.0, 1e-6, "out of range");
        // Facing away (120 deg -> cos = -0.5) -> 0.0
        assertNear(FlashbangMath.computeFlashIntensity(5.0, 32.0, -0.5), 0.0, 1e-6, "dodged facing away");
        // Side glance (75 deg -> cos ~= 0.2588) -> between 0.35 and 1.0
        double side = FlashbangMath.computeFlashIntensity(10.0, 32.0, Math.cos(Math.toRadians(75.0)));
        if (side <= 0.35 || side >= 1.0) {
            throw new AssertionError("Expected partial side flash, got " + side);
        }
    }

    private static void testAlphaCurve() {
        assertNear(FlashbangMath.computeOverlayAlpha(0.0F, 80.0F, 36.0F, 1.0F), 1.0, 1e-5, "start hold");
        assertNear(FlashbangMath.computeOverlayAlpha(36.0F, 80.0F, 36.0F, 1.0F), 1.0, 1e-5, "end hold");
        float mid = FlashbangMath.computeOverlayAlpha(58.0F, 80.0F, 36.0F, 1.0F);
        if (mid <= 0.0F || mid >= 1.0F) {
            throw new AssertionError("Expected smooth mid fade, got " + mid);
        }
        assertNear(FlashbangMath.computeOverlayAlpha(80.0F, 80.0F, 36.0F, 1.0F), 0.0, 1e-5, "ended");
    }

    private static void testFlashMerge() {
        // Weak short flash cannot shorten or weaken an active full flash.
        int[] weakIgnored = FlashbangMath.mergeFlash(true, 10, 80, 36, 1.0F, 30, 12, 0.65F);
        if (weakIgnored != null) {
            throw new AssertionError("Expected weak secondary flash to be ignored");
        }
        // Longer secondary flash keeps peak alpha and at least the remaining hold/duration.
        int[] merged = FlashbangMath.mergeFlash(true, 10, 80, 36, 1.0F, 75, 20, 0.70F);
        if (merged == null || merged[0] != 75 || merged[1] != 26 || merged[2] != 10000) {
            throw new AssertionError("Unexpected merged flash values");
        }
        // Fresh flash when inactive works normally.
        int[] fresh = FlashbangMath.mergeFlash(false, 0, 0, 0, 0.0F, 50, 22, 0.85F);
        if (fresh == null || fresh[0] != 50 || fresh[1] != 22 || fresh[2] != 8500) {
            throw new AssertionError("Unexpected fresh flash values");
        }
    }

    private static void assertNear(double actual, double expected, double eps, String msg) {
        if (Math.abs(actual - expected) > eps) {
            throw new AssertionError(msg + ": expected " + expected + ", got " + actual);
        }
    }
}
