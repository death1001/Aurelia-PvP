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
    private static volatile boolean side;
    private static volatile boolean punch;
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

        private static int index=-1, waitUntil=65, stepIndex, good, observedShots;
        private static long castAt;
        private static pvp.saiyan.ability.SaiyanPlayerData.CastStep prevStep;
        private static boolean seenRelease, complete=true;
        // Old actually shipped lead-ins for each of the 30 slots and every composite sub-step, checked against live state.
        private static final int[][] BASELINES={{8},{6},{12},{},{48},{160},{6},{12},{12},{48},{100},{100},
            {12},{12},{100},{80},{10},{4,6,36,6,10,36},{100},{100},{4,36,6},{80},{40},{48,36},
            {100},{40},{4,32,10,32,24},{60},{48},{64}};
        private static void require(boolean ok,String what) {
            if (!ok) { complete=false; LOG.error("[TEMPO_FAIL] {} slot={}",what,index); }
        }
        static void tempoQA(ServerPlayer p,ServerLevel w) {
            if (tick==20) {
                try {
                    Class<?> api=Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
                    Class<?> patchType=Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch");
                    Object patch=api.getMethod("getEntityPatch",net.minecraft.world.entity.Entity.class,Class.class).invoke(null,p,patchType);
                    boolean battle=Boolean.getBoolean("saiyan.tempoBattle");
                    patchType.getMethod(battle ? "toEpicFightMode":"toVanillaMode",boolean.class).invoke(patch,true);
                    LOG.info("[TEMPO_MODE] battle={} actual={}",battle,patchType.getMethod("getPlayerMode").invoke(patch));
                } catch (ReflectiveOperationException ex) {require(false,"Epic Fight mode "+ex);}
                p.setGameMode(GameType.SURVIVAL); buildStage(w); resetPlayer(p,0,0); ensureDummy(w);
                dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
                float before=dummy.getHealth();
                dummy.hurt(p.damageSources().playerAttack(p),4);
                require(Math.abs(before-dummy.getHealth()-4)<.01,"normal control before transformation");
                dummy.invulnerableTime=0; before=dummy.getHealth();
                SaiyanManager.dealSkillDamage(p,dummy,4);
                require(Math.abs(before-dummy.getHealth()-8)<.01,"internal raw 4 became 8");
                require(!SaiyanManager.dealSkillDamage(p,p,4),"friendly/self excluded");
                side=true;
            }
            if(tick==27) {
                SaiyanManager.adminSetForm(p,SaiyanForm.BASE);
                dummy.invulnerableTime=0;dummy.setHealth(dummy.getMaxHealth());dummy.setPos(PX,PY,PZ+2);
                SaiyanManager.tryTriggerCombo(p,SaiyanManager.getData(p));
            }
            if(tick==30) {
                require(SaiyanManager.getData(p).comboHit1Done,"basic first strike on tick 3");
                require(Math.abs(dummy.getMaxHealth()-dummy.getHealth()-10)<.02,"basic hit 5 -> 10");
                SaiyanManager.tryTriggerCombo(p,SaiyanManager.getData(p));
            }
            if(tick==38) {require(SaiyanManager.getData(p).comboHit2Done,"basic second strike on tick 11");
                SaiyanManager.tryTriggerCombo(p,SaiyanManager.getData(p));}
            if(tick==47) require(SaiyanManager.getData(p).comboHit3Done,"basic third strike on tick 20");
            if(tick<waitUntil) return;
            var d=SaiyanManager.getData(p);
            if(index<0 || d.activeCast==null) {
                if(index>=0) {
                    require(stepIndex==BASELINES[index].length,"all steps entered "+stepIndex);
                    require(index==3 || seenRelease,"last step released");
                    if(index==23) require(d.form==SaiyanForm.SSJ2,"SSJ3 C downgrade");
                    if(index==29) require(d.form==SaiyanForm.NORMAL,"SSJ4 C exit");
                    LOG.info("[TEMPO_SLOT] {} PASS_SEQUENCE steps={} duration={} formAfter={}",SaiyanSkillId.values()[index],
                             stepIndex,w.getGameTime()-castAt,d.form);
                    if(index==0 || index==2 || index==15 || index==22) LOG.info("[TEMPO_HIT] slot={} target lost={}",
                            index,800-dummy.getHealth());
                    if(index==0) require(Math.abs(800-dummy.getHealth()-16)<.02,"actual BASE V projectile: 8 ->16");
                    if(index==15) require(Math.abs(800-dummy.getHealth()-40)<.02,"actual SSJ2 radial: 16 *1.25 *2");
                    good++;
                }
                if(++index>=30) {
                    LOG.info("[TEMPO_COMPLETE] slots={} ok={} keyframeShots={}",good,complete,observedShots);
                    finished=true; return;
                }
                SaiyanSkillId id=SaiyanSkillId.values()[index];
                ensureDummy(w);
                dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
                dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(800);
                dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                dummy.setHealth(dummy.getMaxHealth());dummy.setPos(PX,PY,PZ+5);
                resetPlayer(p,0,0); p.setHealth(p.getMaxHealth());p.getFoodData().setFoodLevel(20);
                SaiyanManager.adminSetForm(p,id.form);d.clearAllBuffs();
                SaiyanManager.adminSetRage(p,100);SaiyanManager.adminResetCooldowns(p);d.barrageHeld=true;
                castAt=w.getGameTime();stepIndex=0;prevStep=null;seenRelease=false;
                require(SaiyanManager.tryCastSlot(p,id.slotIndex),"accepted slot "+id);
            }
            if(d.activeCast==null)return;
            var step=d.activeCast.currentStep;
            if(step!=prevStep) {
                if(prevStep!=null) require(seenRelease,"previous step released");
                seenRelease=false;prevStep=step;
                require(stepIndex<BASELINES[index].length && step.chargeTicks==(BASELINES[index][stepIndex]+1)/2,"half windup "+step.kind);
                stepIndex++;
            }
            long elapsed=w.getGameTime()-step.stepStartTick;
            if(step.firedOnce && !seenRelease) {
                seenRelease=true;require(elapsed==step.chargeTicks,"release tick "+elapsed+" expected "+step.chargeTicks);
            }
            if(index==22 && step.firedCount==1 && elapsed==step.chargeTicks+17) {
                LOG.info("[TEMPO_DRAGON] release tick={} from-input={}",elapsed-step.chargeTicks,elapsed);
            }
            if((index==2 && (elapsed==3||elapsed==9||elapsed==22)) ||
               (index==15 && (elapsed==28||elapsed==42)) ||
               (index==22 && (elapsed==34||elapsed==40)) ||
               (index==29 && (elapsed==22||elapsed==38))) {
                pendingShot=String.format("timing_%02d_%03d.png",index,elapsed);observedShots++;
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
            if (Boolean.getBoolean("saiyan.tempoQA")) { tempoQA(p,w); return; }
            // Wait for initial stage chunks and the first form to finish loading.
            if (tick > 20 && tick <= 140) return;
            int frame = tick > 140 ? tick - 120 : tick;
            if (Boolean.getBoolean("saiyan.beamOnly") && frame >= 88) {
                finished = true;
                return;
            }

            if (frame > 657 && frame < 676) {
                p.setDeltaMovement(0, 0, 0.22);
                p.hurtMarked = true;
            }
            switch (frame) {
                case 20 -> {
                    LOG.info("[SAIYAN_SHOWCASE] Building stage & testing BASE form + HUD...");
                    s.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                    p.setGameMode(GameType.SURVIVAL);
                    p.setInvulnerable(true);
                    buildStage(w);
                    resetPlayer(p, 0.0F, 0.0F);
                    ensureDummy(w);
                    desiredCam = CameraType.THIRD_PERSON_FRONT;
                    SaiyanManager.adminSetForm(p, SaiyanForm.BASE);
                    SaiyanManager.adminSetRage(p, 65);
                }
                case 45 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ1 + 100% full rage + Kamehameha...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_BACK;
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ1);
                    SaiyanManager.adminSetRage(p, 100);
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 1); // B: Kamehameha (12t charge, 24t beam)
                }
                case 49 -> {
                    p.setInvulnerable(false);
                    p.getAbilities().invulnerable = false;
                    p.invulnerableTime = 0;
                    p.setHealth(p.getMaxHealth());

                    p.teleportTo(p.serverLevel(), PX + 1.5, PY, PZ, 29, -12);
                }
                case 56 -> {
                    LOG.info("[SAIYAN_QA] after displacement, casting = {}", SaiyanManager.getData(p).activeCast != null);
                    side = true;
                }
                case 63 -> pendingShot = "02_ssj1_kamehameha_fullrage.png";

                case 69 -> { side = false; desiredCam = CameraType.FIRST_PERSON; }
                case 74 -> pendingShot = "02b_first.png";
                case 92 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ2 (3372 cubes) + embedded Radial Burst...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_FRONT;
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ2);
                    SaiyanManager.adminSetRage(p, 80);
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 3); // Z: Radial Burst (80t charge -> release)
                }
                case 180 -> pendingShot = "03_ssj2_radial_burst.png";

                case 195 -> {
                    LOG.info("[SAIYAN_SHOWCASE] SSJ3 + Dragon Fist (dragon.geo.json + aurum_glide)...");
                    resetPlayer(p, 0.0F, 0.0F);
                    desiredCam = CameraType.THIRD_PERSON_BACK;
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ3);
                    SaiyanManager.adminSetRage(p, 90);
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 4); // X: Dragon Fist (40t pull + 34t dragon spawn)
                }
                case 270 -> side = true;
                case 274 -> pendingShot = "04_ssj3_dragon_fist.png";

                case 279 -> side = false;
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
                case 451 -> side = true;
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
                case 510 -> pendingShot = "07_barrage.png";
                case 550 -> pendingShot = "07b_palm.png";
                case 567 -> pendingShot = "08_big_bang.png";
                case 594 -> pendingShot = "09_azure.png";
                case 655 -> {
                    resetPlayer(p, 0, 0);
                    SaiyanManager.adminSetForm(p, SaiyanForm.BASE);
                    desiredCam = CameraType.THIRD_PERSON_FRONT;
                }
                case 665 -> pendingShot = "10a_walk.png";
                case 670 -> pendingShot = "10_walk.png";
                case 679 -> {
                    side = false;
                    resetPlayer(p, 135, -8);
                    desiredCam = CameraType.THIRD_PERSON_FRONT;
                }
                case 697 -> punch = true;
                case 703 -> {
                    LOG.info("[SAIYAN_QA] swing state = {}", SaiyanManager.getData(p).action);
                    pendingShot = "11_air_punch.png";
                }
                case 719 -> {
                    side = true;
                    resetPlayer(p, 0, 0);
                    SaiyanManager.tryCastSlot(p, 0);
                }
                case 732 -> pendingShot = "12_blast.png";
                case 747 -> SaiyanManager.tryCastSlot(p, 5);
                case 790 -> {
                    p.invulnerableTime = 0;
                    ensureDummy(w);
                    float before = p.getHealth();
                    p.hurt(p.damageSources().mobAttack(dummy), 6);
                    LOG.info("[SAIYAN_QA] genki health lost = {}, casting = {}", before - p.getHealth(),
                            SaiyanManager.getData(p).activeCast != null);
                }
                case 923 -> pendingShot = "13_genki.png";
                case 924 -> {
                    var inv = p.getInventory();
                    int free = (inv.selected + 1) % 9;
                    var prev = inv.items.get(free);
                    int original = inv.selected;
                    try {
                        inv.selected = free;
                        for (String id : new String[]{"crescentbow:crescent_bow", "starbolt:starbolt_crossbow",
                                "alexweapon:alex_axe", "swordmagic:lan_dao"}) {
                            var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                                    net.minecraft.resources.ResourceLocation.tryParse(id));
                            if (item == null || item == net.minecraft.world.item.Items.AIR) continue;
                            inv.items.set(free, item.getDefaultInstance());
                            var use = new net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem(
                                    p, net.minecraft.world.InteractionHand.MAIN_HAND);
                            LOG.info("[SAIYAN_QA] {} disabled = {}", id,
                                    net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(use));
                        }
                    } finally {
                        inv.items.set(free, prev);
                        inv.selected = original;
                    }
                }
                case 925 -> {
                    float before = dummy.getHealth();
                    boolean applied = SaiyanManager.dealSkillDamage(p, dummy, 4);
                    LOG.info("[SAIYAN_QA] physical hit = {}, lost = {}, type = {}", applied, before - dummy.getHealth(),
                            dummy.getLastDamageSource());
                }
                case 927 -> {
                    int other = (p.getInventory().selected + 1) % 9;
                    p.getInventory().selected = other;
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(other));
                }
                case 932 -> {
                    var gear = p.getInventory();
                    LOG.info("[SAIYAN_QA] free hotbar = {}, sword = {}, food = {}, pickaxe = {}",
                            gear.selected != SaiyanManager.getData(p).lockedSlot,
                            pvp.saiyan.item.SaiyanMorphStorage.isWeapon(net.minecraft.world.item.Items.IRON_SWORD.getDefaultInstance()),
                            pvp.saiyan.item.SaiyanMorphStorage.isWeapon(net.minecraft.world.item.Items.APPLE.getDefaultInstance()),
                            pvp.saiyan.item.SaiyanMorphStorage.isWeapon(net.minecraft.world.item.Items.IRON_PICKAXE.getDefaultInstance()));
                }
                case 935 -> {
                    resetPlayer(p, 0, 0);
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ4);
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 3);
                }
                case 1005 -> pendingShot = "14_10x.png";
                case 1058 -> {
                    resetPlayer(p, 0, 0);
                    SaiyanManager.adminSetForm(p, SaiyanForm.SSJ1);
                    SaiyanManager.adminResetCooldowns(p);
                    SaiyanManager.tryCastSlot(p, 5);
                }
                case 1173 -> pendingShot = "15_super.png";
                case 1180 -> {
                    side = false;
                    LOG.info("[SAIYAN_SHOWCASE] Complete! Requesting client exit.");
                    finished = true;
                }
                default -> {}
            }
        }
    }

    @Mod.EventBusSubscriber(modid = SaiyanMod.MODID, value = Dist.CLIENT)
    public static final class ClientDriver {
        private static net.minecraft.world.entity.decoration.ArmorStand observer;

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent e) {
            if (!enabled() || e.phase != TickEvent.Phase.START) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            if (punch) {
                punch = false;
                LOG.info("[SAIYAN_QA] mouse target = {}, screen = {}", mc.hitResult.getType(), mc.screen);
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                        new net.minecraftforge.client.event.InputEvent.MouseButton.Pre(
                                mc.options.keyAttack.getKey().getValue(), 1, 0));
            }
            if (side && observer == null) {
                observer = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, 11, 162, 4);
                observer.moveTo(11, 162, 4, 90, 7);
                observer.yHeadRot = observer.yHeadRotO = 90;
                observer.yRotO = 90;
                observer.xRotO = 7;
                observer.setInvisible(true);
                mc.setCameraEntity(observer);
            } else if (!side && observer != null) {
                mc.setCameraEntity(mc.player);
                observer = null;
            }
        }

        @SubscribeEvent
        public static void onRenderTick(TickEvent.RenderTickEvent e) {
            if (!enabled() || e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;

            CameraType camera = side ? CameraType.FIRST_PERSON : desiredCam;
            if (mc.options.getCameraType() != camera) {
                mc.options.setCameraType(camera);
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
