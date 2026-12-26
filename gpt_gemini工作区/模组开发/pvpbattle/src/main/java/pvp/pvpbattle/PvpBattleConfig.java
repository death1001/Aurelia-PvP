package pvp.pvpbattle;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class PvpBattleConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec.DoubleValue DEMON_RADIUS;
    public static final ForgeConfigSpec.DoubleValue SWAP_RANGE;
    public static final ForgeConfigSpec.IntValue SWAP_COOLDOWN_SECONDS;
    public static final ForgeConfigSpec.IntValue GRACE_SECONDS;
    public static final ForgeConfigSpec.IntValue RESPAWN_CUTOFF_PHASE;
    public static final ForgeConfigSpec.BooleanValue KEEP_INVENTORY_DURING_RESPAWN;
    public static final ForgeConfigSpec.IntValue VICTORY_RESET_SECONDS;
    public static final ForgeConfigSpec.IntValue DISCONNECT_GRACE_SECONDS;
    public static final ForgeConfigSpec.BooleanValue KEEP_TEAMS_ACROSS_ROUNDS;
    public static final ForgeConfigSpec.IntValue MAX_PLAYERS_PER_TEAM;
    public static final ForgeConfigSpec.BooleanValue TEAM_SPAWN_TOGETHER;
    public static final ForgeConfigSpec.BooleanValue RESPAWN_NEAR_TEAMMATE;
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
    public static final ForgeConfigSpec.BooleanValue SHOW_SQUAD_HUD;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("match");
        GRACE_SECONDS = b.comment("阶段 0（落地发育缓冲期）时长（秒），默认 180 秒").defineInRange("graceSeconds", 180, 5, 1200);
        RESPAWN_CUTOFF_PHASE = b.comment("从第几圈开始关闭复活（默认 3：第 0~2 圈允许死亡复活，第 3 圈起禁复活转旁观）").defineInRange("respawnCutoffPhase", 3, 1, 6);
        KEEP_INVENTORY_DURING_RESPAWN = b.comment("前几圈无限复活期间是否保留物品栏（关闭复活后自动切换为死亡掉落）").define("keepInventoryDuringRespawn", true);
        VICTORY_RESET_SECONDS = b.comment("吃鸡胜利结算后自动返回白昼圣殿的倒计时（秒）").defineInRange("victoryResetSeconds", 10, 3, 60);
        DISCONNECT_GRACE_SECONDS = b.comment("对局中断线重连宽限时间（秒，期间保留小队席位不立即判负；设为 0 则关闭）").defineInRange("disconnectGraceSeconds", 45, 0, 300);
        KEEP_TEAMS_ACROSS_ROUNDS = b.comment("单局结束返回白昼圣殿后是否默认保留上一局小队分队（房主仍可一键清空或均衡重分）").define("keepTeamsAcrossRounds", true);
        MAX_PLAYERS_PER_TEAM = b.comment("每支小队最大人数上限（含离线占位成员，防止离线卡位超员）").defineInRange("maxPlayersPerTeam", 4, 1, 16);
        TEAM_SPAWN_TOGETHER = b.comment("开局时是否让同一小队成员集结落在同一区域周边（false 则全员各自随机分散）").define("teamSpawnTogether", true);
        RESPAWN_NEAR_TEAMMATE = b.comment("前几圈自然复活时是否优先空投在存活队友附近安全点").define("respawnNearTeammate", true);
        AUTO_START_PVPLOOT = b.comment("开启大逃杀时是否自动执行 /pvploot start 刷新全图宝箱并发罗盘").define("autoStartPvpLoot", true);
        b.pop();

        b.push("scrolls");
        DEMON_RADIUS=b.comment("恶魔卷轴的三维球形半径（格）").defineInRange("demonRadius",8.0D,1.0D,32.0D);
        SWAP_RANGE=b.comment("交换卷轴准星瞄准的最大射程（格）").defineInRange("swapRange",24.0D,6.0D,64.0D);
        SWAP_COOLDOWN_SECONDS=b.comment("交换卷轴成功施放后的冷却时间（秒）").defineInRange("swapCooldownSeconds",10,1,120);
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
        SHOW_SQUAD_HUD = c.comment("是否在屏幕左上角显示己方小队专属状态卡片（队友血量、护盾、方向距离与复活状态）").define("showSquadHud", true);
        c.pop();
        CLIENT_SPEC = c.build();
    }

    private PvpBattleConfig() {}
}
