package pvp.zulantitan.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 祖蓝泰坦全套可调战斗、PvP 击杀奖励、微型友方泰坦与表现配置。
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

    // 终极技能：协议失控
    public static final ForgeConfigSpec.DoubleValue OVERLOAD_HP_THRESHOLD;
    public static final ForgeConfigSpec.IntValue OVERLOAD_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue EXPOSED_HOLD_DURATION_TICKS;
    public static final ForgeConfigSpec.DoubleValue OVERLOAD_SPEED_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue OVERLOAD_COOLDOWN_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue EXPOSED_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue OVERLOAD_BROADCAST_ENABLED;

    // 被动：自适应装甲
    public static final ForgeConfigSpec.DoubleValue ADAPTIVE_RESIST_PER_STACK;
    public static final ForgeConfigSpec.IntValue ADAPTIVE_MAX_STACKS;
    public static final ForgeConfigSpec.IntValue ADAPTIVE_DECAY_TICKS;
    public static final ForgeConfigSpec.IntValue ADAPTIVE_PLATE_COOLDOWN_TICKS;

    // PvP 击杀团队增益「泰坦协议」
    public static final ForgeConfigSpec.IntValue PROTOCOL_DURATION_TICKS;
    public static final ForgeConfigSpec.DoubleValue PROTOCOL_ADAPTIVE_PER_STACK;
    public static final ForgeConfigSpec.IntValue PROTOCOL_ADAPTIVE_MAX_STACKS;
    public static final ForgeConfigSpec.IntValue PROTOCOL_ADAPTIVE_DECAY_TICKS;
    public static final ForgeConfigSpec.DoubleValue KILL_HEAL_MISSING_RATIO;
    public static final ForgeConfigSpec.IntValue KILL_SHIELD_DURATION_TICKS;

    // 友方微型祖蓝泰坦（祖蓝微型召唤器）
    public static final ForgeConfigSpec.DoubleValue MINI_TITAN_HEALTH;
    public static final ForgeConfigSpec.DoubleValue MINI_TITAN_ARMOR;
    public static final ForgeConfigSpec.DoubleValue MINI_TITAN_TOUGHNESS;
    public static final ForgeConfigSpec.DoubleValue MINI_TITAN_KB_RESIST;
    public static final ForgeConfigSpec.DoubleValue MINI_TITAN_DAMAGE_SCALE;
    public static final ForgeConfigSpec.DoubleValue MINI_TITAN_RENDER_SCALE;
    public static final ForgeConfigSpec.IntValue MINI_TITAN_MAX_SATELLITES;
    public static final ForgeConfigSpec.DoubleValue MINI_TITAN_SATELLITE_HEALTH;
    public static final ForgeConfigSpec.DoubleValue MINI_TITAN_FOLLOW_TELEPORT_DIST;
    public static final ForgeConfigSpec.DoubleValue MINI_TITAN_AGGRO_RADIUS;
    public static final ForgeConfigSpec.IntValue MINI_TITAN_LIFETIME_TICKS;

    // 祖蓝反应核
    public static final ForgeConfigSpec.IntValue REACTOR_CORE_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue REACTOR_CORE_WAVE_RADIUS;
    public static final ForgeConfigSpec.DoubleValue REACTOR_CORE_WAVE_DAMAGE;
    public static final ForgeConfigSpec.IntValue REACTOR_CORE_ORB_DURATION_TICKS;
    public static final ForgeConfigSpec.DoubleValue REACTOR_CORE_ORB_HEALTH;
    public static final ForgeConfigSpec.DoubleValue REACTOR_CORE_ORB_DAMAGE;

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
        OVERLOAD_BROADCAST_ENABLED = b.define("broadcastOverloadToAllPlayers", true);
        b.pop();

        b.push("adaptive_armor");
        ADAPTIVE_RESIST_PER_STACK = b.defineInRange("resistPerStack", 0.12, 0.0, 0.25);
        ADAPTIVE_MAX_STACKS = b.defineInRange("maxStacks", 4, 1, 6);
        ADAPTIVE_DECAY_TICKS = b.defineInRange("decayTicks", 140, 20, 600);
        ADAPTIVE_PLATE_COOLDOWN_TICKS = b.defineInRange("plateVisualCooldownTicks", 30, 12, 200);
        b.pop();

        b.push("pvp_reward");
        PROTOCOL_DURATION_TICKS = b.defineInRange("protocolDurationTicks", 2400, 200, 12000);
        PROTOCOL_ADAPTIVE_PER_STACK = b.defineInRange("protocolAdaptivePerStack", 0.06, 0.0, 0.15);
        PROTOCOL_ADAPTIVE_MAX_STACKS = b.defineInRange("protocolAdaptiveMaxStacks", 4, 1, 6);
        PROTOCOL_ADAPTIVE_DECAY_TICKS = b.defineInRange("protocolAdaptiveDecayTicks", 100, 20, 400);
        KILL_HEAL_MISSING_RATIO = b.defineInRange("killHealMissingHpRatio", 0.25, 0.0, 1.0);
        KILL_SHIELD_DURATION_TICKS = b.defineInRange("killShieldDurationTicks", 120, 0, 600);
        b.pop();

        b.push("mini_titan");
        MINI_TITAN_HEALTH = b.defineInRange("health", 350.0, 50.0, 5000.0);
        MINI_TITAN_ARMOR = b.defineInRange("armor", 8.0, 0.0, 40.0);
        MINI_TITAN_TOUGHNESS = b.defineInRange("armorToughness", 3.0, 0.0, 20.0);
        MINI_TITAN_KB_RESIST = b.defineInRange("knockbackResistance", 0.75, 0.0, 1.0);
        MINI_TITAN_DAMAGE_SCALE = b.defineInRange("damageScale", 0.33333334, 0.05, 1.0);
        MINI_TITAN_RENDER_SCALE = b.defineInRange("renderScale", 0.55, 0.30, 1.0);
        MINI_TITAN_MAX_SATELLITES = b.defineInRange("maxSatellites", 2, 0, 4);
        MINI_TITAN_SATELLITE_HEALTH = b.defineInRange("satelliteHealth", 25.0, 5.0, 200.0);
        MINI_TITAN_FOLLOW_TELEPORT_DIST = b.defineInRange("followTeleportDistance", 18.0, 8.0, 64.0);
        MINI_TITAN_AGGRO_RADIUS = b.defineInRange("aggroRadius", 18.0, 6.0, 48.0);
        MINI_TITAN_LIFETIME_TICKS = b.comment("0 = unlimited until destroyed")
            .defineInRange("lifetimeTicks", 0, 0, 72000);
        b.pop();

        b.push("reactor_core");
        REACTOR_CORE_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 400, 40, 2400);
        REACTOR_CORE_WAVE_RADIUS = b.defineInRange("waveRadius", 6.0, 2.0, 14.0);
        REACTOR_CORE_WAVE_DAMAGE = b.defineInRange("waveDamage", 6.0, 1.0, 50.0);
        REACTOR_CORE_ORB_DURATION_TICKS = b.defineInRange("orbDurationTicks", 1200, 100, 6000);
        REACTOR_CORE_ORB_HEALTH = b.defineInRange("orbHealth", 30.0, 5.0, 200.0);
        REACTOR_CORE_ORB_DAMAGE = b.defineInRange("orbBeamDamage", 4.5, 0.5, 40.0);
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
