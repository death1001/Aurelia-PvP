package pvp.saiyan;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 赛亚人模组服务端与客户端可调数值配置（对应规格书建议默认值，避免硬编码）。
 */
public final class SaiyanConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    // ── Common ──
    public static final ForgeConfigSpec.DoubleValue MAX_TOTAL_DAMAGE_MULT;
    public static final ForgeConfigSpec.DoubleValue MAX_TOTAL_DAMAGE_REDUCTION;
    public static final ForgeConfigSpec.IntValue ASCEND_PROTECT_TICKS;
    public static final ForgeConfigSpec.IntValue GENKI_DAMA_CHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue BIG_BANG_CHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue SUPER_KAME_CHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue SSJ4_LIMIT_BREAK_MAX_TICKS;
    public static final ForgeConfigSpec.IntValue SSJ4_KAME_100X_DURATION_TICKS;
    public static final ForgeConfigSpec.BooleanValue RAGE_ALLOW_NON_PLAYER_MOBS;

    // ── Client ──
    public static final ForgeConfigSpec.DoubleValue LOD_FULL_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue LOD_FX_CUTOFF_DISTANCE;

    static {
        ForgeConfigSpec.Builder cb = new ForgeConfigSpec.Builder();
        cb.comment("赛亚人五形态核心平衡与计时参数").push("combat");
        MAX_TOTAL_DAMAGE_MULT = cb.comment("形态 + 增益叠加后的总伤害倍率硬上限")
                .defineInRange("maxTotalDamageMult", 1.80D, 1.00D, 4.00D);
        MAX_TOTAL_DAMAGE_REDUCTION = cb.comment("形态 + 界王拳专属减伤合计硬上限（0.35 = 35%）")
                .defineInRange("maxTotalDamageReduction", 0.35D, 0.00D, 0.75D);
        ASCEND_PROTECT_TICKS = cb.comment("进阶过渡演出起始保护时长（tick）")
                .defineInRange("ascendProtectTicks", 10, 0, 40);
        GENKI_DAMA_CHARGE_TICKS = cb.comment("元气弹蓄力时长（tick，默认 160 = 8s，原提案 400 = 20s）")
                .defineInRange("genkiDamaChargeTicks", 160, 40, 600);
        BIG_BANG_CHARGE_TICKS = cb.comment("大爆炸攻击蓄力时长（tick，默认 100 = 5s）")
                .defineInRange("bigBangChargeTicks", 100, 30, 200);
        SUPER_KAME_CHARGE_TICKS = cb.comment("超级龟派气功蓄力时长（tick，默认 100 = 5s）")
                .defineInRange("superKameChargeTicks", 100, 30, 200);
        SSJ4_LIMIT_BREAK_MAX_TICKS = cb.comment("超四极限爆发最长持续时长（tick，默认 1200 = 60s）")
                .defineInRange("ssj4LimitBreakMaxTicks", 1200, 200, 6000);
        SSJ4_KAME_100X_DURATION_TICKS = cb.comment("超四 100 倍超级龟派气功光束实际持续时长（tick，默认 80 = 4s，最高 600 = 30s）")
                .defineInRange("ssj4Kame100xDurationTicks", 80, 20, 600);
        RAGE_ALLOW_NON_PLAYER_MOBS = cb.comment("是否允许攻击/击杀敌对非玩家生物增长怒气（单人测试与训练假人推荐开启）")
                .define("rageAllowNonPlayerMobs", true);
        cb.pop();
        COMMON_SPEC = cb.build();

        ForgeConfigSpec.Builder cl = new ForgeConfigSpec.Builder();
        cl.comment("赛亚人客户端渲染与特效距离降级（LOD）").push("render");
        LOD_FULL_DISTANCE = cl.comment("完整高频气焰粒子绘制距离（格）")
                .defineInRange("lodFullDistance", 16.0D, 8.0D, 64.0D);
        LOD_FX_CUTOFF_DISTANCE = cl.comment("超过此距离时自动裁减附加 FX 骨骼层以保帧率（格）")
                .defineInRange("lodFxCutoffDistance", 48.0D, 16.0D, 128.0D);
        cl.pop();
        CLIENT_SPEC = cl.build();
    }

    private SaiyanConfig() {}

    public static double maxTotalDamageMult() {
        try { return MAX_TOTAL_DAMAGE_MULT.get(); } catch (IllegalStateException e) { return 1.80D; }
    }

    public static double maxTotalDamageReduction() {
        try { return MAX_TOTAL_DAMAGE_REDUCTION.get(); } catch (IllegalStateException e) { return 0.35D; }
    }

    public static int ascendProtectTicks() {
        try { return ASCEND_PROTECT_TICKS.get(); } catch (IllegalStateException e) { return 10; }
    }

    public static int genkiDamaChargeTicks() {
        try { return GENKI_DAMA_CHARGE_TICKS.get(); } catch (IllegalStateException e) { return 160; }
    }

    public static int bigBangChargeTicks() {
        try { return BIG_BANG_CHARGE_TICKS.get(); } catch (IllegalStateException e) { return 100; }
    }

    public static int superKameChargeTicks() {
        try { return SUPER_KAME_CHARGE_TICKS.get(); } catch (IllegalStateException e) { return 100; }
    }

    public static int ssj4LimitBreakMaxTicks() {
        try { return SSJ4_LIMIT_BREAK_MAX_TICKS.get(); } catch (IllegalStateException e) { return 1200; }
    }

    public static int ssj4Kame100xDurationTicks() {
        try { return SSJ4_KAME_100X_DURATION_TICKS.get(); } catch (IllegalStateException e) { return 80; }
    }

    public static boolean rageAllowNonPlayerMobs() {
        try { return RAGE_ALLOW_NON_PLAYER_MOBS.get(); } catch (IllegalStateException e) { return true; }
    }

    public static double lodFullDistance() {
        try { return LOD_FULL_DISTANCE.get(); } catch (IllegalStateException e) { return 16.0D; }
    }

    public static double lodFxCutoffDistance() {
        try { return LOD_FX_CUTOFF_DISTANCE.get(); } catch (IllegalStateException e) { return 48.0D; }
    }
}
