package pvp.whitenight.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 白夜·圣骸骑士（Vesper Cantor）可调战斗数值与表现配置。
 * 默认值按 docs/技能设计与联机接入.md 建议平衡设置（敏捷精确剑士定位，1000 HP）。
 */
public final class WhiteNightConfig {
    public static final ForgeConfigSpec SPEC;

    // 基础属性与中立/仇恨生命周期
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

    // 普通攻击（偏锋斩）
    public static final ForgeConfigSpec.DoubleValue MELEE_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue MELEE_REACH;
    public static final ForgeConfigSpec.IntValue MELEE_COOLDOWN_TICKS;

    // 技能 ① 圣裁
    public static final ForgeConfigSpec.DoubleValue HOLY_VERDICT_DAMAGE_1;
    public static final ForgeConfigSpec.DoubleValue HOLY_VERDICT_DAMAGE_2;
    public static final ForgeConfigSpec.DoubleValue HOLY_VERDICT_DAMAGE_3;
    public static final ForgeConfigSpec.DoubleValue HOLY_VERDICT_TRIGGER_RANGE;
    public static final ForgeConfigSpec.DoubleValue HOLY_VERDICT_WAVE_RANGE;
    public static final ForgeConfigSpec.IntValue HOLY_VERDICT_COOLDOWN_TICKS;

    // 技能 ② 剑牢
    public static final ForgeConfigSpec.DoubleValue SWORD_PRISON_TRIGGER_RANGE;
    public static final ForgeConfigSpec.DoubleValue SWORD_PRISON_RADIUS;
    public static final ForgeConfigSpec.DoubleValue SWORD_PRISON_EDGE_DAMAGE;
    public static final ForgeConfigSpec.IntValue SWORD_PRISON_EDGE_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue SWORD_PRISON_COOLDOWN_TICKS;

    // 技能 ③ 御剑巡猎
    public static final ForgeConfigSpec.DoubleValue SWORD_HUNT_TRIGGER_RANGE;
    public static final ForgeConfigSpec.DoubleValue SWORD_HUNT_DAMAGE;
    public static final ForgeConfigSpec.IntValue SWORD_HUNT_COOLDOWN_TICKS;

    // 技能 ④ 白夜反刃
    public static final ForgeConfigSpec.DoubleValue GUARD_COUNTER_DAMAGE;
    public static final ForgeConfigSpec.IntValue GUARD_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue GUARD_PHASE2_FAIL_RECOVERY_TICKS;

    // 技能 ⑤ 六剑归一
    public static final ForgeConfigSpec.DoubleValue CONVERGENCE_TRIGGER_RANGE;
    public static final ForgeConfigSpec.DoubleValue CONVERGENCE_RADIUS;
    public static final ForgeConfigSpec.DoubleValue CONVERGENCE_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue CONVERGENCE_KNOCKBACK;
    public static final ForgeConfigSpec.IntValue CONVERGENCE_COOLDOWN_TICKS;

    // 二阶段：无冕圣骸
    public static final ForgeConfigSpec.DoubleValue PHASE2_HP_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue PHASE2_DAMAGE_MULTIPLIER;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("stats");
        MAX_HEALTH = b.defineInRange("maxHealth", 1000.0, 50.0, 100000.0);
        ARMOR = b.defineInRange("armor", 10.0, 0.0, 60.0);
        ARMOR_TOUGHNESS = b.defineInRange("armorToughness", 4.0, 0.0, 30.0);
        KNOCKBACK_RESISTANCE = b.defineInRange("knockbackResistance", 0.72, 0.0, 1.0);
        WALK_SPEED = b.defineInRange("walkSpeed", 0.30, 0.05, 1.2);
        RUN_SPEED = b.defineInRange("runSpeed", 0.44, 0.10, 1.5);
        AGGRO_RANGE = b.defineInRange("aggroRange", 36.0, 8.0, 128.0);
        LEASH_RANGE = b.defineInRange("leashRange", 44.0, 12.0, 160.0);
        DEAGGRO_TIMEOUT_TICKS = b.defineInRange("deaggroTimeoutTicks", 200, 40, 2400);
        OUT_OF_COMBAT_HEAL_PER_SECOND = b.defineInRange("outOfCombatHealPerSecond", 25.0, 0.0, 500.0);
        b.pop();

