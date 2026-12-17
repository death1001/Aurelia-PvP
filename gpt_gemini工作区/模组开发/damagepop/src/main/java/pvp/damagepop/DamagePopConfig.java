package pvp.damagepop;

import net.minecraftforge.common.ForgeConfigSpec;

public final class DamagePopConfig {
    public enum VisibilityMode {
        SELF_ONLY,
        ALL_PLAYERS,
        ALL_ENTITIES
    }

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    public static final ForgeConfigSpec.EnumValue<VisibilityMode> VISIBILITY_MODE;
    public static final ForgeConfigSpec.BooleanValue SKIP_TARGET_DUMMY;
    public static final ForgeConfigSpec.BooleanValue SHOW_HEALING;
    public static final ForgeConfigSpec.DoubleValue MIN_HEAL_THRESHOLD;
    public static final ForgeConfigSpec.BooleanValue SHOW_SHIELD_BLOCK;
    public static final ForgeConfigSpec.DoubleValue MAX_DISTANCE;

    public static final ForgeConfigSpec.BooleanValue CLIENT_ENABLED;
    public static final ForgeConfigSpec.DoubleValue TEXT_SCALE;
    public static final ForgeConfigSpec.DoubleValue LIFETIME_SCALE;
    public static final ForgeConfigSpec.BooleanValue SHOW_DECIMALS;
    public static final ForgeConfigSpec.BooleanValue CRIT_PREFIX;
    public static final ForgeConfigSpec.BooleanValue OUTLINED_TEXT;
    public static final ForgeConfigSpec.BooleanValue SEE_THROUGH_WALLS;

    static {
        ForgeConfigSpec.Builder cb = new ForgeConfigSpec.Builder();
        cb.push("server");
        VISIBILITY_MODE = cb
            .comment("伤害飘字可见范围：SELF_ONLY=仅自己造成的伤害，ALL_PLAYERS=所有玩家造成的伤害，ALL_ENTITIES=全部实体受伤")
            .defineEnum("visibilityMode", VisibilityMode.SELF_ONLY);
        SKIP_TARGET_DUMMY = cb
            .comment("是否跳过试验假人 (dummmmmmy:target_dummy)，避免与假人自带飘字重叠")
            .define("skipTargetDummy", true);
        SHOW_HEALING = cb
            .comment("是否显示玩家自身的绿色治疗/吸血数字")
            .define("showHealing", true);
        MIN_HEAL_THRESHOLD = cb
            .comment("治疗数字显示的最小实际回血量阈值（用于过滤极微小自然回血刷屏）")
            .defineInRange("minHealThreshold", 0.5D, 0.1D, 20.0D);
        SHOW_SHIELD_BLOCK = cb
            .comment("是否显示盾牌格挡提示")
            .define("showShieldBlock", true);
        MAX_DISTANCE = cb
            .comment("飘字同步的最大距离（格）")
            .defineInRange("maxDistance", 64.0D, 8.0D, 128.0D);
        cb.pop();
        COMMON_SPEC = cb.build();

        ForgeConfigSpec.Builder cl = new ForgeConfigSpec.Builder();
        cl.push("visuals");
        CLIENT_ENABLED = cl
            .comment("客户端伤害飘字总开关")
            .define("enabled", true);
        TEXT_SCALE = cl
            .comment("飘字缩放倍率（偏清爽推荐 0.9 ~ 1.1）")
            .defineInRange("textScale", 1.0D, 0.5D, 2.0D);
        LIFETIME_SCALE = cl
            .comment("飘字停留时长倍率")
            .defineInRange("lifetimeScale", 1.0D, 0.5D, 2.0D);
        SHOW_DECIMALS = cl
            .comment("非整数伤害是否保留 1 位小数（整数自动省略 .0）")
            .define("showDecimals", true);
        CRIT_PREFIX = cl
            .comment("暴击数字是否显示轻巧星标前缀 (✦)")
            .define("critPrefix", true);
        OUTLINED_TEXT = cl
            .comment("是否使用清爽细描边（关闭后降级为单向投影）")
            .define("outlinedText", true);
        SEE_THROUGH_WALLS = cl
            .comment("是否允许隔墙显示飘字（默认 false 以维护 PvP 公平性）")
            .define("seeThroughWalls", false);
        cl.pop();
        CLIENT_SPEC = cl.build();
    }

    private DamagePopConfig() {}

    public static VisibilityMode visibilityMode() {
        return COMMON_SPEC.isLoaded() ? VISIBILITY_MODE.get() : VisibilityMode.SELF_ONLY;
    }

    public static boolean skipTargetDummy() {
        return !COMMON_SPEC.isLoaded() || SKIP_TARGET_DUMMY.get();
    }

    public static boolean showHealing() {
        return !COMMON_SPEC.isLoaded() || SHOW_HEALING.get();
    }

    public static float minHealThreshold() {
        return COMMON_SPEC.isLoaded() ? MIN_HEAL_THRESHOLD.get().floatValue() : 0.5f;
    }

    public static boolean showShieldBlock() {
        return !COMMON_SPEC.isLoaded() || SHOW_SHIELD_BLOCK.get();
    }

    public static double maxDistance() {
        return COMMON_SPEC.isLoaded() ? MAX_DISTANCE.get() : 64.0D;
    }

    public static boolean clientEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT_ENABLED.get();
    }

    public static float textScale() {
        return CLIENT_SPEC.isLoaded() ? TEXT_SCALE.get().floatValue() : 1.0f;
    }

    public static float lifetimeScale() {
        return CLIENT_SPEC.isLoaded() ? LIFETIME_SCALE.get().floatValue() : 1.0f;
    }

    public static boolean showDecimals() {
        return !CLIENT_SPEC.isLoaded() || SHOW_DECIMALS.get();
    }

    public static boolean critPrefix() {
        return !CLIENT_SPEC.isLoaded() || CRIT_PREFIX.get();
    }

    public static boolean outlinedText() {
        return !CLIENT_SPEC.isLoaded() || OUTLINED_TEXT.get();
    }

    public static boolean seeThroughWalls() {
        return CLIENT_SPEC.isLoaded() && SEE_THROUGH_WALLS.get();
    }
}
