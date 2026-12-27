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
    private static final boolean BENCH=Boolean.getBoolean("whitenight.bench");
    private static volatile String group="";
    private static volatile boolean thirdPerson;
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
            for (int x = -20; x <= 20; x++) {
                for (int z = -18; z <= 26; z++) {
                    w.setBlockAndUpdate(new BlockPos(x, 159, z),
                        (x%9==0 || z%9==0) ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.QUARTZ_BRICKS.defaultBlockState());
                    for (int y = 160; y <= 166; y++) {
                        w.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                }
            }
            w.setDayTime(5600L); // 清朗黄昏，既能看清银甲细节又能凸显二阶段紫金发光蒙版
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
            if (tick==10) {
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying=true;
                p.onUpdateAbilities();
                placePlayer(p,-9,164,0,-90,19);
                buildStage(w);
                p.getInventory().clearContent();
                boss=WhiteNightMod.VESPER_CANTOR.get().create(w);
                boss.moveTo(.5,160,9,180,0);
                boss.setHomePos(boss.position());
                w.addFreshEntity(boss);
                targetDummy=EntityType.HUSK.create(w);
                targetDummy.setNoAi(true);
                targetDummy.setInvulnerable(true);
                targetDummy.setPersistenceRequired();
                targetDummy.setPos(.5,160,3);
                w.addFreshEntity(targetDummy);
            }
            if(tick<255) return;
            if (BENCH) { benchmark(w,p,tick-255); return; }
            int time=tick-255;
            for(int i=0;i<skills.length;i++) {
                int duration=lengths[i];
                if(time>=duration) {time-=duration;continue;}
                if(time==0) {
                    String skill=skills[i];
                    double gap=switch(skill) {
                        case "rift","sword_convergence" -> 10;
                        case "sword_attack","guard","guard_counter","step" -> 3;
                        case "holy_verdict" -> 4;
                        default -> 7;
                    };
                    boss.teleportTo(.5,160,9);
                    boss.setYRot(180);boss.yBodyRot=180;boss.yHeadRot=180;
                    targetDummy.teleportTo(.5,160,9-gap);
                    boss.setDeltaMovement(Vec3.ZERO);
                    if (skill.equals("phase_transition")) targetDummy.teleportTo(15,160,15);
                    boss.debugTriggerSkill(skill,skill.equals("phase_transition")?null:targetDummy);
                    if(i==skills.length-1) {
                        targetDummy.teleportTo(15,160,15);
                        placePlayer(p,1.25,160,-1,0,0);
                    }
                    else if(skill.equals("phase_transition")) placePlayer(p,.5,162,-2,0,0);
                    else if(skill.equals("guard")) placePlayer(p,-4,162,1,-29,10);
                    else if(skill.equals("six_flash") || skill.equals("sword_prison")) placePlayer(p,-14,172,2,-90,35);
                    else if(skill.equals("sword_convergence")) placePlayer(p,-16,168,-3,-90,28);
                    else if(skill.equals("rift") || skill.equals("sword_hunt")) placePlayer(p,-10,163,4,-90,9);
                    else placePlayer(p,-7,163,7,-90,11);
                }
                for(int capture:shots[i]) if(time==capture) {
                    pendingShot=String.format("%02d_%s_%03d.png",i,skills[i],time);
                    LOG.info("[WN] {} {} t={} pos={} a={} b={}",pendingShot,boss.getBodyClip(),boss.getBodyElapsed(),boss.position(),boss.point("a"),boss.point("b"));
                }
                return;
            }
            if(time==0) {
                boss.resetToDormant();
                boss.teleportTo(.5,160,9);
                targetDummy.teleportTo(.5,160,-1);
                targetDummy.setInvulnerable(false);
                targetDummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
                targetDummy.setHealth(500);
                placePlayer(p,-10,164,5,-90,24);
                for(int h=160;h<164;h++) w.setBlockAndUpdate(new BlockPos(0,h,5),Blocks.QUARTZ_PILLAR.defaultBlockState());
                boss.debugTriggerSkill("rift",targetDummy);
            }
            if(time==18) {
                LOG.info("[WN_CHECK] wall z={} hp={} edge={}",boss.getZ(),targetDummy.getHealth(),boss.edge());
                for(int h=160;h<164;h++) w.setBlockAndUpdate(new BlockPos(0,h,5),Blocks.AIR.defaultBlockState());
                boss.resetToDormant();
                boss.teleportTo(.5,160,9);
                boss.debugTriggerSkill("rift",targetDummy);
            }
            if(time==34) {
                LOG.info("[WN_CHECK] hit z={} hp={} edge={}",boss.getZ(),targetDummy.getHealth(),boss.edge());
                boss.resetToDormant();
                boss.teleportTo(.5,160,9);
                targetDummy.teleportTo(.5,160,6);
                boss.debugTriggerSkill("guard",targetDummy);
            }
            if(time==41) {
                boss.hurt(w.damageSources().mobAttack(targetDummy),10);
                LOG.info("[WN_CHECK] guard clip={} edge={} hp={}",boss.getBodyClip(),boss.edge(),boss.getHealth());
            }
            if(time==65) {
                boss.resetToDormant();
                boss.teleportTo(.5,160,9);
                targetDummy.teleportTo(.5,160,-1);
                boss.hurt(w.damageSources().mobAttack(targetDummy),2);
            }
            if(time>=65 && time%10==0) LOG.info("[WN_AI] t={} clip={} phase={} edge={} hp={} targetHP={}",time,boss.getBodyClip(),boss.getPhase(),boss.edge(),boss.getHealth(),targetDummy.getHealth());
            if(time==150) {
                boss.setHealth(boss.getMaxHealth()*.49f);
                boss.hurt(w.damageSources().mobAttack(targetDummy),6);
            }
            if(time==217) thirdPerson=true;
            if(time==235) pendingShot="12_ai_edge.png";
            if(time==252) thirdPerson=false;
            if(time==290) {
                boss.resetToDormant();
                LOG.info("[WN_CHECK] reset clip={} edge={} volley={} path={}",boss.getBodyClip(),boss.edge(),boss.volley(),boss.point("a"));
                finished=true;
            }
        }
        private static final VesperCantorEntity[] crowd=new VesperCantorEntity[8];
        private static void benchmark(ServerLevel w,ServerPlayer p,int time) {
            int run=time/660, frame=time%660;
            if(run>=5) { group="";finished=true;return; }
            int count=new int[]{0,1,1,4,8}[run];
            if(frame==0) {
                group="";
                if(run==0) {
                    boss.discard();
                    placePlayer(p,-18,174,3,-90,39);
                    targetDummy.teleportTo(.5,160,3);
                }
                for(int i=0;i<count;i++) {
                    if(crowd[i]==null) {
                        crowd[i]=WhiteNightMod.VESPER_CANTOR.get().create(w);
                        crowd[i].moveTo(.5+i*1.4,160,10,180,0);
                        crowd[i].setInvulnerable(true);
                        crowd[i].setHomePos(crowd[i].position());
                        w.addFreshEntity(crowd[i]);
                    }
                    crowd[i].resetToDormant();
                }
            }
            if(frame==60) group=new String[]{"idle","single","repeat","four","eight"}[run];
            if(frame==80 && run==1) crowd[0].debugTriggerSkill("six_flash",targetDummy);
            if(run>=2 && frame>=60 && (frame-60)%60==0) {
                for(int i=0;i<count;i++) {
                    VesperCantorEntity actor=crowd[i];
                    actor.teleportTo(.5+(i%4)*2.5,160,10+(i/4)*3);
                    actor.debugTriggerSkill("sword_prison",targetDummy);
                }
            }
            if(run==2 && frame==45) pendingShot="sample.png";
        }
        static final String[] skills={"sword_attack","rift","step","holy_verdict","guard","guard_counter","sword_prison","sword_hunt","phase_transition","sword_convergence","six_flash","rift"};
        static final int[] lengths={22,22,21,44,16,21,54,62,67,62,154,35};
        static final int[][] shots={{11},{6,14},{10,16},{12,23,37},{9},{15},{19,27},{20},{40,54},{22,36},{28,102,115},{10,14}};
    }

    @Mod.EventBusSubscriber(modid = WhiteNightMod.MOD_ID, value = Dist.CLIENT)
    public static final class ClientDriver {
        static long previous;
        static String active="";
        static StringBuilder csv=new StringBuilder();
        private static void captureTiming() {
            long now=System.nanoTime();
            String current=group;
            if(!active.equals(current)) {
                if(!active.isEmpty()) try {
                    java.nio.file.Files.writeString(new File(OUT_PROP,active+".csv").toPath(),csv);
                } catch (java.io.IOException error) {throw new RuntimeException(error);}
                active=current;
                csv=new StringBuilder("frame_ms\n");
            } else if(!active.isEmpty()) csv.append((now-previous)/1e6).append('\n');
            previous=now;
        }
        @SubscribeEvent
        public static void onRenderTick(TickEvent.RenderTickEvent e) {
            if (!enabled() || e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;

            CameraType desired=thirdPerson?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON;
            if (mc.options.getCameraType() != desired) {
                mc.options.setCameraType(desired);
            }

            if(BENCH) captureTiming();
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
