package pvp.flashbang;

public final class FlashbangUnitTests {
    public static void main(String[] args) {
        testBounce();
        testGazeAndDistance();
        testAlphaCurve();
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

    private static void assertNear(double actual, double expected, double eps, String msg) {
        if (Math.abs(actual - expected) > eps) {
            throw new AssertionError(msg + ": expected " + expected + ", got " + actual);
        }
    }
}
