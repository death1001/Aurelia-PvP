package pvp.pvpbattle;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class PvpBattleConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec.DoubleValue DEMON_RADIUS;
    public static final ForgeConfigSpec.IntValue GRACE_SECONDS;
    public static final ForgeConfigSpec.IntValue RESPAWN_CUTOFF_PHASE;
    public static final ForgeConfigSpec.IntValue VICTORY_RESET_SECONDS;
    public static final ForgeConfigSpec.BooleanValue AUTO_START_PVPLOOT;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> WAIT_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> SHRINK_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Double>> TARGET_RADII;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Double>> STORM_DPS;

    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final ForgeConfigSpec.IntValue SIDEBAR_OFFSET_X;
    public static final ForgeConfigSpec.IntValue SIDEBAR_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue SIDEBAR_SCALE;
    public static final ForgeConfigSpec.IntValue KILL_BOARD_MAX_ROWS;
    public static final ForgeConfigSpec.BooleanValue SHOW_TOP_DIRECTION_BAR;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("match");
        GRACE_SECONDS = b.comment("阶段 0（落地发育缓冲期）时长（秒），默认 180 秒").defineInRange("graceSeconds", 180, 5, 1200);
        RESPAWN_CUTOFF_PHASE = b.comment("从第几圈开始关闭复活（默认 3：第 0~2 圈允许死亡复活，第 3 圈起禁复活转旁观）").defineInRange("respawnCutoffPhase", 3, 1, 6);
        VICTORY_RESET_SECONDS = b.comment("吃鸡胜利结算后自动返回白昼圣殿的倒计时（秒）").defineInRange("victoryResetSeconds", 10, 3, 60);
        AUTO_START_PVPLOOT = b.comment("开启大逃杀时是否自动执行 /pvploot start 刷新全图宝箱并发罗盘").define("autoStartPvpLoot", true);
        b.pop();

        b.push("scrolls");
        DEMON_RADIUS=b.comment("恶魔卷轴的三维球形半径（格）").defineInRange("demonRadius",8.0D,1.0D,32.0D);
        b.pop();

        b.push("phases");
        WAIT_SECONDS = b.comment("第 1~5 圈等待预告时长（秒）")
            .defineListAllowEmpty("waitSeconds", () -> List.of(90, 80, 70, 50, 30), o -> o instanceof Integer i && i >= 1);
        SHRINK_SECONDS = b.comment("第 1~5 圈平滑缩圈时长（秒）")
            .defineListAllowEmpty("shrinkSeconds", () -> List.of(180, 150, 120, 90, 90), o -> o instanceof Integer i && i >= 1);
        TARGET_RADII = b.comment("第 1~5 圈目标半径（格），初始半径为 1080")
            .defineListAllowEmpty("targetRadii", () -> List.of(680.0D, 380.0D, 180.0D, 65.0D, 0.0D), o -> o instanceof Number n && n.doubleValue() >= 0.0D);
        STORM_DPS = b.comment("第 1~5 圈圈外每秒真实伤害（无视护甲与武器减免）")
            .defineListAllowEmpty("stormDps", () -> List.of(0.5D, 1.0D, 2.0D, 3.5D, 6.0D), o -> o instanceof Number n && n.doubleValue() >= 0.0D);
        b.pop();
        COMMON_SPEC = b.build();

        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        c.push("hud");
        SIDEBAR_OFFSET_X = c.comment("大逃杀右侧常驻侧边栏水平偏移量（像素）").defineInRange("sidebarOffsetX", 0, -800, 800);
        SIDEBAR_OFFSET_Y = c.comment("大逃杀右侧常驻侧边栏垂直偏移量（像素）").defineInRange("sidebarOffsetY", 0, -800, 800);
        SIDEBAR_SCALE = c.comment("大逃杀右侧常驻侧边栏整体缩放比例（默认 0.85，更窄更省视野）").defineInRange("sidebarScale", 0.85D, 0.60D, 1.20D);
        KILL_BOARD_MAX_ROWS = c.comment("右侧战况栏击杀榜最多显示人数（默认 5）").defineInRange("killBoardMaxRows", 5, 1, 10);
        SHOW_TOP_DIRECTION_BAR = c.comment("是否显示屏幕顶部安全区方向与进圈距离单行栏").define("showTopDirectionBar", true);
        c.pop();
        CLIENT_SPEC = c.build();
    }

    private PvpBattleConfig() {}
}
