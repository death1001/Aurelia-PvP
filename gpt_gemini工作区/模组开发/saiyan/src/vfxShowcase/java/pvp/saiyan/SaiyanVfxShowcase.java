package pvp.saiyan;

import com.mojang.logging.LogUtils;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import pvp.saiyan.ability.SaiyanManager;

import java.io.File;
import java.util.List;

/**
 * Opt-in 实机同构验收截图驱动（仅传 -PsaiyanVfxShowcase 时编译，正式包零混入）。
 */
public final class SaiyanVfxShowcase {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String OUT_PROP = System.getProperty(
            "saiyan.vfx.capture",
            System.getProperty("taotie.vfx.capture", "")
    );
    private static volatile String pendingShot = null;
    private static volatile CameraType desiredCam = CameraType.THIRD_PERSON_FRONT;
    private static volatile boolean finished = false;

    private SaiyanVfxShowcase() {}

    private static boolean enabled() {
        return !OUT_PROP.isBlank();
    }

    @Mod.EventBusSubscriber(modid = SaiyanMod.MODID)
    public static final class ServerDriver {
        private static int tick = -1;
        private static Husk dummy;
        private static final double PX = 0.5, PY = 160.0, PZ = 0.5;

        private static void buildStage(ServerLevel w) {
            for (int x = -18; x <= 18; x++) {
                for (int z = -12; z <= 34; z++) {
                    w.setBlockAndUpdate(new BlockPos(x, 159, z),
                            ((x + z) & 1) == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState());
                    for (int y = 160; y <= 174; y++) {
                        w.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                }
            }
            w.setDayTime(6000L);
            w.setWeatherParameters(12000, 0, false, false);
            w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, w.getServer());
            w.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, w.getServer());
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, w.getServer());
        }

        private static void resetPlayer(ServerPlayer p, float yaw, float pitch) {
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(p.serverLevel(), PX, PY, PZ, yaw, pitch);
            p.yBodyRot = yaw;
            p.yHeadRot = yaw;
            p.hurtMarked = true;
        }

        private static void ensureDummy(ServerLevel w) {
            if (dummy != null && dummy.isAlive()) dummy.discard();
            dummy = EntityType.HUSK.create(w);
            if (dummy != null) {
                dummy.setPos(0.5, PY, 12.0);
                dummy.setNoAi(true);
                dummy.setPersistenceRequired();
                w.addFreshEntity(dummy);
            }
        }

        @SubscribeEvent
        public static void onServerTick(TickEvent.ServerTickEvent e) {
            if (!enabled() || finished || e.phase != TickEvent.Phase.END) return;
            MinecraftServer s = e.getServer();
            List<ServerPlayer> players = s.getPlayerList().getPlayers();
            if (players.isEmpty()) return;
            ServerPlayer p = players.get(0);
            ServerLevel w = p.serverLevel();
            tick++;

            switch (tick) {
                case 20 -> {
                    LOG.info("[SAIYAN_SHOWCASE] Building stage & testing BASE form + HUD...");
                    p.setGameMode(GameType.SURVIVAL);
                    p.setInvulnerable(true);
                    buildStage(w);
                    resetPlayer(p, 0.0F, 0.0F);
                    ensureDummy(w);
                    desiredCam = CameraType.THIRD_PERSON_FRONT;
                    SaiyanManager.adminSetForm(p, SaiyanForm.BASE);
                    SaiyanManager.adminSetRage(p, 65);
                }
                case 36 -> pendingShot = "01_base_form_and_hud.png";

                case 45 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ1 + 100% full rage + Kamehameha...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_BACK;
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ1);
                    SaiyanManager.adminSetRage(p, 100);
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 1); // B: Kamehameha (12t charge, 24t beam)
                }
                case 63 -> pendingShot = "02_ssj1_kamehameha_fullrage.png";

                case 92 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ2 (3372 cubes) + embedded Radial Burst...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_FRONT;
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ2);
                    SaiyanManager.adminSetRage(p, 80);
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 3); // Z: Radial Burst (80t charge -> release)
                }
                case 176 -> pendingShot = "03_ssj2_radial_burst.png";

                case 195 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ3 + Dragon Fist (dragon.geo.json + aurum_glide)...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_BACK;
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ3);
                    SaiyanManager.adminSetRage(p, 90);
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 4); // X: Dragon Fist (40t pull + 34t dragon spawn)
                }
                case 276 -> pendingShot = "04_ssj3_dragon_fist.png";

                case 315 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ4 + retargeted azure_volley & fx_azure_volley...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_FRONT;
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ4);
                    SaiyanManager.adminSetRage(p, 100);
                    SaiyanManager.adminResetCooldowns(p);
                    // 触发超三 R 或超四姿态对比：先拍超四正视图 + 极限爆发红焰
                    SaiyanManager.tryCastSlot(p, 4); // X: SSJ4 Limit Break (48t kaioken -> red aura)
                }
                case 372 -> pendingShot = "05_ssj4_front_and_limit_break.png";

                case 385 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ4 + 100x Super Kamehameha...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_BACK;
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 5); // C: 100x Super Kamehameha (64t charge -> beam)
                }
                case 462 -> pendingShot = "06_ssj4_100x_kamehameha.png";

                case 495 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ3 + Prince Combo big_bang FX check...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_FRONT;
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ3);
                    SaiyanManager.adminSetRage(p, 50);
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 2); // R: Prince Combo (ki_barrage -> big_bang -> azure_volley)
                }
                case 555 -> pendingShot = "07_ssj3_big_bang_and_fx.png";

                case 575 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ4 + retargeted azure_volley pose & FX check...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_FRONT;
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ4);
                    SaiyanManager.adminSetRage(p, 75);
                    SaiyanManager.adminResetCooldowns(p);
                    // 直接演示 SSJ4 施放 azure_volley（校验 retarget.json 双肩/手腕/发型姿态）
                    var data = SaiyanManager.getData(p);
                    long now = w.getGameTime();
                    data.action = SaiyanAction.RELEASE;
                    data.animClip = SaiyanAction.CLIP_AZURE_VOLLEY;
                    data.fxLayer = SaiyanAction.FX_AZURE_VOLLEY;
                    data.actionStartTick = now;
                    data.actionEndTick = now + 71;
                    data.seq++;
                    SaiyanManager.broadcastSnapshot(p, false);
                }
                case 602 -> pendingShot = "08_ssj4_azure_volley_retarget.png";

                case 620 -> {
                    LOG.info("[SAIYAN_SHOWCASE] Complete! Requesting client exit.");
                    finished = true;
                }
                default -> {}
            }
        }
    }

    @Mod.EventBusSubscriber(modid = SaiyanMod.MODID, value = Dist.CLIENT)
    public static final class ClientDriver {
        @SubscribeEvent
        public static void onRenderTick(TickEvent.RenderTickEvent e) {
            if (!enabled() || e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;

            if (mc.options.getCameraType() != desiredCam) {
                mc.options.setCameraType(desiredCam);
            }

            String shot = pendingShot;
            if (shot != null) {
                pendingShot = null;
                File outDir = new File(OUT_PROP);
                outDir.mkdirs();
                Screenshot.grab(outDir, shot, mc.getMainRenderTarget(), msg ->
                        LOG.info("[SAIYAN_SHOWCASE] Saved {} -> {}", shot, msg.getString()));
            }

            if (finished) {
                mc.stop();
            }
        }
    }
}
