package pvp.starbolt;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Tuning {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue MAX_AMMO;
    public static final ForgeConfigSpec.IntValue RECHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue OVERDRIVE_RECHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue RECHARGE_DELAY_TICKS;

    public static final ForgeConfigSpec.IntValue LIGHT_FIRE_INTERVAL;
    public static final ForgeConfigSpec.DoubleValue LIGHT_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue LIGHT_SPEED;
    public static final ForgeConfigSpec.DoubleValue LIGHT_GRAVITY;
    public static final ForgeConfigSpec.DoubleValue LIGHT_HOMING_DEG;
    public static final ForgeConfigSpec.DoubleValue LIGHT_HOMING_CONE;
    public static final ForgeConfigSpec.DoubleValue LIGHT_HOMING_RANGE;
    public static final ForgeConfigSpec.IntValue HOMING_DELAY_TICKS;

    public static final ForgeConfigSpec.IntValue HEAVY_AMMO_COST;
    public static final ForgeConfigSpec.IntValue HEAVY_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue HEAVY_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue HEAVY_SPEED;
    public static final ForgeConfigSpec.DoubleValue HEAVY_GRAVITY;
    public static final ForgeConfigSpec.DoubleValue HEAVY_HOMING_DEG;
    public static final ForgeConfigSpec.DoubleValue HEAVY_HOMING_CONE;
    public static final ForgeConfigSpec.IntValue HEAVY_SHIELD_DISABLE_TICKS;

    public static final ForgeConfigSpec.IntValue SLIDE_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue SLIDE_AMMO_RESTORE;
    public static final ForgeConfigSpec.DoubleValue SLIDE_IMPULSE;

    public static final ForgeConfigSpec.IntValue TETHER_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue TETHER_DIRECT_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue TETHER_SPEED;
    public static final ForgeConfigSpec.DoubleValue TETHER_RADIUS;
    public static final ForgeConfigSpec.IntValue TETHER_DURATION_TICKS;
    public static final ForgeConfigSpec.DoubleValue TETHER_PULL_STRENGTH;

    public static final ForgeConfigSpec.IntValue OVERDRIVE_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue OVERDRIVE_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue OVERDRIVE_AMMO_RESTORE;
    public static final ForgeConfigSpec.DoubleValue OVERDRIVE_SPLASH_RADIUS;
    public static final ForgeConfigSpec.DoubleValue OVERDRIVE_SPLASH_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue OVERDRIVE_HOMING_DEG;

    static {
        var b = new ForgeConfigSpec.Builder();

        b.push("magazine");
        MAX_AMMO = b.defineInRange("maxAmmo", 6, 1, 20);
        RECHARGE_TICKS = b.defineInRange("rechargeTicks", 16, 4, 200);
        OVERDRIVE_RECHARGE_TICKS = b.defineInRange("overdriveRechargeTicks", 9, 2, 100);
        RECHARGE_DELAY_TICKS = b.defineInRange("rechargeDelayTicks", 6, 0, 60);
        b.pop();

        b.push("lightShot");
        LIGHT_FIRE_INTERVAL = b.defineInRange("fireIntervalTicks", 11, 4, 40);
        LIGHT_DAMAGE = b.defineInRange("damage", 5.0, 1.0, 40.0);
        LIGHT_SPEED = b.defineInRange("speed", 4.6, 1.5, 10.0);
        LIGHT_GRAVITY = b.defineInRange("gravity", 0.012, 0.0, 0.08);
        LIGHT_HOMING_DEG = b.defineInRange("homingMaxTurnDegPerTick", 3.2, 0.0, 15.0);
        LIGHT_HOMING_CONE = b.defineInRange("homingConeDeg", 15.0, 0.0, 45.0);
        LIGHT_HOMING_RANGE = b.defineInRange("homingRange", 24.0, 4.0, 64.0);
        HOMING_DELAY_TICKS = b.defineInRange("homingDelayTicks", 2, 0, 10);
        b.pop();

        b.push("heavyShot");
        HEAVY_AMMO_COST = b.defineInRange("ammoCost", 2, 1, 10);
        HEAVY_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 50, 10, 400);
        HEAVY_DAMAGE = b.defineInRange("damage", 9.0, 1.0, 60.0);
        HEAVY_SPEED = b.defineInRange("speed", 6.2, 2.0, 12.0);
        HEAVY_GRAVITY = b.defineInRange("gravity", 0.006, 0.0, 0.08);
        HEAVY_HOMING_DEG = b.defineInRange("homingMaxTurnDegPerTick", 1.2, 0.0, 10.0);
        HEAVY_HOMING_CONE = b.defineInRange("homingConeDeg", 8.0, 0.0, 30.0);
        HEAVY_SHIELD_DISABLE_TICKS = b.defineInRange("shieldDisableTicks", 50, 0, 200);
        b.pop();

        b.push("skillSlide");
        SLIDE_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 160, 20, 1200);
        SLIDE_AMMO_RESTORE = b.defineInRange("ammoRestore", 3, 0, 20);
        SLIDE_IMPULSE = b.defineInRange("impulse", 1.45, 0.4, 3.0);
        b.pop();

        b.push("skillTether");
        TETHER_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 220, 20, 1200);
        TETHER_DIRECT_DAMAGE = b.defineInRange("directDamage", 7.0, 0.0, 40.0);
        TETHER_SPEED = b.defineInRange("speed", 5.2, 1.5, 10.0);
        TETHER_RADIUS = b.defineInRange("radius", 4.2, 1.5, 12.0);
        TETHER_DURATION_TICKS = b.defineInRange("durationTicks", 70, 20, 300);
        TETHER_PULL_STRENGTH = b.defineInRange("pullStrength", 0.24, 0.0, 1.0);
        b.pop();

        b.push("skillOverdrive");
        OVERDRIVE_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 320, 40, 2400);
        OVERDRIVE_DURATION_TICKS = b.defineInRange("durationTicks", 90, 20, 300);
        OVERDRIVE_AMMO_RESTORE = b.defineInRange("ammoRestore", 2, 0, 20);
        OVERDRIVE_SPLASH_RADIUS = b.defineInRange("splashRadius", 2.6, 0.5, 8.0);
        OVERDRIVE_SPLASH_DAMAGE = b.defineInRange("splashDamage", 4.5, 0.5, 30.0);
        OVERDRIVE_HOMING_DEG = b.defineInRange("homingMaxTurnDegPerTick", 4.2, 0.0, 15.0);
        b.pop();

        SPEC = b.build();
    }

    private Tuning() {}
}
