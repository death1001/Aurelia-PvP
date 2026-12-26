package pvp.crescentbow;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Tuning {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue DRAW_FULL_TICKS;
    public static final ForgeConfigSpec.IntValue DRAW_PERFECT_START;
    public static final ForgeConfigSpec.IntValue DRAW_PERFECT_END;
    public static final ForgeConfigSpec.IntValue DRAW_MAX_TICKS;
    public static final ForgeConfigSpec.IntValue HOMING_DELAY_TICKS;

    public static final ForgeConfigSpec.DoubleValue QUICK_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue QUICK_SPEED;
    public static final ForgeConfigSpec.DoubleValue QUICK_GRAVITY;
    public static final ForgeConfigSpec.DoubleValue QUICK_HOMING_DEG;
    public static final ForgeConfigSpec.DoubleValue QUICK_HOMING_CONE;
    public static final ForgeConfigSpec.DoubleValue QUICK_HOMING_RANGE;

    public static final ForgeConfigSpec.DoubleValue FULL_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue FULL_SPEED;
    public static final ForgeConfigSpec.DoubleValue FULL_GRAVITY;
    public static final ForgeConfigSpec.DoubleValue FULL_HOMING_DEG;
    public static final ForgeConfigSpec.DoubleValue FULL_HOMING_CONE;
    public static final ForgeConfigSpec.DoubleValue FULL_HOMING_RANGE;

    public static final ForgeConfigSpec.DoubleValue PERFECT_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue PERFECT_SPEED;
    public static final ForgeConfigSpec.DoubleValue PERFECT_GRAVITY;
    public static final ForgeConfigSpec.DoubleValue PERFECT_HOMING_DEG;
    public static final ForgeConfigSpec.DoubleValue PERFECT_HOMING_CONE;
    public static final ForgeConfigSpec.DoubleValue PERFECT_HOMING_RANGE;
    public static final ForgeConfigSpec.IntValue PERFECT_SHIELD_DISABLE_TICKS;

    public static final ForgeConfigSpec.IntValue FAN_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue FAN_COUNT;
    public static final ForgeConfigSpec.DoubleValue FAN_SPREAD_DEG;
    public static final ForgeConfigSpec.DoubleValue FAN_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue FAN_SPEED;
    public static final ForgeConfigSpec.DoubleValue FAN_GRAVITY;
    public static final ForgeConfigSpec.DoubleValue FAN_HOMING_DEG;
    public static final ForgeConfigSpec.DoubleValue FAN_HOMING_CONE;
    public static final ForgeConfigSpec.DoubleValue FAN_HOMING_RANGE;
    public static final ForgeConfigSpec.DoubleValue FAN_KNOCKBACK;

    public static final ForgeConfigSpec.IntValue LEAP_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue LEAP_IMPULSE;
    public static final ForgeConfigSpec.DoubleValue LEAP_LIFT;
    public static final ForgeConfigSpec.IntValue LEAP_HOVER_TICKS;
    public static final ForgeConfigSpec.IntValue LEAP_FALL_IMMUNE_TICKS;

    public static final ForgeConfigSpec.IntValue RICOCHET_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue RICOCHET_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue RICOCHET_BOUNCE_DAMAGE_BONUS;
    public static final ForgeConfigSpec.IntValue RICOCHET_MAX_BOUNCES;
    public static final ForgeConfigSpec.DoubleValue RICOCHET_SPEED;
    public static final ForgeConfigSpec.DoubleValue RICOCHET_GRAVITY;
    public static final ForgeConfigSpec.DoubleValue RICOCHET_HOMING_DEG;
    public static final ForgeConfigSpec.DoubleValue RICOCHET_BOUNCE_HOMING_DEG;
    public static final ForgeConfigSpec.DoubleValue RICOCHET_HOMING_CONE;
    public static final ForgeConfigSpec.DoubleValue RICOCHET_BOUNCE_HOMING_CONE;
    public static final ForgeConfigSpec.DoubleValue RICOCHET_HOMING_RANGE;

    public static final ForgeConfigSpec.IntValue STARFALL_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue STARFALL_CAST_RANGE;
    public static final ForgeConfigSpec.DoubleValue STARFALL_RADIUS;
    public static final ForgeConfigSpec.IntValue STARFALL_WARNING_TICKS;
    public static final ForgeConfigSpec.IntValue STARFALL_WAVES;
    public static final ForgeConfigSpec.IntValue STARFALL_WAVE_INTERVAL;
    public static final ForgeConfigSpec.IntValue STARFALL_ARROWS_PER_WAVE;
    public static final ForgeConfigSpec.DoubleValue STARFALL_ARROW_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue STARFALL_ARROW_SPEED;
    public static final ForgeConfigSpec.DoubleValue STARFALL_HOMING_DEG;
    public static final ForgeConfigSpec.DoubleValue STARFALL_HOMING_CONE;

    static {
        var b = new ForgeConfigSpec.Builder();

        b.push("rhythmDraw");
        DRAW_FULL_TICKS = b.defineInRange("fullDrawTicks", 10, 4, 40);
        DRAW_PERFECT_START = b.defineInRange("perfectWindowStartTicks", 14, 6, 50);
        DRAW_PERFECT_END = b.defineInRange("perfectWindowEndTicks", 22, 10, 60);
        DRAW_MAX_TICKS = b.defineInRange("maxDrawTicks", 28, 12, 80);
        HOMING_DELAY_TICKS = b.defineInRange("homingDelayTicks", 1, 0, 10);
        b.pop();

        b.push("quickShot");
        QUICK_DAMAGE = b.defineInRange("damage", 5.0, 1.0, 40.0);
        QUICK_SPEED = b.defineInRange("speed", 5.2, 2.0, 12.0);
        QUICK_GRAVITY = b.defineInRange("gravity", 0.010, 0.0, 0.08);
        QUICK_HOMING_DEG = b.defineInRange("homingMaxTurnDegPerTick", 3.6, 0.0, 15.0);
        QUICK_HOMING_CONE = b.defineInRange("homingConeDeg", 16.0, 0.0, 45.0);
        QUICK_HOMING_RANGE = b.defineInRange("homingRange", 32.0, 4.0, 80.0);
        b.pop();

        b.push("fullShot");
        FULL_DAMAGE = b.defineInRange("damage", 9.0, 1.0, 50.0);
        FULL_SPEED = b.defineInRange("speed", 6.6, 2.0, 14.0);
        FULL_GRAVITY = b.defineInRange("gravity", 0.007, 0.0, 0.08);
        FULL_HOMING_DEG = b.defineInRange("homingMaxTurnDegPerTick", 3.2, 0.0, 15.0);
        FULL_HOMING_CONE = b.defineInRange("homingConeDeg", 15.0, 0.0, 45.0);
        FULL_HOMING_RANGE = b.defineInRange("homingRange", 44.0, 4.0, 96.0);
        b.pop();

        b.push("perfectShot");
        PERFECT_DAMAGE = b.defineInRange("damage", 13.0, 1.0, 60.0);
        PERFECT_SPEED = b.defineInRange("speed", 7.8, 3.0, 16.0);
        PERFECT_GRAVITY = b.defineInRange("gravity", 0.004, 0.0, 0.08);
        PERFECT_HOMING_DEG = b.defineInRange("homingMaxTurnDegPerTick", 4.2, 0.0, 15.0);
        PERFECT_HOMING_CONE = b.defineInRange("homingConeDeg", 18.0, 0.0, 45.0);
        PERFECT_HOMING_RANGE = b.defineInRange("homingRange", 56.0, 8.0, 112.0);
        PERFECT_SHIELD_DISABLE_TICKS = b.defineInRange("shieldDisableTicks", 50, 0, 200);
        b.pop();

        b.push("fanShot");
        FAN_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 50, 10, 400);
        FAN_COUNT = b.defineInRange("arrowCount", 3, 1, 7);
        FAN_SPREAD_DEG = b.defineInRange("spreadDeg", 6.0, 1.0, 25.0);
        FAN_DAMAGE = b.defineInRange("damage", 4.0, 1.0, 30.0);
        FAN_SPEED = b.defineInRange("speed", 5.4, 2.0, 12.0);
        FAN_GRAVITY = b.defineInRange("gravity", 0.010, 0.0, 0.08);
        FAN_HOMING_DEG = b.defineInRange("homingMaxTurnDegPerTick", 3.8, 0.0, 15.0);
        FAN_HOMING_CONE = b.defineInRange("homingConeDeg", 18.0, 0.0, 45.0);
        FAN_HOMING_RANGE = b.defineInRange("homingRange", 24.0, 4.0, 64.0);
        FAN_KNOCKBACK = b.defineInRange("knockback", 0.65, 0.0, 2.5);
        b.pop();

        b.push("skillLeap");
        LEAP_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 180, 20, 1200);
        LEAP_IMPULSE = b.defineInRange("impulse", 1.25, 0.3, 3.0);
        LEAP_LIFT = b.defineInRange("lift", 0.72, 0.2, 2.0);
        LEAP_HOVER_TICKS = b.defineInRange("hoverTicks", 30, 5, 120);
        LEAP_FALL_IMMUNE_TICKS = b.defineInRange("fallImmuneTicks", 50, 10, 200);
        b.pop();

        b.push("skillRicochet");
        RICOCHET_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 200, 20, 1200);
        RICOCHET_DAMAGE = b.defineInRange("damage", 9.5, 1.0, 50.0);
        RICOCHET_BOUNCE_DAMAGE_BONUS = b.defineInRange("bounceDamageBonus", 2.0, 0.0, 20.0);
        RICOCHET_MAX_BOUNCES = b.defineInRange("maxBounces", 2, 1, 5);
        RICOCHET_SPEED = b.defineInRange("speed", 6.8, 2.0, 14.0);
        RICOCHET_GRAVITY = b.defineInRange("gravity", 0.006, 0.0, 0.08);
        RICOCHET_HOMING_DEG = b.defineInRange("homingMaxTurnDegPerTick", 3.8, 0.0, 15.0);
        RICOCHET_BOUNCE_HOMING_DEG = b.defineInRange("bounceHomingMaxTurnDegPerTick", 5.5, 0.0, 20.0);
        RICOCHET_HOMING_CONE = b.defineInRange("homingConeDeg", 16.0, 0.0, 45.0);
        RICOCHET_BOUNCE_HOMING_CONE = b.defineInRange("bounceHomingConeDeg", 28.0, 0.0, 60.0);
        RICOCHET_HOMING_RANGE = b.defineInRange("homingRange", 42.0, 4.0, 96.0);
        b.pop();

        b.push("skillStarfall");
        STARFALL_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 360, 40, 2400);
        STARFALL_CAST_RANGE = b.defineInRange("castRange", 56.0, 12.0, 120.0);
        STARFALL_RADIUS = b.defineInRange("radius", 11.0, 2.0, 14.0);
        STARFALL_WARNING_TICKS = b.defineInRange("warningTicks", 10, 0, 60);
        STARFALL_WAVES = b.defineInRange("waves", 5, 1, 12);
        STARFALL_WAVE_INTERVAL = b.defineInRange("waveIntervalTicks", 6, 2, 40);
        STARFALL_ARROWS_PER_WAVE = b.defineInRange("arrowsPerWave", 5, 1, 12);
        STARFALL_ARROW_DAMAGE = b.defineInRange("arrowDamage", 6.5, 1.0, 40.0);
        STARFALL_ARROW_SPEED = b.defineInRange("arrowSpeed", 4.8, 1.5, 10.0);
        STARFALL_HOMING_DEG = b.defineInRange("homingMaxTurnDegPerTick", 5.0, 0.0, 20.0);
        STARFALL_HOMING_CONE = b.defineInRange("homingConeDeg", 26.0, 0.0, 60.0);
        b.pop();

        SPEC = b.build();
    }

    private Tuning() {}
}
