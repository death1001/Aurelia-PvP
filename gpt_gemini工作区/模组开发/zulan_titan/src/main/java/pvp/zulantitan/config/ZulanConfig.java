package pvp.zulantitan.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 祖蓝泰坦全套可调战斗与表现配置（默认面向 Aurelia-PvP 整合包中高战力环境）。
 */
public final class ZulanConfig {
    public static final ForgeConfigSpec SPEC;

    // 基础属性与仇恨
    public static final ForgeConfigSpec.DoubleValue MAX_HEALTH;
    public static final ForgeConfigSpec.DoubleValue ARMOR;
    public static final ForgeConfigSpec.DoubleValue ARMOR_TOUGHNESS;
    public static final ForgeConfigSpec.DoubleValue KNOCKBACK_RESISTANCE;
    public static final ForgeConfigSpec.DoubleValue WALK_SPEED;
    public static final ForgeConfigSpec.DoubleValue RUN_SPEED;
    public static final ForgeConfigSpec.DoubleValue AGGRO_RANGE;
    public static final ForgeConfigSpec.DoubleValue LEASH_RANGE;
    public static final ForgeConfigSpec.IntValue DEAGGRO_TIMEOUT_TICKS;
    public static final ForgeConfigSpec.DoubleValue OUT_OF_COMBAT_HEAL_PER_SECOND;

    // 普通近战
    public static final ForgeConfigSpec.DoubleValue MELEE_DAMAGE;
    public static final ForgeConfigSpec.IntValue MELEE_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue MELEE_REACH;

    // 技能 01：破阵冲锋
    public static final ForgeConfigSpec.DoubleValue CHARGE_DASH_DAMAGE;
    public static final ForgeConfigSpec.IntValue CHARGE_DASH_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue CHARGE_DASH_SPEED;
    public static final ForgeConfigSpec.DoubleValue CHARGE_DASH_KNOCKBACK;

    // 技能 02：震地重拳
    public static final ForgeConfigSpec.DoubleValue GROUND_PUNCH_DIRECT_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue GROUND_PUNCH_WAVE_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue GROUND_PUNCH_RADIUS;
    public static final ForgeConfigSpec.DoubleValue GROUND_PUNCH_JUMP_CLEAR_HEIGHT;
    public static final ForgeConfigSpec.IntValue GROUND_PUNCH_COOLDOWN;

    // 技能 03：光束扫荡
    public static final ForgeConfigSpec.DoubleValue LIGHT_SWEEP_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue LIGHT_SWEEP_RANGE;
    public static final ForgeConfigSpec.DoubleValue LIGHT_SWEEP_ARC_DEGREES;
    public static final ForgeConfigSpec.IntValue LIGHT_SWEEP_COOLDOWN;

    // 技能 04：引力牵引
    public static final ForgeConfigSpec.DoubleValue GRAVITY_PULL_RADIUS;
    public static final ForgeConfigSpec.DoubleValue GRAVITY_PULL_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue GRAVITY_SLAM_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue GRAVITY_SLAM_RADIUS;
    public static final ForgeConfigSpec.IntValue GRAVITY_PULL_COOLDOWN;

    // 技能 05：浮游单元
    public static final ForgeConfigSpec.IntValue MAX_SATELLITES;
    public static final ForgeConfigSpec.DoubleValue SATELLITE_HEALTH;
    public static final ForgeConfigSpec.DoubleValue SATELLITE_BEAM_DAMAGE;
    public static final ForgeConfigSpec.IntValue SATELLITE_FIRE_INTERVAL;
    public static final ForgeConfigSpec.IntValue DEPLOY_ORBS_COOLDOWN;

    // 终极技能：协议失控（过载与宕机露核）
    public static final ForgeConfigSpec.DoubleValue OVERLOAD_HP_THRESHOLD;
    public static final ForgeConfigSpec.IntValue OVERLOAD_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue EXPOSED_HOLD_DURATION_TICKS;
    public static final ForgeConfigSpec.DoubleValue OVERLOAD_SPEED_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue OVERLOAD_COOLDOWN_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue EXPOSED_DAMAGE_MULTIPLIER;

    // 被动：自适应装甲
    public static final ForgeConfigSpec.DoubleValue ADAPTIVE_RESIST_PER_STACK;
    public static final ForgeConfigSpec.IntValue ADAPTIVE_MAX_STACKS;
    public static final ForgeConfigSpec.IntValue ADAPTIVE_DECAY_TICKS;
    public static final ForgeConfigSpec.IntValue ADAPTIVE_PLATE_COOLDOWN_TICKS;

    // 客户端镜头振动
    public static final ForgeConfigSpec.BooleanValue CAMERA_SHAKE_ENABLED;
    public static final ForgeConfigSpec.DoubleValue CAMERA_SHAKE_INTENSITY;
    public static final ForgeConfigSpec.DoubleValue CAMERA_SHAKE_RADIUS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("stats");
        MAX_HEALTH = b.defineInRange("maxHealth", 1500.0, 50.0, 100000.0);
        ARMOR = b.defineInRange("armor", 12.0, 0.0, 60.0);
        ARMOR_TOUGHNESS = b.defineInRange("armorToughness", 6.0, 0.0, 30.0);
        KNOCKBACK_RESISTANCE = b.defineInRange("knockbackResistance", 0.92, 0.0, 1.0);
        WALK_SPEED = b.defineInRange("walkSpeed", 0.28, 0.05, 1.2);
        RUN_SPEED = b.defineInRange("runSpeed", 0.42, 0.10, 1.5);
        AGGRO_RANGE = b.defineInRange("aggroRange", 42.0, 8.0, 128.0);
        LEASH_RANGE = b.defineInRange("leashRange", 48.0, 12.0, 160.0);
        DEAGGRO_TIMEOUT_TICKS = b.defineInRange("deaggroTimeoutTicks", 200, 40, 2400);
        OUT_OF_COMBAT_HEAL_PER_SECOND = b.defineInRange("outOfCombatHealPerSecond", 25.0, 0.0, 500.0);
        b.pop();

