package pvp.taotie;

import com.mojang.logging.LogUtils;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import pvp.classskills.ClassSkillsMod;

/**
 * Opt-in in-game VFX screenshot capture harness (-PtaotieVfxShowcase + -Dtaotie.vfx.capture=<dir>).
 * Never packaged into the player-facing release JAR.
 */
public final class TaotieVfxShowcase {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String OUT_PROP = System.getProperty("taotie.vfx.capture", "");
    private static volatile String pendingShot = null;
    private static volatile boolean wantFirstPerson = false;
    private static volatile boolean finished = false;

    private TaotieVfxShowcase() {}

    // Optional real-client grip regression; never present in the release jar.
    private static final boolean CLAWS = Boolean.getBoolean("taotie.qa.claws");
    private static volatile boolean sprintProbe = false;
    private static void clawStage(ServerPlayer p, ServerLevel world) {
        var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(p);
        switch (ServerDriver.tick) {
            case 12 -> { ServerDriver.buildStage(world); p.setGameMode(GameType.SURVIVAL); ServerDriver.placePlayer(p, 0, 3); }
            case 30 -> { p.getInventory().clearContent(); p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TaotieMod.MORPHER.get())); p.getMainHandItem().use(world,p,InteractionHand.MAIN_HAND); ServerDriver.holdClaw(p); }
            case 50 -> { if (patch != null) patch.toVanillaMode(true); }
            case 85 -> pendingShot = "01_vanilla_front.png";
            case 98 -> wantFirstPerson = true;
            case 109 -> pendingShot = "02_vanilla_first.png";
            case 118 -> { wantFirstPerson = false; if (patch != null) patch.toEpicFightMode(true); }
            case 143 -> pendingShot = "03_epic_front.png";
            case 157 -> { if(patch != null) patch.playAnimationSynchronized(yesman.epicfight.gameasset.Animations.FIST_AUTO2,0); }
            case 161 -> pendingShot = "04_epic_strike.png";
            case 181 -> sprintProbe = true;
            case 193 -> pendingShot = "05_epic_run.png";
            case 202 -> { sprintProbe=false; wantFirstPerson=true; }
            case 222 -> pendingShot = "06_epic_first.png";
            case 232 -> { p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(net.minecraft.world.item.Items.TORCH)); if (patch != null) patch.toVanillaMode(true); }
            case 246 -> pendingShot = "07_real_offhand.png";
            case 270 -> { int n=p.getInventory().countItem(TaotieMod.INFERNO_CLAW.get()); LOG.info("[CLAW_QA] transformed={} total_claws={} torch={} epic={} groundX={} groundZ={}",TaotieManager.isTransformed(p),n,p.getOffhandItem().is(net.minecraft.world.item.Items.TORCH),patch!=null,p.getX(),p.getZ()); finished=true; }
        }
    }

    private static boolean enabled() {
        return !OUT_PROP.isBlank();
    }

    @Mod.EventBusSubscriber(modid = TaotieMod.MOD_ID)
    public static final class ServerDriver {
        private static int tick = -1;
        private static final List<Husk> dummies = new ArrayList<>();
        private static final double OX = 0.5, OY = 160.0, OZ = 0.5;

        private static void buildStage(ServerLevel w) {
            for (int x = -14; x <= 14; x++) {
                for (int z = -8; z <= 22; z++) {
                    w.setBlockAndUpdate(new BlockPos(x, 159, z),
                        ((x + z) & 1) == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState());
                    for (int y = 160; y <= 167; y++) {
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

        private static void resetDummies(ServerLevel w) {
            for (Husk h : dummies) {
                if (h.isAlive()) h.discard();
            }
            dummies.clear();
            double[][] coords = { { 0.5, 5.5 }, { -2.2, 6.2 }, { 2.4, 6.0 } };
            for (double[] c : coords) {
                Husk h = EntityType.HUSK.create(w);
                if (h == null) continue;
                h.setPos(c[0], OY, c[1]);
                h.setYRot(180.0F);
                h.yHeadRot = 180.0F;
                h.yBodyRot = 180.0F;
                h.setNoAi(true);
                h.setPersistenceRequired();
                h.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 1, false, true));
                h.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 1, false, true));
                h.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0, false, true));
                w.addFreshEntity(h);
                dummies.add(h);
            }
        }

        private static void placePlayer(ServerPlayer p, float yaw, float pitch) {
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(p.serverLevel(), OX, OY, OZ, yaw, pitch);
            p.hurtMarked = true;
            // Clear cooldowns for clean sequential showcase
            var pd = p.getPersistentData();
            pd.remove("taotie_cd_v");
            pd.remove("taotie_cd_b");
            pd.remove("taotie_cd_r");
            pd.remove(ClawSkills.CD_Z);
            pd.remove(ClawSkills.CD_X);
            pd.remove(ClawSkills.CD_C);
        }

        private static void holdClaw(ServerPlayer p) {
            var inv = p.getInventory();
            for (int i = 0; i < 9; i++) {
                if (inv.getItem(i).getItem() instanceof InfernoClawItem) {
                    inv.selected = i; p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(i));
                    p.inventoryMenu.broadcastChanges();
                    return;
                }
            }
            for (int i = 9; i < inv.getContainerSize(); i++) {
                if (inv.getItem(i).getItem() instanceof InfernoClawItem) {
                    ItemStack claw = inv.getItem(i);
                    ItemStack prev = inv.getItem(0);
                    inv.setItem(0, claw);
                    inv.setItem(i, prev);
                    inv.selected = 0; p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
                    p.inventoryMenu.broadcastChanges();
                    return;
                }
            }
        }

        private static void castClassSlot(ServerPlayer p, int slot) {
            try {
                Method m = ClassSkillsMod.class.getDeclaredMethod("handleCast", ServerPlayer.class, int.class, UUID.class);
                m.setAccessible(true);
                m.invoke(null, p, slot, new UUID(0, 0));
            } catch (Throwable t) {
                LOG.error("VFX showcase castClassSlot failed", t);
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

            if (CLAWS) { clawStage(p,w); return; }
            switch (tick) {
                case 20 -> {
                    LOG.info("[VFX_SHOWCASE] Building stage...");
                    p.setGameMode(GameType.SURVIVAL);
                    p.setInvulnerable(true);
                    buildStage(w);
                    placePlayer(p, 0.0F, 6.0F);
                    resetDummies(w);
                    wantFirstPerson = false;
                }
                case 40 -> {
                    // Activate Taotie morpher -> AWAKEN
                    p.getInventory().clearContent();
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TaotieMod.MORPHER.get()));
                    p.getMainHandItem().use(w, p, InteractionHand.MAIN_HAND);
                    holdClaw(p);
                }
                case 45 -> pendingShot = "01_awaken.png";
                case 52 -> pendingShot = "01b_awaken_peak.png";
                case 75 -> {
                    // Idle showcase of Cinder Liturgy 3D armor + Inferno Claw + HUD icons
                    placePlayer(p, 0.0F, 6.0F);
                    holdClaw(p);
                }
                case 80 -> pendingShot = "00_armor_claw_hud.png";
                case 90 -> {
                    // Z: Rending Dash (3rd person)
                    placePlayer(p, 0.0F, 4.0F);
                    resetDummies(w);
                    holdClaw(p);
                    ClawSkills.tryCast(p, 1);
                }
                case 92 -> pendingShot = "02_claw_z_dash_3p.png";
                case 115 -> {
                    // Z: Rending Dash (1st person occlusion check)
                    wantFirstPerson = true;
                    placePlayer(p, 0.0F, 4.0F);
                    resetDummies(w);
                    holdClaw(p);
                }
                case 118 -> ClawSkills.tryCast(p, 1);
                case 120 -> pendingShot = "02b_claw_z_dash_1p.png";
                case 140 -> {
                    // X: Claw Waves (3rd person)
                    wantFirstPerson = false;
                    placePlayer(p, 0.0F, 4.0F);
                    resetDummies(w);
                    holdClaw(p);
                }
                case 143 -> ClawSkills.tryCast(p, 2);
                case 146 -> pendingShot = "03_claw_x_waves.png";
                case 170 -> {
                    // C: Inferno Flurry (start + 4 slashes + slam)
                    placePlayer(p, 0.0F, 6.0F);
                    resetDummies(w);
                    holdClaw(p);
                    ClawSkills.tryCast(p, 3);
                }
                case 178 -> pendingShot = "04_claw_c_slash.png";
                case 196 -> pendingShot = "05_claw_c_slam.png";
                case 235 -> {
                    // V: Soul Devour (130 deg x 8.5m suction cone)
                    placePlayer(p, 0.0F, 6.0F);
                    resetDummies(w);
                    castClassSlot(p, 0);
                }
                case 238 -> pendingShot = "06_skill_v_devour.png";
                case 275 -> {
                    // B: Shadowstep behind enemy + echo
                    placePlayer(p, 0.0F, 4.0F);
                    resetDummies(w);
                    if (!dummies.isEmpty()) {
                        dummies.get(0).setPos(0.5, OY, 6.5);
                        dummies.get(0).setYRot(0.0F);
                    }
                    castClassSlot(p, 1);
                }
                case 278 -> pendingShot = "07_skill_b_shadowstep.png";
                case 315 -> {
                    // R: Heavenly Hunger siphon + absorb + 6s aura
                    placePlayer(p, 0.0F, 6.0F);
                    resetDummies(w);
                    castClassSlot(p, 2);
                }
                case 318 -> pendingShot = "08_skill_r_siphon_absorb.png";
                case 334 -> pendingShot = "09_skill_r_aura_6s.png";
                case 355 -> {
                    // Devour complete pulse
                    placePlayer(p, 0.0F, 6.0F);
                    TaotieVfx.emit(p, TaotieVfx.DEVOUR_COMPLETE, p.position().add(0, 1.1, 0), p.getLookAngle(), 20);
                }
                case 358 -> pendingShot = "10_devour_complete.png";
                case 380 -> {
                    LOG.info("[VFX_SHOWCASE] Complete! Requesting client exit.");
                    finished = true;
                }
                default -> {}
            }
        }
    }

    @Mod.EventBusSubscriber(modid = TaotieMod.MOD_ID, value = Dist.CLIENT)
    public static final class ClientDriver {
        @SubscribeEvent
        public static void onRenderTick(TickEvent.RenderTickEvent e) {
            if (!enabled() || e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;

            if(CLAWS){ mc.options.fov().set(50); mc.options.hideGui = !wantFirstPerson; mc.options.keyUp.setDown(sprintProbe); mc.options.keySprint.setDown(sprintProbe); }
            CameraType targetCam = wantFirstPerson ? CameraType.FIRST_PERSON : (CLAWS ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
            if (mc.options.getCameraType() != targetCam) {
                mc.options.setCameraType(targetCam);
            }

            String shot = pendingShot;
            if (shot != null) {
                pendingShot = null;
                if(CLAWS) LOG.info("[CLAW_QA_VIEW] {} main={} off={} mode={}", shot, mc.player.getMainHandItem(),mc.player.getOffhandItem(), yesman.epicfight.client.ClientEngine.getInstance().getPlayerPatch().getPlayerMode());
                File outDir = new File(OUT_PROP);
                outDir.mkdirs();
                Screenshot.grab(outDir, shot, mc.getMainRenderTarget(), msg ->
                    LOG.info("[VFX_SHOWCASE] Saved {} -> {}", shot, msg.getString()));
            }

            if (finished) {
                mc.stop();
            }
        }
    }
}
