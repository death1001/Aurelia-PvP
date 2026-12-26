package pvp.whitenight;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import pvp.whitenight.entity.VesperCantorEntity;

import java.io.File;
import java.util.List;

/**
 * Opt-in 无光影同构实机验收驱动（-PwhiteNightVfxShowcase，绝不进入正式 JAR）。
 * 创意观察视角，零遮挡逐项核验一阶段沉眠态、圣裁银白剑气、剑牢、六剑归一（巨十字+羽化冲击柱）与二阶段无冕圣骸。
 */
public final class WhiteNightVfxShowcase {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String OUT_PROP = System.getProperty(
        "whitenight.vfx.capture",
        System.getProperty("taotie.vfx.capture", "")
    );
    private static volatile String pendingShot = null;
    private static volatile boolean finished = false;

    private WhiteNightVfxShowcase() {}

    private static boolean enabled() {
        return !OUT_PROP.isBlank();
    }

    @Mod.EventBusSubscriber(modid = WhiteNightMod.MOD_ID)
    public static final class ServerDriver {
        private static int tick = -1;
        private static VesperCantorEntity boss;
        private static Husk targetDummy;

        private static void buildStage(ServerLevel w) {
            for (int x = -18; x <= 18; x++) {
                for (int z = -10; z <= 26; z++) {
                    w.setBlockAndUpdate(new BlockPos(x, 159, z),
                        ((x + z) & 1) == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState());
                    for (int y = 160; y <= 174; y++) {
                        w.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                }
            }
            w.setDayTime(13200L); // 清朗黄昏，既能看清银甲细节又能凸显二阶段紫金发光蒙版
            w.setWeatherParameters(100000, 0, false, false);
            w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, w.getServer());
            w.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, w.getServer());
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, w.getServer());
        }

        private static void placePlayer(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(p.serverLevel(), x, y, z, yaw, pitch);
            p.hurtMarked = true;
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
                    LOG.info("[WHITENIGHT_SHOWCASE] Setting up clear stage and spawning dormant Vesper Cantor...");
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    buildStage(w);

                    p.getInventory().clearContent();
                    p.getInventory().setItem(0, new ItemStack(WhiteNightMod.VESPER_CANTOR_SPAWN_EGG.get()));
                    p.getInventory().selected = 0;
                    p.inventoryMenu.broadcastChanges();

                    boss = WhiteNightMod.VESPER_CANTOR.get().create(w);
                    if (boss != null) {
                        boss.moveTo(0.5, 160.0, 9.0, 180.0F, 0.0F);
                        boss.yBodyRot = 180.0F;
                        boss.yHeadRot = 180.0F;
                        boss.setHomePos(new Vec3(0.5, 160.0, 9.0));
                        w.addFreshEntity(boss);
                    }
                    // 无遮挡正面平视：完整展示三格原型与 6.157 格展开巨剑翼
                    placePlayer(p, 0.5, 161.6, 1.8, 0.0F, 4.0F);
                }
                case 36 -> pendingShot = "01_phase1_dormant_front.png";
                case 45 -> {
                    // 放入目标假人，触发圣裁并在第 35t 侧前方拍摄银白剑气波
                    targetDummy = EntityType.HUSK.create(w);
                    if (targetDummy != null) {
                        targetDummy.setPos(0.5, 160.0, 2.5);
                        targetDummy.setNoAi(true);
                        targetDummy.setInvulnerable(true);
                        targetDummy.setPersistenceRequired();
                        w.addFreshEntity(targetDummy);
                    }
                    if (boss != null) {
                        boss.teleportTo(0.5, 160.0, 9.0);
                        boss.yBodyRot = 180.0F;
                        boss.yHeadRot = 180.0F;
                        boss.debugTriggerSkill("holy_verdict", targetDummy);
                    }
                    placePlayer(p, -6.2, 162.8, 4.5, -72.0F, 12.0F);
                }
                case 81 -> pendingShot = "02_holy_verdict_silver_wave.png";
                case 96 -> {
                    // 触发剑牢：高位 3/4 俯拍，Boss 与六边形剑牢同框且零双显
                    if (boss != null) {
                        boss.teleportTo(0.5, 160.0, 11.5);
                        boss.yBodyRot = 180.0F;
                        boss.yHeadRot = 180.0F;
                        boss.debugTriggerSkill("sword_prison", targetDummy);
                    }
                    placePlayer(p, -9.2, 166.0, -3.0, -40.0F, 26.0F);
                }
                case 140 -> pendingShot = "03_sword_prison_hex_cage.png";
                case 205 -> {
                    // 触发六剑归一：拉远广角同框展示高空巨型十字与 5 格地面预警
                    if (boss != null) {
                        boss.teleportTo(0.5, 160.0, 12.0);
                        boss.yBodyRot = 180.0F;
                        boss.yHeadRot = 180.0F;
                        boss.debugTriggerSkill("sword_convergence", targetDummy);
                    }
                    placePlayer(p, -10.8, 164.5, -5.0, -38.0F, 8.0F);
                }
                case 257 -> pendingShot = "04_sword_convergence_cross.png";
                case 276 -> pendingShot = "05_sword_convergence_impact.png";
                case 325 -> {
                    // 移除假人，正面无遮挡拍摄二阶段「无冕圣骸」金白眼缝/胸纹与浅紫发光蒙版
                    if (targetDummy != null) {
                        targetDummy.discard();
                        targetDummy = null;
                    }
                    if (boss != null) {
                        boss.teleportTo(0.5, 160.0, 9.0);
                        boss.yBodyRot = 180.0F;
                        boss.yHeadRot = 180.0F;
                        boss.debugTriggerSkill("phase_transition", null);
                    }
                    placePlayer(p, 0.5, 161.6, 1.8, 0.0F, 4.0F);
                }
                case 384 -> pendingShot = "06_phase2_uncrowned_front.png";
                case 396 -> {
                    LOG.info("[WHITENIGHT_SHOWCASE] Complete! Requesting client exit.");
                    finished = true;
                }
                default -> {}
            }
        }
    }

    @Mod.EventBusSubscriber(modid = WhiteNightMod.MOD_ID, value = Dist.CLIENT)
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
                    LOG.info("[WHITENIGHT_SHOWCASE] Saved {} -> {}", shot, msg.getString()));
            }

            if (finished) {
                mc.stop();
            }
        }
    }
}
