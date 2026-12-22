package pvp.crescentbow;

import net.minecraft.world.phys.Vec3;

/** Deterministic steering, reflection, spread, and aerial leap geometry helpers. */
public final class HomingMath {
    private HomingMath() {}

    public static boolean shouldGuide(int ageTicks, int delayTicks) {
        return ageTicks >= Math.max(0, delayTicks);
    }

    /** Softly steers velocity toward target without changing speed magnitude. */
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

    /** Reflects incoming velocity vector across a unit surface normal. */
    public static Vec3 reflect(Vec3 vel, Vec3 normal) {
        if (vel == null || normal == null || normal.lengthSqr() < 1.0e-6) {
            return vel;
        }
        Vec3 n = normal.normalize();
        double dot = vel.dot(n);
        return vel.subtract(n.scale(2.0 * dot));
    }

    /** Rotates a direction vector horizontally around the Y axis by angleDeg. */
    public static Vec3 rotateYaw(Vec3 dir, double angleDeg) {
        double rad = Math.toRadians(angleDeg);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return new Vec3(dir.x * cos - dir.z * sin, dir.y, dir.x * sin + dir.z * cos).normalize();
    }

    /** Computes directional aerial leap velocity; defaults to backward disengage when no WASD pressed. */
    public static Vec3 computeLeapVelocity(Vec3 lookVec, int moveForward, int moveStrafe, double impulse, double lift) {
        Vec3 fwd = new Vec3(lookVec.x, 0.0, lookVec.z);
        double len = fwd.length();
        fwd = len < 1.0e-5 ? new Vec3(0.0, 0.0, 1.0) : fwd.scale(1.0 / len);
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