        b.push("melee");
        MELEE_DAMAGE = b.defineInRange("meleeDamage", 11.0, 1.0, 200.0);
        MELEE_COOLDOWN_TICKS = b.defineInRange("meleeCooldownTicks", 28, 10, 200);
        MELEE_REACH = b.defineInRange("meleeReach", 5.2, 2.5, 10.0);
        b.pop();

        b.push("charge_dash");
        CHARGE_DASH_DAMAGE = b.defineInRange("damage", 18.0, 1.0, 200.0);
        CHARGE_DASH_COOLDOWN = b.defineInRange("cooldownTicks", 150, 40, 1200);
        CHARGE_DASH_SPEED = b.defineInRange("dashSpeed", 1.55, 0.4, 3.5);
        CHARGE_DASH_KNOCKBACK = b.defineInRange("knockback", 2.0, 0.0, 6.0);
        b.pop();

        b.push("ground_punch");
        GROUND_PUNCH_DIRECT_DAMAGE = b.defineInRange("directDamage", 20.0, 1.0, 200.0);
        GROUND_PUNCH_WAVE_DAMAGE = b.defineInRange("waveDamage", 15.0, 1.0, 200.0);
        GROUND_PUNCH_RADIUS = b.defineInRange("radius", 10.5, 3.0, 24.0);
        GROUND_PUNCH_JUMP_CLEAR_HEIGHT = b.defineInRange("jumpClearHeight", 1.05, 0.4, 3.0);
        GROUND_PUNCH_COOLDOWN = b.defineInRange("cooldownTicks", 140, 40, 1200);
        b.pop();

        b.push("light_sweep");
        LIGHT_SWEEP_DAMAGE = b.defineInRange("damage", 16.0, 1.0, 200.0);
        LIGHT_SWEEP_RANGE = b.defineInRange("range", 18.0, 6.0, 40.0);
        LIGHT_SWEEP_ARC_DEGREES = b.defineInRange("arcDegrees", 130.0, 30.0, 240.0);
        LIGHT_SWEEP_COOLDOWN = b.defineInRange("cooldownTicks", 200, 60, 1200);
        b.pop();

        b.push("gravity_pull");
        GRAVITY_PULL_RADIUS = b.defineInRange("pullRadius", 14.5, 4.0, 30.0);
        GRAVITY_PULL_STRENGTH = b.defineInRange("pullStrength", 0.36, 0.05, 1.5);
        GRAVITY_SLAM_DAMAGE = b.defineInRange("slamDamage", 22.0, 1.0, 250.0);
        GRAVITY_SLAM_RADIUS = b.defineInRange("slamRadius", 8.8, 3.0, 20.0);
        GRAVITY_PULL_COOLDOWN = b.defineInRange("cooldownTicks", 220, 60, 1200);
        b.pop();

        b.push("deploy_orbs");
        MAX_SATELLITES = b.defineInRange("maxSatellites", 4, 1, 4);
        SATELLITE_HEALTH = b.defineInRange("satelliteHealth", 60.0, 10.0, 500.0);
        SATELLITE_BEAM_DAMAGE = b.defineInRange("satelliteBeamDamage", 8.0, 1.0, 100.0);
        SATELLITE_FIRE_INTERVAL = b.defineInRange("satelliteFireIntervalTicks", 45, 15, 200);
        DEPLOY_ORBS_COOLDOWN = b.defineInRange("cooldownTicks", 300, 80, 1600);
        b.pop();

        b.push("overload");
        OVERLOAD_HP_THRESHOLD = b.defineInRange("hpThreshold", 0.30, 0.05, 0.85);
        OVERLOAD_DURATION_TICKS = b.defineInRange("overloadDurationTicks", 300, 60, 1200);
        EXPOSED_HOLD_DURATION_TICKS = b.defineInRange("exposedHoldDurationTicks", 140, 40, 600);
        OVERLOAD_SPEED_MULTIPLIER = b.defineInRange("speedMultiplier", 1.28, 1.0, 2.0);
        OVERLOAD_COOLDOWN_MULTIPLIER = b.defineInRange("cooldownMultiplier", 0.68, 0.3, 1.0);
        EXPOSED_DAMAGE_MULTIPLIER = b.defineInRange("exposedDamageMultiplier", 1.45, 1.0, 3.0);
        b.pop();

        b.push("adaptive_armor");
        ADAPTIVE_RESIST_PER_STACK = b.defineInRange("resistPerStack", 0.12, 0.0, 0.25);
        ADAPTIVE_MAX_STACKS = b.defineInRange("maxStacks", 4, 1, 6);
        ADAPTIVE_DECAY_TICKS = b.defineInRange("decayTicks", 140, 20, 600);
        ADAPTIVE_PLATE_COOLDOWN_TICKS = b.defineInRange("plateVisualCooldownTicks", 30, 12, 200);
        b.pop();

        b.push("camera_shake");
        CAMERA_SHAKE_ENABLED = b.define("enabled", true);
        CAMERA_SHAKE_INTENSITY = b.defineInRange("intensityMultiplier", 1.0, 0.0, 3.0);
        CAMERA_SHAKE_RADIUS = b.defineInRange("maxRadius", 34.0, 8.0, 96.0);
        b.pop();

        SPEC = b.build();
    }

    private ZulanConfig() {}
}