        b.push("melee");
        MELEE_DAMAGE = b.defineInRange("damage", 14.0, 1.0, 200.0);
        MELEE_REACH = b.defineInRange("reach", 4.0, 2.0, 8.0);
        MELEE_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 24, 8, 200);
        b.pop();

        b.push("holy_verdict");
        HOLY_VERDICT_DAMAGE_1 = b.defineInRange("segment1Damage", 12.0, 1.0, 200.0);
        HOLY_VERDICT_DAMAGE_2 = b.defineInRange("segment2Damage", 14.0, 1.0, 200.0);
        HOLY_VERDICT_DAMAGE_3 = b.defineInRange("segment3Damage", 20.0, 1.0, 200.0);
        HOLY_VERDICT_TRIGGER_RANGE = b.defineInRange("triggerRange", 8.0, 3.0, 16.0);
        HOLY_VERDICT_WAVE_RANGE = b.defineInRange("silverWaveRange", 8.0, 3.0, 20.0);
        HOLY_VERDICT_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 160, 40, 1200);
        b.pop();

        b.push("sword_prison");
        SWORD_PRISON_TRIGGER_RANGE = b.defineInRange("triggerRange", 17.0, 4.0, 32.0);
        SWORD_PRISON_RADIUS = b.defineInRange("radius", 3.5, 2.0, 8.0);
        SWORD_PRISON_EDGE_DAMAGE = b.defineInRange("edgeMagicDamage", 10.0, 1.0, 100.0);
        SWORD_PRISON_EDGE_INTERVAL_TICKS = b.defineInRange("edgeDamageIntervalTicks", 15, 5, 100);
        SWORD_PRISON_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 280, 60, 1600);
        b.pop();

        b.push("sword_hunt");
        SWORD_HUNT_TRIGGER_RANGE = b.defineInRange("triggerRange", 24.0, 6.0, 40.0);
        SWORD_HUNT_DAMAGE = b.defineInRange("damage", 12.0, 1.0, 100.0);
        SWORD_HUNT_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 240, 60, 1600);
        b.pop();

        b.push("guard_counter");
        GUARD_COUNTER_DAMAGE = b.defineInRange("counterDamage", 20.0, 1.0, 200.0);
        GUARD_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 200, 40, 1200);
        GUARD_PHASE2_FAIL_RECOVERY_TICKS = b.defineInRange("phase2FailRecoveryTicks", 20, 16, 40);
        b.pop();

        b.push("sword_convergence");
        CONVERGENCE_TRIGGER_RANGE = b.defineInRange("triggerRange", 21.0, 5.0, 32.0);
        CONVERGENCE_RADIUS = b.defineInRange("radius", 5.0, 2.5, 12.0);
        CONVERGENCE_DAMAGE = b.defineInRange("magicDamage", 28.0, 1.0, 250.0);
        CONVERGENCE_KNOCKBACK = b.defineInRange("knockback", 0.9, 0.0, 4.0);
        CONVERGENCE_COOLDOWN_TICKS = b.defineInRange("cooldownTicks", 480, 100, 2400);
        b.pop();

        b.push("phase2");
        PHASE2_HP_THRESHOLD = b.defineInRange("hpThreshold", 0.50, 0.05, 0.85);
        PHASE2_DAMAGE_MULTIPLIER = b.defineInRange("damageMultiplier", 1.10, 1.0, 2.0);
        b.pop();

        SPEC = b.build();
    }

    private WhiteNightConfig() {}
}
