package pvp.zulantitan;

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
import pvp.zulantitan.entity.ZulanSatelliteEntity;
import pvp.zulantitan.entity.ZulanTitanEntity;

import java.io.File;
import java.util.List;

/**
 * Opt-in 实机视觉验收驱动（仅在 -PzulanVfxShowcase 构建时编译，绝不进入正式 JAR）。
 */
public final class ZulanVfxShowcase {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String OUT_PROP = System.getProperty(
        "zulan.vfx.capture",
        System.getProperty("taotie.vfx.capture", "")
    );
    private static volatile String pendingShot = null;
    private static volatile boolean finished = false;

    private ZulanVfxShowcase() {}

    private static boolean enabled() {
        return !OUT_PROP.isBlank();
    }

    @Mod.EventBusSubscriber(modid = ZulanTitanMod.MOD_ID)
    public static final class ServerDriver {
        private static int tick = -1;
        private static ZulanTitanEntity boss;
        private static Husk dummy;
        private static final double BX = 0.5, BY = 160.0, BZ = 11.5;
        private static final double PX = 0.5, PY = 162.5, PZ = -1.5;

        private static void buildStage(ServerLevel w) {
            for (int x = -20; x <= 20; x++) {
                for (int z = -12; z <= 30; z++) {
                    w.setBlockAndUpdate(new BlockPos(x, 159, z),
                        ((x + z) & 1) == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState());
                    for (int y = 160; y <= 172; y++) {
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

        private static void positionCameraPlayer(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(p.serverLevel(), x, y, z, yaw, pitch);
            p.hurtMarked = true;
        }

        private static void anchorBoss(ServerLevel w) {
            if (boss == null || !boss.isAlive()) {
                boss = ZulanTitanMod.ZULAN_TITAN.get().create(w);
                if (boss == null) return;
                boss.moveTo(BX, BY, BZ, 180.0F, 0.0F);
                boss.yBodyRot = 180.0F;
                boss.yHeadRot = 180.0F;
                boss.setHomePos(new Vec3(BX, BY, BZ));
                w.addFreshEntity(boss);
            } else {
                boss.setDeltaMovement(Vec3.ZERO);
                boss.moveTo(BX, BY, BZ, 180.0F, 0.0F);
                boss.yBodyRot = 180.0F;
                boss.yHeadRot = 180.0F;
            }
        }

        private static void clearSatellites(ServerLevel w) {
            for (ZulanSatelliteEntity s : w.getEntitiesOfClass(ZulanSatelliteEntity.class, boss.getBoundingBox().inflate(48.0))) {
                s.discard();
            }
        }

        private static void resetDummy(ServerLevel w) {
            if (dummy != null && dummy.isAlive()) dummy.discard();
            dummy = EntityType.HUSK.create(w);
            if (dummy != null) {
                dummy.setPos(0.5, BY, 4.0);
                dummy.setNoAi(true);
                dummy.setInvulnerable(true);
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
                    LOG.info("[ZULAN_SHOWCASE] Building stage & spawning dormant Zulan Titan...");
                    p.setGameMode(GameType.SURVIVAL);
                    p.setInvulnerable(true);
                    p.getAbilities().mayfly = true;
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    buildStage(w);
                    positionCameraPlayer(p, PX, PY, PZ, 0.0F, 12.0F);
                    anchorBoss(w);
                }
                case 36 -> pendingShot = "01_dormant_neutral.png";
                case 45 -> {
                    // 生存玩家攻击本体 -> 真实触发从沉眠中立进入敌对唤醒 + 蓝环扫描 + Boss 血条！
                    LOG.info("[ZULAN_SHOWCASE] Player attacks Boss -> wake_alert hostile transition");
                    positionCameraPlayer(p, PX, PY, PZ, 0.0F, 12.0F);
                    if (boss != null) {
                        boss.hurt(w.damageSources().playerAttack(p), 20.0F);
                    }
                }
                case 51 -> pendingShot = "02_wake_alert_hostile.png";
                case 98 -> {
                    // 01 破阵冲锋（水平 Mach 激波锥 + 推进尾流）
                    anchorBoss(w);
                    positionCameraPlayer(p, -8.5, 163.5, 4.5, -52.0F, 14.0F);
                    if (boss != null) boss.debugTriggerSkill("charge_dash", null);
                }
                case 113 -> pendingShot = "03_skill_charge_dash.png";
                case 145 -> {
                    // 02 震地重拳（蓝色 100% 贴地六角震波 + 立体冲击墙）
                    anchorBoss(w);
                    positionCameraPlayer(p, PX, 165.5, -4.5, 0.0F, 22.0F);
                    if (boss != null) boss.debugTriggerSkill("ground_punch", null);
                }
                case 174 -> {
                    positionCameraPlayer(p, PX, 165.5, -4.5, 0.0F, 22.0F);
                    pendingShot = "04_skill_ground_punch_blue.png";
                }
                case 205 -> {
                    // 03 光束扫荡（高饱和实芯 3D 体积激光）
                    anchorBoss(w);
                    positionCameraPlayer(p, -5.0, 164.5, -1.5, -20.0F, 16.0F);
                    if (boss != null) boss.debugTriggerSkill("light_sweep", null);
                }
                case 238 -> pendingShot = "05_skill_light_sweep.png";
                case 292 -> {
                    // 04 引力牵引（场域六角阵 + 漏斗 + 掌心光束 + 重击爆发）
                    anchorBoss(w);
                    resetDummy(w);
                    positionCameraPlayer(p, PX, 166.5, -5.5, 0.0F, 24.0F);
                    if (boss != null) boss.debugTriggerSkill("gravity_pull", dummy);
                }
                case 308 -> {
                    positionCameraPlayer(p, PX, 166.5, -5.5, 0.0F, 24.0F);
                    pendingShot = "06a_skill_gravity_pull.png";
                }
                case 348 -> {
                    positionCameraPlayer(p, PX, 166.5, -5.5, 0.0F, 24.0F);
                    pendingShot = "06b_skill_gravity_slam.png";
                }
                case 382 -> {
                    // 05 浮游单元部署 + 4 球环绕
                    if (dummy != null && dummy.isAlive()) dummy.discard();
                    anchorBoss(w);
                    positionCameraPlayer(p, PX, 164.5, -3.5, 0.0F, 15.0F);
                    if (boss != null) boss.debugTriggerSkill("deploy_orbs", p);
                }
                case 422 -> {
                    positionCameraPlayer(p, PX, 164.5, -3.5, 0.0F, 15.0F);
                    pendingShot = "07_skill_deploy_orbs.png";
                }
                case 450 -> {
                    // 终极技能：协议失控（红核开甲 + 熔岩尖刺过载爆发）
                    anchorBoss(w);
                    clearSatellites(w);
                    positionCameraPlayer(p, PX, 164.8, -3.5, 0.0F, 17.0F);
                    if (boss != null) boss.debugTriggerSkill("overload", null);
                }
                case 458 -> {
                    positionCameraPlayer(p, PX, 164.8, -3.5, 0.0F, 17.0F);
                    pendingShot = "08_overload_crimson.png";
                }
                case 488 -> {
                    // 过载强化震地重拳（红炽六角震波）
                    anchorBoss(w);
                    positionCameraPlayer(p, PX, 165.5, -4.5, 0.0F, 22.0F);
                    if (boss != null) boss.debugTriggerSkill("ground_punch", null);
                }
                case 517 -> {
                    positionCameraPlayer(p, PX, 165.5, -4.5, 0.0F, 22.0F);
                    pendingShot = "09_overload_ground_punch_red.png";
                }
                case 545 -> {
                    // 宕机露核（琥珀色开甲） + 自适应装甲六角护盾
                    anchorBoss(w);
                    positionCameraPlayer(p, PX, 163.5, 0.0, 0.0F, 11.0F);
                    if (boss != null) boss.debugTriggerSkill("exposed", null);
                }
                case 562 -> {
                    positionCameraPlayer(p, PX, 163.5, 0.0, 0.0F, 11.0F);
                    if (boss != null) boss.debugTriggerSkill("adaptive", null);
                }
                case 566 -> {
                    positionCameraPlayer(p, PX, 163.5, 0.0, 0.0F, 11.0F);
                    pendingShot = "10_exposed_amber_adaptive_shield.png";
                }
                case 588 -> {
                    LOG.info("[ZULAN_SHOWCASE] Complete! Requesting client exit.");
                    finished = true;
                }
                default -> {}
            }
        }
    }

    @Mod.EventBusSubscriber(modid = ZulanTitanMod.MOD_ID, value = Dist.CLIENT)
    public static final class ClientDriver {
        @SubscribeEvent
        public static void onRenderTick(TickEvent.RenderTickEvent e) {
            if (!enabled() || e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;

            if (mc.options.getCameraType() != CameraType.FIRST_PERSON) {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }

            String shot = pendingShot;
            if (shot != null) {
                pendingShot = null;
                File outDir = new File(OUT_PROP);
                outDir.mkdirs();
                Screenshot.grab(outDir, shot, mc.getMainRenderTarget(), msg ->
                    LOG.info("[ZULAN_SHOWCASE] Saved {} -> {}", shot, msg.getString()));
            }

            if (finished) {
                mc.stop();
            }
        }
    }
}
