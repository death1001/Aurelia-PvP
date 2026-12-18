package pvp.starbolt;

import net.minecraft.world.phys.Vec3;

/** Deterministic unit tests run automatically by `gradle check`. */
public final class StarboltUnitTests {
    public static void main(String[] args) {
        testHomingDelay();
        testHomingPreservesSpeedAndRespectsCap();
        testHomingRejectsOutsideCone();
        testSlideDirections();
        testHoldInputLifecycle();
        System.out.println("StarboltUnitTests PASSED");
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void testHomingDelay() {
        check(!HomingMath.shouldGuide(0, 2), "tick 0 should fly straight");
        check(!HomingMath.shouldGuide(1, 2), "tick 1 should fly straight");
        check(HomingMath.shouldGuide(2, 2), "tick 2 should enable soft homing");
    }

    private static void testHomingPreservesSpeedAndRespectsCap() {
        Vec3 vel = new Vec3(0, 0, 5.0);
        // Target is 10 degrees off axis in +X
        double rad10 = Math.toRadians(10.0);
        Vec3 toTarget = new Vec3(Math.sin(rad10) * 20.0, 0, Math.cos(rad10) * 20.0);

        Vec3 next = HomingMath.steerVelocity(vel, toTarget, 3.2, 15.0);
        check(Math.abs(next.length() - 5.0) < 1.0e-5, "speed magnitude must be preserved");
        double turnedDeg = Math.toDegrees(Math.acos(vel.normalize().dot(next.normalize())));
        check(Math.abs(turnedDeg - 3.2) < 1.0e-3, "turn angle must be capped at 3.2 deg, got " + turnedDeg);
        check(next.x > 0.0, "must steer toward +X");
    }

    private static void testHomingRejectsOutsideCone() {
        Vec3 vel = new Vec3(0, 0, 5.0);
        // Target is 35 degrees off axis -> outside 15 deg cone
        double rad35 = Math.toRadians(35.0);
        Vec3 toTarget = new Vec3(Math.sin(rad35) * 10.0, 0, Math.cos(rad35) * 10.0);

        Vec3 next = HomingMath.steerVelocity(vel, toTarget, 3.2, 15.0);
        check(next.distanceTo(vel) < 1.0e-9, "outside cone must not steer");
    }

    private static void testSlideDirections() {
        Vec3 lookZ = new Vec3(0, 0, 1);
        Vec3 idleBack = HomingMath.computeSlideVelocity(lookZ, 0, 0, 1.5, 0.3);
        check(idleBack.z < -1.49 && Math.abs(idleBack.x) < 1.0e-6, "no input should disengage backward");

        Vec3 strafeLeft = HomingMath.computeSlideVelocity(lookZ, 0, 1, 1.5, 0.3);
        check(strafeLeft.x > 1.49 && Math.abs(strafeLeft.z) < 1.0e-6, "left input should slide along +X when facing +Z");

        Vec3 diag = HomingMath.computeSlideVelocity(lookZ, 1, 1, 1.5, 0.2);
        double horiz = Math.hypot(diag.x, diag.z);
        check(Math.abs(horiz - 1.5) < 1.0e-5, "diagonal slide must normalize horizontal impulse");
    }

    private static void testHoldInputLifecycle() {
        HoldInput hi = new HoldInput();
        check(hi.sample(true, true, 10) == HoldInput.START_OR_REFRESH, "press should start");
        check(hi.sample(true, true, 11) == HoldInput.NONE, "tick+1 should not spam");
        check(hi.sample(true, true, 14) == HoldInput.START_OR_REFRESH, "tick+4 should refresh");
        check(hi.sample(true, false, 15) == HoldInput.STOP, "release should stop");
        check(hi.sample(true, false, 16) == HoldInput.NONE, "already stopped");
        check(hi.sample(true, true, 20) == HoldInput.START_OR_REFRESH, "re-press starts");
        check(hi.sample(false, true, 21) == HoldInput.STOP, "unequip stops immediately");
    }
}
