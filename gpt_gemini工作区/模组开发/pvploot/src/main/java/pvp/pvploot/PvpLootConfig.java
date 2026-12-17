package pvp.pvploot;

import net.minecraftforge.common.ForgeConfigSpec;

public final class PvpLootConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec.IntValue SCAN_RADIUS_BLOCKS;
    public static final ForgeConfigSpec.IntValue HIGHLIGHT_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue COMPASS_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue MAX_HIGHLIGHT_CHESTS;
    public static final ForgeConfigSpec.BooleanValue AMBIENT_PARTICLES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("compass");
        SCAN_RADIUS_BLOCKS = b
            .comment("寻宝罗盘扫描半径（单位：方块，128 格 = 8 区块）")
            .defineInRange("scanRadiusBlocks", 128, 16, 512);
        HIGHLIGHT_DURATION_TICKS = b
            .comment("扫描透视高亮持续时间（单位：tick，20 tick = 1 秒，默认 120 = 6 秒）")
            .defineInRange("highlightDurationTicks", 120, 20, 600);
        COMPASS_COOLDOWN_TICKS = b
            .comment("寻宝罗盘使用冷却时间（单位：tick，默认 40 = 2 秒）")
            .defineInRange("compassCooldownTicks", 40, 0, 600);
        MAX_HIGHLIGHT_CHESTS = b
            .comment("单次扫描最多同时高亮的最近未开启宝箱数量（限制渲染开销）")
            .defineInRange("maxHighlightChests", 48, 1, 256);
        b.pop();

        b.push("chest");
        AMBIENT_PARTICLES = b
            .comment("未开启的战利品宝箱是否在近处散发轻量提示微粒")
            .define("ambientParticles", true);
        b.pop();

        COMMON_SPEC = b.build();
    }

    private PvpLootConfig() {}
}
