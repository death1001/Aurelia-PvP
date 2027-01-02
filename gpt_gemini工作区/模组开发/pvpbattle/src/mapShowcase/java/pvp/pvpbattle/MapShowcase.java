package pvp.pvpbattle;

import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.gui.RegionMapPanel;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftblibrary.ui.ScreenWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.io.File;
import java.lang.reflect.Field;
import java.util.List;

/**
 * 仅在 `-PmapShowcase` 显式开关下编译的实机工具与验收驱动（正式包零混入）：
 * 1) `-Dpvpbattle.map.fillgaps=true`：在奥瑞利亚隔离副本中自动飞掠 11 处地图缺口点位，让 FTB Chunks 原生补齐 100% 地表缓存；
 * 2) 默认验收模式（`-Dtaotie.vfx.capture=<dir>`）：在空 local/ftbchunks/data 沙盒下验证新玩家自动注图 + M 键地图毒圈/预告/指引线/城墙/地标完整实机渲染。
 */
@Mod.EventBusSubscriber(modid = PvpBattleMod.MOD_ID, value = Dist.CLIENT)
public final class MapShowcase {
    private static final boolean FILL_GAPS = Boolean.getBoolean("pvpbattle.map.fillgaps");
    private static final String OUT = System.getProperty("taotie.vfx.capture", "");

    private static final double[][] GAP_POINTS = {
        {13512.0, -2584.0},
        {13540.0, -1860.0},
        {13696.0, -1864.0},
        {13940.0, -3130.0},
        {13896.0, -1560.0},
        {14460.0, -1740.0},
        {14820.0, -2252.0},
        {15090.0, -2690.0}
    };

    private static volatile String pendingShot = null;
    private static volatile Runnable pendingClientAction = null;
    private static volatile boolean finished = false;
    private static int tick = -40;

