package pvp.starbolt;

import net.minecraft.world.phys.Vec3;

/** Pure deterministic geometry/steering helpers for Starbolt bolts and tactical slide. */
public final class HomingMath {
    private HomingMath() {}

    public static boolean shouldGuide(int ageTicks, int delayTicks) {
        return ageTicks >= Math.max(0, delayTicks);
    }

    /**
     * Softly steers {@code currentVel} toward {@code toTarget} without changing speed magnitude.
     * Returns {@code currentVel} unchanged if outside {@code maxConeDeg} or degenerate.
     */
    public static Vec3 steerVelocity(Vec3 currentVel, Vec3 toTarget, double maxTurnDeg, double maxConeDeg) {
        if (currentVel == null || toTarget == null || maxTurnDeg <= 0.0 || maxConeDeg <= 0.0) {
            return currentVel;
        }
        double speed = currentVel.length();
        double dist = toTarget.length();
        if (!(speed > 1.0e-6) || !(dist > 1.0e-6) || !Double.isFinite(speed) || !Double.isFinite(dist)) {
            return currentVel;
        }
        Vec3 curDir = currentVel.scale(1.0 / speed);
        Vec3 targetDir = toTarget.scale(1.0 / dist);

        double dot = Math.max(-1.0, Math.min(1.0, curDir.dot(targetDir)));
        double angleRad = Math.acos(dot);
        double maxConeRad = Math.toRadians(maxConeDeg);
        if (angleRad > maxConeRad || angleRad < 1.0e-6) {
            return currentVel;
        }

        double stepRad = Math.min(angleRad, Math.toRadians(maxTurnDeg));
        double sinAngle = Math.sin(angleRad);
        if (sinAngle < 1.0e-6) {
            return targetDir.scale(speed);
        }

        double w0 = Math.sin(angleRad - stepRad) / sinAngle;
        double w1 = Math.sin(stepRad) / sinAngle;
        Vec3 steered = curDir.scale(w0).add(targetDir.scale(w1));
        double steeredLen = steered.length();
        if (!(steeredLen > 1.0e-6)) {
            return currentVel;
        }
        return steered.scale(speed / steeredLen);
    }

    /**
     * Computes tactical slide velocity from horizontal look direction and player WASD intent.
     * When no directional key is held, defaults to a quick backward disengage.
     */
    public static Vec3 computeSlideVelocity(Vec3 lookVec, int moveForward, int moveStrafe, double impulse, double lift) {
        Vec3 fwd = new Vec3(lookVec.x, 0.0, lookVec.z);
        double len = fwd.length();
        if (len < 1.0e-5) {
            fwd = new Vec3(0.0, 0.0, 1.0);
        } else {
            fwd = fwd.scale(1.0 / len);
        }
        // Left vector in Minecraft XZ plane: rotate forward -90 deg around +Y -> (fwd.z, 0, -fwd.x)
        Vec3 left = new Vec3(fwd.z, 0.0, -fwd.x);

        Vec3 dir;
        if (moveForward == 0 && moveStrafe == 0) {
            dir = fwd.scale(-1.0);
        } else {
            dir = fwd.scale(moveForward).add(left.scale(moveStrafe));
            double dLen = dir.length();
            dir = dLen > 1.0e-5 ? dir.scale(1.0 / dLen) : fwd.scale(-1.0);
        }
        return new Vec3(dir.x * impulse, lift, dir.z * impulse);
    }
}
