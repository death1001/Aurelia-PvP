package pvp.pvpbattle;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class PvpBattleConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    static final ForgeConfigSpec.DoubleValue CUPID_CHANCE;
    static final ForgeConfigSpec.BooleanValue HOLY_BELL_ENABLED;
    static final ForgeConfigSpec.BooleanValue STATS_ENABLED;
    static final ForgeConfigSpec.IntValue STATS_RETAIN;
    static final ForgeConfigSpec.ConfigValue<String> STATS_REVISION;
    public static final ForgeConfigSpec.BooleanValue ALLOW_MAP_TELEPORT;
    static final ForgeConfigSpec.IntValue AIR_FIRST,AIR_MIN,AIR_MAX,AIR_NOTICE,AIR_LOCK,AIR_LIFE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Double>> JUDGMENT_BOUNDS, JUDGMENT_SPAWNS;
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
    public static final ForgeConfigSpec.BooleanValue AUTO_ATTACH_ON_ELIMINATION;
    public static final ForgeConfigSpec.BooleanValue SPECTATE_ALLOW_ANY_ALIVE;
    public static final ForgeConfigSpec.BooleanValue SPECTATE_ALLOW_FREE_ROAM;
    public static final ForgeConfigSpec.IntValue SPECTATE_DEATH_LINGER_TICKS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> WAIT_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> SHRINK_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Double>> TARGET_RADII;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Double>> STORM_DPS;

    public static final ForgeConfigSpec CLIENT_SPEC;
    static final ForgeConfigSpec.BooleanValue SHOW_DANGER,SHOW_FRIENDLY_DANGER,SHOW_DEFENSE_RESULT;
    static final ForgeConfigSpec.DoubleValue ALLY_VFX_OPACITY;
    public static final ForgeConfigSpec.IntValue SIDEBAR_OFFSET_X;
    public static final ForgeConfigSpec.IntValue SIDEBAR_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue SIDEBAR_SCALE;
    public static final ForgeConfigSpec.IntValue KILL_BOARD_MAX_ROWS;
    public static final ForgeConfigSpec.BooleanValue SHOW_TOP_DIRECTION_BAR;
    public static final ForgeConfigSpec.BooleanValue SHOW_SQUAD_HUD;
    public static final ForgeConfigSpec.DoubleValue SPECTATE_DEFAULT_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue SPECTATE_SHOULDER_SMOOTHING;
    public static final ForgeConfigSpec.BooleanValue SHOW_STORM_ON_LARGE_MAP;
    public static final ForgeConfigSpec.BooleanValue SHOW_LANDMARKS_ON_LARGE_MAP;
    public static final ForgeConfigSpec.BooleanValue AUTO_SEED_AURELIA_MAP_CACHE;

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

        b.push("holyBell");
        HOLY_BELL_ENABLED=b.comment("White Night Holy Bell reward/field; disabling dissolves active fields and prevents new rewards/use.").define("enabled",true);
        b.pop();
        b.push("statistics");
        STATS_ENABLED=b.comment("Anonymous match statistics; false disables collection. No network telemetry.").define("enabled",true);
        STATS_RETAIN=b.comment("Maximum retained local match files; applies when the next writer starts.").defineInRange("retainMatches",100,5,200);
        STATS_REVISION=b.comment("Change when balancing gameplay with unchanged mod versions.").define("balanceRevision","baseline-20261230",o->o instanceof String x&&x.matches("[A-Za-z0-9_.-]{1,48}"));
        b.pop();

        b.push("mapTeleport");
        ALLOW_MAP_TELEPORT=b.comment("Allow FTB Chunks map/waypoint teleport (native OP requirements still apply). Default false; no effect on commands, scrolls or arenas.").define("allowFtbChunksTeleport",false);
        b.pop();
        b.push("airdrop");
        CUPID_CHANCE=b.comment("Chance to award the one per-round Cupid arrow on an opened drop.").defineInRange("cupidArrowChance",0.30D,0.0D,1.0D);
        AIR_FIRST=b.comment("Seconds from match start to first landing (before arena search delays).").defineInRange("firstLandingSeconds",300,10,3600);
        AIR_MIN=b.defineInRange("intervalMinSeconds",240,10,3600); AIR_MAX=b.defineInRange("intervalMaxSeconds",360,10,3600);
        AIR_NOTICE=b.defineInRange("previewSeconds",30,4,180); AIR_LOCK=b.defineInRange("lockSeconds",8,1,300); AIR_LIFE=b.defineInRange("openLifetimeSeconds",120,10,1800);
        b.pop();
        b.push("royalJudgment");
        JUDGMENT_BOUNDS=b.comment("Outer protective shell then usable inside AABB: minX,minY,minZ,maxX,maxY,maxZ.")
            .defineListAllowEmpty("bounds",()->List.of(14652d,-36d,-2180d,14693d,-18d,-2139d,14656d,-34d,-2176d,14689d,-21d,-2143d),o->o instanceof Number n&&Double.isFinite(n.doubleValue()));
        JUDGMENT_SPAWNS=b.comment("King and hunter standing spawns (x,y,z each), same overworld.")
            .defineListAllowEmpty("spawns",()->List.of(14660.5d,-34d,-2159.5d,14684.5d,-34d,-2159.5d),o->o instanceof Number n&&Double.isFinite(n.doubleValue()));
        b.pop();
        b.push("spectate");
        AUTO_ATTACH_ON_ELIMINATION = b.comment("淘汰进入旁观模式后是否自动附着到存活玩家背后观战").define("autoAttachOnElimination", true);
        SPECTATE_ALLOW_ANY_ALIVE = b.comment("是否允许淘汰后立即切换观战全场任意存活玩家（false 时有存活队友仅限观战队友，全队团灭后解锁全场）").define("allowAnyAlive", true);
        SPECTATE_ALLOW_FREE_ROAM = b.comment("是否允许观战者按 Shift 脱离附着进入自由飞行观战").define("allowFreeRoam", true);
        SPECTATE_DEATH_LINGER_TICKS = b.comment("被观战目标阵亡/离线后停留缓冲 tick 数（20 tick = 1 秒），随后自动切下一位存活玩家").defineInRange("deathLingerTicks", 20, 0, 100);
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

        c.push("spectate");
        SPECTATE_DEFAULT_DISTANCE = c.comment("附着观战默认后置相机距离（格，滚轮可在 2.5~7.0 间动态调节）").defineInRange("defaultDistance", 4.2D, 2.5D, 7.0D);
        SPECTATE_SHOULDER_SMOOTHING = c.comment("过肩跟随模式下镜头转向平滑系数（越大跟手越快，越小越柔和防晕）").defineInRange("shoulderSmoothing", 10.0D, 2.0D, 30.0D);
        c.pop();

        c.push("map");
        SHOW_STORM_ON_LARGE_MAP = c.comment("是否在 FTB Chunks M 键大地图上实时显示毒圈遮罩、当前毒圈、下圈预告与进圈指引线").define("showStormOnLargeMap", true);
        SHOW_LANDMARKS_ON_LARGE_MAP = c.comment("是否在 FTB Chunks M 键大地图上标注奥瑞利亚城墙边界、白昼圣殿、BOSS 刷新点、六大标志战区与城门").define("showLandmarksOnLargeMap", true);
        AUTO_SEED_AURELIA_MAP_CACHE = c.comment("新玩家进入奥瑞利亚世界时是否自动注入预探索完整大地图缓存（免去手动跑图）").define("autoSeedAureliaMapCache", true);
        c.pop();
        c.push("combatReadability");
        SHOW_DANGER=c.comment("Show authoritative dangerous cast boundary, independent of the original VFX.").define("showWarnings",true);
        SHOW_FRIENDLY_DANGER=c.comment("Show faint blue friendly outlines when authorized by the skill.").define("showFriendlyWarnings",false);
        SHOW_DEFENSE_RESULT=c.comment("Show confirmed defense result under crosshair.").define("showDefenseResult",true);
        ALLY_VFX_OPACITY=c.comment("Opacity of optional ally VFX layers; confirmed roster and same dimension only.").defineInRange("allyVfxOpacity",0.4D,0.15D,1D);
        c.pop();
        CLIENT_SPEC = c.build();
    }

    private PvpBattleConfig() {}
}