    private MapShowcase() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getPlayerCount() == 0) return;
        if (!FILL_GAPS && OUT.isBlank()) return;

        ServerPlayer sp = event.getServer().getPlayerList().getPlayers().get(0);
        ServerLevel level = sp.serverLevel();
        tick++;

        if (FILL_GAPS) {
            runFillGapsStep(sp, level);
            return;
        }
        runVerifyStep(sp, level);
    }

    private static void runFillGapsStep(ServerPlayer sp, ServerLevel level) {
        if (tick == 10) {
            sp.setGameMode(GameType.SPECTATOR);
            level.setDayTime(6000);
        }
        int stepTicks = 60;
        if (tick >= 20 && (tick - 20) % stepTicks == 0) {
            int idx = (tick - 20) / stepTicks;
            if (idx < GAP_POINTS.length) {
                double gx = GAP_POINTS[idx][0];
                double gz = GAP_POINTS[idx][1];
                sp.teleportTo(level, gx, 220.0, gz, 0.0F, 90.0F);
                sp.setDeltaMovement(Vec3.ZERO);
                System.out.println("[MAP_GAPFILL] Hop " + (idx + 1) + "/" + GAP_POINTS.length + " -> (" + gx + ", " + gz + ")");
            } else if (idx == GAP_POINTS.length) {
                System.out.println("[MAP_GAPFILL] All hops done, flushing FTB Chunks map cache...");
                pendingClientAction = () -> MapManager.getInstance().ifPresent(mgr -> {
                    mgr.updateAllRegions(true);
                    mgr.saveAllRegions();
                    System.out.println("[MAP_GAPFILL] Saved all regions for serverId=" + mgr.getServerId());
                });
            } else if (idx == GAP_POINTS.length + 2) {
                pendingClientAction = () -> MapManager.getInstance().ifPresent(MapManager::saveAllRegions);
                finished = true;
            }
        }
    }

    private static void runVerifyStep(ServerPlayer sp, ServerLevel level) {
        switch (tick) {
            case 15 -> {
                sp.setGameMode(GameType.SPECTATOR);
                sp.teleportTo(level, ArenaBounds.HALL_SPAWN_X, 160.0, ArenaBounds.HALL_SPAWN_Z, 0.0F, 45.0F);
                sp.setDeltaMovement(Vec3.ZERO);
            }
            case 80 -> {
                // 等待自动注图完成，然后打开 M 键大地图，居中到奥瑞利亚中心，设为全图总览缩放
                pendingClientAction = () -> {
                    MapDimension dim = MapManager.getInstance()
                        .map(m -> m.getDimension(Level.OVERWORLD))
                        .orElse(null);
                    int regCount = dim == null ? 0 : dim.getRegions().size();
                    System.out.println("[MAP_VERIFY] Auto-seeded Overworld regions count = " + regCount);
                    if (regCount < 20) {
                        throw new AssertionError("Expected auto-seeded Aurelia map (>=20 regions), got " + regCount);
                    }
                    pressMOpen();
                };
            }
            case 95 -> {
                pendingClientAction = () -> setMapView(14304.0D, -2352.0D, 32);
            }
            case 175 -> {
                // 截图 1：等待全 26 个区域纹理异步解码完成，展示非对局状态下的完整预探索奥瑞利亚地图 + 城墙 + 白昼圣殿 + 六大地标
                pendingShot = "01_idle_full_aurelia_map.png";
            }
            case 185 -> {
                // 推送第 2 圈待缩圈状态（玩家在白昼圣殿，处于下圈外，展示毒圈外遮罩、当前圈、下圈虚线、进圈指引线）
                sendBattlePacket(sp, BattleManager.MODE_WAITING, 2, 5, 1100, true,
                    14340.0D, -2380.0D, 760.0D,
                    14520.0D, -2640.0D, 380.0D, 1.0D);
                pendingClientAction = () -> setMapView(14304.0D, -2352.0D, 32);
            }
            case 200 -> {
                pendingShot = "02_waiting_phase2_overview.png";
            }
            case 210 -> {
                // 推送第 3 圈缩圈中状态 + 放大一档（zoom=64），居中偏东北同时囊括白夜圣骸骑士 BOSS 竞技场
                sendBattlePacket(sp, BattleManager.MODE_SHRINKING, 3, 5, 1600, false,
                    14460.0D, -2580.0D, 420.0D,
                    14277.0D, -2831.0D, 180.0D, 2.0D);
                pendingClientAction = () -> setMapView(14450.0D, -2760.0D, 64);
            }
            case 225 -> {
                pendingShot = "03_shrinking_phase3_zoomed_north_boss.png";
            }
            case 235 -> {
                // 放大查看南侧祖蓝泰坦 BOSS 竞技场 + 商贸小镇 + 南门
                pendingClientAction = () -> setMapView(14320.0D, -1620.0D, 64);
            }
            case 250 -> {
                pendingShot = "04_south_zulan_boss_zoomed.png";
            }
            case 260 -> {
                // 推送终局闭合状态，验证全域暗红毒圈遮罩 + 状态卡 + 全图双 BOSS 标注
                sendBattlePacket(sp, BattleManager.MODE_FINAL_CLOSED, 5, 5, 0, false,
                    14277.0D, -2831.0D, 0.0D,
                    14277.0D, -2831.0D, 0.0D, 6.0D);
                pendingClientAction = () -> setMapView(14304.0D, -2352.0D, 32);
            }
            case 275 -> {
                pendingShot = "05_final_closed_storm.png";
            }
            case 286 -> {sendBattlePacket(sp,BattleManager.MODE_IDLE,0,0,0,false,0,0,0,0,0,0,0);pendingClientAction=()->setMapView(13824.5,-2847.5,256);}
            case 300 -> pendingShot="06_ember_ground_markers.png";
            case 305 -> pendingClientAction=MapShowcase::pressMClose;
            case 315 -> {var k=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new net.minecraft.resources.ResourceLocation("aurelia","training_ground"));var target=sp.server.getLevel(k);if(target==null)throw new AssertionError("missing fixture dimension");sp.teleportTo(target,408.5,231,73.5,0,0);}
            case 340 -> pendingClientAction=()->{gui(2);pressMOpen();setMapView(115,-30,128);assertDim("aurelia:training_ground");};
            case 355 -> pendingShot="07_training_gui2_overview.png";
            case 365 -> pendingClientAction=()->{gui(3);setMapView(408,0,256);assertDim("aurelia:training_ground");};
            case 380 -> pendingShot="08_academy_gui3.png";
            case 385 -> pendingClientAction=()->{gui(4);setMapView(0,2,128);assertDim("aurelia:training_ground");};
            case 400 -> pendingShot="09_training_gui4.png";
            case 405 -> pendingClientAction=MapShowcase::pressMClose;
            case 415 -> sp.teleportTo(sp.server.getLevel(Level.NETHER),0,70,0,0,0);
            case 440 -> pendingClientAction=()->{gui(2);pressMOpen();assertDim("minecraft:the_nether");};
            case 455 -> pendingShot="10_nether_native_map.png";
            case 465 -> pendingClientAction=MapShowcase::pressMClose;
            case 470 -> finished = true;
        }
    }

    private static void pressMOpen(){
        var mc=Minecraft.getInstance();dev.ftb.mods.ftbchunks.client.FTBChunksClient.INSTANCE.keyPressed(mc,77,0,1,0);
        if(!(mc.screen instanceof ScreenWrapper sw && sw.getGui() instanceof LargeMapScreen))throw new AssertionError("native M failed: "+mc.screen);
    }
    private static void pressMClose(){
        var mc=Minecraft.getInstance();mc.screen.keyPressed(77,0,0);
        if(mc.screen instanceof ScreenWrapper sw && sw.getGui() instanceof LargeMapScreen)throw new AssertionError("M did not close");
    }
    private static void assertDim(String want){var mc=Minecraft.getInstance();var m=(LargeMapScreen)((ScreenWrapper)mc.screen).getGui();if(!m.currentDimension().location().toString().equals(want))throw new AssertionError("wrong dim "+m.currentDimension());System.out.println("[MAP_VERIFY] "+want+" gui="+mc.options.guiScale().get()+" actualScale="+mc.getWindow().getGuiScale()+" player="+mc.player.blockPosition());}
    private static void gui(int scale){var mc=Minecraft.getInstance();mc.options.guiScale().set(scale);mc.resizeDisplay();}
    private static void setMapView(double centerBlockX, double centerBlockZ, int targetZoom) {
        Minecraft mc = Minecraft.getInstance();
        LargeMapScreen map = null;
        if (mc.screen instanceof ScreenWrapper sw && sw.getGui() instanceof LargeMapScreen existing) {
            map = existing;
        } else {
            LargeMapScreen.openMap();
            if (mc.screen instanceof ScreenWrapper sw2 && sw2.getGui() instanceof LargeMapScreen opened) {
                map = opened;
            }
        }
        if (map == null) {
            throw new AssertionError("LargeMapScreen failed to open");
        }
        try {
            Field fZoom = LargeMapScreen.class.getDeclaredField("zoom");
            fZoom.setAccessible(true);
            fZoom.setInt(map, targetZoom);

            Field fPanel = LargeMapScreen.class.getDeclaredField("regionPanel");
            fPanel.setAccessible(true);
            RegionMapPanel panel = (RegionMapPanel) fPanel.get(map);
            panel.alignWidgets();
            panel.scrollTo(centerBlockX / 512.0D, centerBlockZ / 512.0D);
        } catch (Throwable t) {
            throw new RuntimeException("Failed configuring LargeMapScreen view", t);
        }
    }

    private static void sendBattlePacket(ServerPlayer sp, int mode, int phase, int maxPhases, int ticksRem,
                                         boolean respawnAllowed, double curX, double curZ, double curR,
                                         double nextX, double nextZ, double nextR, double dps) {
        PvpBattleMod.S2CSyncBattlePacket pkt = new PvpBattleMod.S2CSyncBattlePacket(
            mode, phase, maxPhases, ticksRem, respawnAllowed,
            curX, curZ, curR, nextX, nextZ, nextR, dps,
            8, 2, 2, 2, 2, 2, "",
            List.of(), List.of(), 1, List.of(), 0, 0, false
        );
        PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(() -> sp), pkt);
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!FILL_GAPS && OUT.isBlank()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        Runnable act = pendingClientAction;
        if (act != null) {
            pendingClientAction = null;
            act.run();
        }

        String shot = pendingShot;
        if (shot != null && !OUT.isBlank()) {
            pendingShot = null;
            File outDir = new File(OUT);
            outDir.mkdirs();
            Screenshot.grab(outDir, shot, mc.getMainRenderTarget(), msg -> {});
            System.out.println("[MAP_VERIFY] Captured " + shot);
        }

        if (finished) {
            finished = false;
            System.out.println("[MAP_VERIFY] Shutting down cleanly...");
            if (FILL_GAPS) {
                MapManager.getInstance().ifPresent(MapManager::saveAllRegions);
                MapManager.shutdown();
            }
            mc.stop();
        }
    }
}
