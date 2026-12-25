package pvp.flashbang;

/**
 * Pure math helpers for bounce physics, gaze/distance flash intensity, and overlay alpha curve.
 * Kept Minecraft-independent for straightforward unit testing.
 */
public final class FlashbangMath {
    /** cos(60 deg) = 0.5 -> full flash within 60 degrees of center gaze. */
    public static final double FULL_GAZE_COS = 0.5;
    /** cos(95 deg) ~= -0.0871557 -> facing away (>95 deg) dodges the flash. */
    public static final double DODGE_GAZE_COS = -0.08715574274765817;

    private FlashbangMath() {}

    /**
     * Reflects velocity against a unit surface normal with restitution (normal) and friction (tangent).
     */
    public static double[] computeBounceVelocity(
            double vx, double vy, double vz,
            double nx, double ny, double nz,
            double restitution, double friction
    ) {
        double dot = vx * nx + vy * ny + vz * nz;
        if (dot >= 0.0) {
            return new double[]{vx, vy, vz};
        }
        double vnx = dot * nx;
        double vny = dot * ny;
        double vnz = dot * nz;

        double vtx = vx - vnx;
        double vty = vy - vny;
        double vtz = vz - vnz;

        return new double[]{
                vtx * friction - vnx * restitution,
                vty * friction - vny * restitution,
                vtz * friction - vnz * restitution
        };
    }

    /**
     * Computes flash intensity in [0.0, 1.0].
     * Returns 0.0 if out of range or player is facing away (> 95 degrees).
     */
    public static double computeFlashIntensity(double distance, double maxRadius, double lookCosine) {
        if (maxRadius <= 0.0 || distance > maxRadius) {
            return 0.0;
        }
        if (lookCosine < DODGE_GAZE_COS) {
            return 0.0;
        }

        double angleFactor;
        if (lookCosine >= FULL_GAZE_COS) {
            angleFactor = 1.0;
        } else {
            double t = (lookCosine - DODGE_GAZE_COS) / (FULL_GAZE_COS - DODGE_GAZE_COS);
            angleFactor = 0.35 + 0.65 * clamp01(t);
        }

        double halfRadius = maxRadius * 0.5;
        double distFactor;
        if (distance <= halfRadius) {
            distFactor = 1.0;
        } else {
            double t = (distance - halfRadius) / halfRadius;
            distFactor = 1.0 - 0.35 * clamp01(t);
        }

        return clamp01(angleFactor * distFactor);
    }

    /**
     * Computes fullscreen overlay alpha in [0.0, maxAlpha].
     * Holds at maxAlpha for holdTicks, then smoothly eases out to 0.0.
     */
    public static float computeOverlayAlpha(float elapsedTicks, float totalTicks, float holdTicks, float maxAlpha) {
        if (totalTicks <= 0.0F || elapsedTicks >= totalTicks || maxAlpha <= 0.0F) {
            return 0.0F;
        }
        if (elapsedTicks <= 0.0F || elapsedTicks <= holdTicks) {
            return maxAlpha;
        }
        float fadeDuration = Math.max(1.0F, totalTicks - holdTicks);
        float progress = (elapsedTicks - holdTicks) / fadeDuration;
        float remaining = (float) clamp01(1.0 - progress);
        return maxAlpha * (float) Math.pow(remaining, 1.8);
    }

    public static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
