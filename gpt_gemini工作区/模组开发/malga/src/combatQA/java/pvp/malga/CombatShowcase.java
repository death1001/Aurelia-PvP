package pvp.malga;

import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.util.FakePlayer;
import com.mojang.authlib.GameProfile;
import static pvp.malga.Art.*;

@Mod.EventBusSubscriber(modid="malga",value=Dist.CLIENT)
public final class CombatShowcase {
    static final String OUT=System.getProperty("taotie.vfx.capture","");
    static final Art[] order={A1,A2,A3,CHAIN,QUAKE,RUSH,BLAST,BLAST,A1,CHAIN,QUAKE,RUSH,BLAST};
    static volatile int tick;
    static Duke b;
    static final Set<String> taken=new HashSet<>();
    static final Vec3 home=new Vec3(.5,160,.5);
    static long frame;
    static final List<Long> times=new ArrayList<>();
    @SubscribeEvent public static void stage(TickEvent.ServerTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer())return;
        var players=e.getServer().getPlayerList().getPlayers();
        if(players.size()!=1)return;
        var p=players.get(0);var w=p.serverLevel();
        if(++tick==10){
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            p.teleportTo(w,0,163,-9,0,10);
            w.setDayTime(5700);w.setWeatherParameters(100000,0,false,false);
            w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,w.getServer());
            for(int x=-20;x<=20;x++)for(int z=-24;z<=12;z++)
                w.setBlockAndUpdate(new BlockPos(x,159,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        }
        if(tick<140)return;
        int i=(tick-140)/67,t=(tick-140)%67;
        if(i>=order.length){arena(p,tick-140-order.length*67);return;}
        Art a=order[i];
        if(t==0){
            if(b!=null)b.discard();
            b=Malga.DUKE.get().create(w);b.moveTo(.5,160,.5,180,0);b.yBodyRot=b.yHeadRot=180;
            w.addFreshEntity(b);
            if(i<7){
                boolean wide=a==RUSH||a==QUAKE||a==CHAIN;
                p.teleportTo(w,wide?10:5,wide?168:164,wide?-16:-10,wide?42:28,wide?32:21);
            }else{
                p.setGameMode(GameType.SURVIVAL);p.setHealth(20);p.invulnerableTime=0;
                p.setDeltaMovement(Vec3.ZERO);
                p.teleportTo(w,.5,160,a==RUSH?-13.5:a==CHAIN?-9.5:-4.5,0,-9);
            }
        }
        if(t==1){
            ServerPlayer target=p;
            if(i<7){
                for(int k=0;k<(a==CHAIN?2:1);k++){
                    var f=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"Trial"+k));
                    f.setGameMode(GameType.SURVIVAL);
                    f.setPos(home.add(a==CHAIN?(k==0?3:-3):0,0,a==RUSH?-14:a==CHAIN?-10:-5));
                    b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(f),3);
                    if(k==0)target=f;
                }
            }else b.hurt(b.damageSources().playerAttack(p),3);
            b.setNoAi(true);b.begin(REST,target);
            }
        if(t==14){
            b.begin(a,b.party.values().iterator().next().player);
            System.out.println("[COMBAT] "+i+" "+b.cast());
        }
        if(t>14&&t-14<a.duration){
            if(i>=8&&t-14==a.hit){
                p.getPersistentData().remove("AureliaAfterstepFullAt");
                try{
                    var cast=Class.forName("pvp.dodge.Server").getDeclaredMethod("cast",ServerPlayer.class,int.class,int.class);
                    cast.setAccessible(true);
                    System.out.println("[DODGE] "+a+" "+cast.invoke(null,p,1,0)+" "+p.position());
                }catch(Exception ex){ex.printStackTrace();}
            }
            b.advance(t-14);b.pulse();
            if(t-14==a.hit)System.out.println("[RESULT] "+i+" "+a+" hp="+p.getHealth()+" velocity="+p.getDeltaMovement()+" caught="+b.cast().getBoolean("caught0"));
        }
    }
    static final List<Long> idle=new ArrayList<>(),waves=new ArrayList<>();
    static void arena(ServerPlayer p,int age){
        var w=p.serverLevel();
        if(age==0){
            b.discard();
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            p.teleportTo(w,.5,219,-39,0,57);
            for(int x=-43;x<=43;x++)for(int z=-43;z<=43;z++)
                w.setBlock(new BlockPos(x,159,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),2);
        }
        if(age==100){
            b=Malga.DUKE.get().create(w);b.moveTo(.5,160,.5,180,0);b.yBodyRot=b.yHeadRot=180;w.addFreshEntity(b);
            var f=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"Gate"));
            f.setGameMode(GameType.SURVIVAL);f.setPos(home.add(0,0,-6));
            b.hurt(b.damageSources().playerAttack(f),3);
            b.setNoAi(true);b.begin(PILLARS,f);
            System.out.println("[ARENA] "+b.cast());
        }
        if(age>100&&age<=244)b.advance(age-100);
        if(age==215)p.teleportTo(w,.5,161,-7,0,0);
        if(age==254){
            b.setHealth(121);b.invulnerableTime=0;
            b.hurt(b.damageSources().playerAttack(b.party.values().iterator().next().player),9);
            b.setNoAi(false);
        }
        if(age==304){
            b.setNoAi(true);b.begin(PILLARS,b.party.values().iterator().next().player);
            p.teleportTo(w,300,164,-6,0,0);
        }
        if(age>304&&age<=448)b.advance(age-304);
        if(age==347)p.teleportTo(w,.5,160,-12,0,-5);
        if(age==450)b.discard();
        if(age==456){
            p.setGameMode(GameType.SURVIVAL);p.setHealth(20);
            p.teleportTo(w,.5,160,-9,0,-6);
            b=Malga.DUKE.get().create(w);b.moveTo(.5,160,.5,180,0);w.addFreshEntity(b);
            b.hurt(b.damageSources().playerAttack(p),4);
            b.setNoAi(true);b.begin(PILLARS,p);
        }
        int step=age-456;
        if(step>0&&step<=144){
            for(int j=0;j<4;j++){
                int hit=Arena.IMPACT[j];
                if(step==hit-14){
                    int safe=b.cast().getIntArray("safe")[j];
                    int k=Integer.numberOfTrailingZeros(j==1?safe:(~safe&255));
                    Vec3 at=home.add(Arena.ray(k*Arena.STEP).scale(12));
                    p.teleportTo(w,at.x,160,at.z,90+k*45,3);
                    p.setDeltaMovement(Vec3.ZERO);p.setHealth(20);p.invulnerableTime=0;
                }
                if(step==hit&&j==0){
                    p.getPersistentData().remove("AureliaAfterstepFullAt");
                    try{
                        var cast=Class.forName("pvp.dodge.Server").getDeclaredMethod("cast",ServerPlayer.class,int.class,int.class);
                        cast.setAccessible(true);
                        System.out.println("[WARD] dodge="+cast.invoke(null,p,1,0));
                    }catch(Exception ex){throw new RuntimeException(ex);}
                }
            }
            b.advance(step);
            for(int j=0;j<4;j++)if(step==Arena.IMPACT[j])
                System.out.println("[WARD] wave="+j+" danger="+Arena.danger(b.cast(),j,p.position())+" hp="+p.getHealth());
        }
        if(age==601)b.discard();
    }
    @SubscribeEvent public static void joined(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
        if(!OUT.isBlank()&&e.getLevel().isClientSide&&e.getEntity() instanceof Duke d)
            System.out.println("[TRACK] "+d.getId()+" tick="+tick);
    }
    static void photo(Minecraft mc,String name,Duke duke){
        if(taken.add(name)){
            System.out.println("[FIFTH] "+name+" id="+duke.getId()+" age="+duke.age()+" phase="+duke.cast().getInt("phase")+" fps="+mc.getFps()+" entities="+mc.level.getEntityCount()+" particles="+mc.particleEngine.countParticles());
            Screenshot.grab(new java.io.File(OUT),name+".png",mc.getMainRenderTarget(),msg->{});
        }
    }
    static void perf(List<Long> samples,String name){
        Collections.sort(samples);
        if(samples.size()>0)System.out.println("[BENCH] "+name+" frames="+samples.size()+" p95="+samples.get(samples.size()*95/100)/1e6+" p99="+samples.get(samples.size()*99/100)/1e6);
        try{java.nio.file.Files.write(java.nio.file.Path.of(OUT,name+".csv"),java.util.stream.Stream.concat(java.util.stream.Stream.of("frame_ms"),samples.stream().map(v->Double.toString(v/1e6))).toList());}catch(Exception ex){throw new RuntimeException(ex);}
    }
    @SubscribeEvent public static void capture(TickEvent.RenderTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||tick<130)return;
        int i=(tick-140)/67;
        mc.options.hideGui=i<7;mc.options.setCameraType(CameraType.FIRST_PERSON);
        long ns=System.nanoTime();
        if(frame!=0&&i<8)times.add(ns-frame);
        int elapsed=tick-140-order.length*67;
        if(elapsed>=45&&elapsed<98)idle.add(ns-frame);
        if(elapsed>=104&&elapsed<212)waves.add(ns-frame);
        frame=ns;
        if(i>=order.length){
            mc.options.hideGui=elapsed<306;
            for(var actor:mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(100))){
                Art move=of(actor.cast());int age=actor.age();
                if(elapsed>=456&&move==PILLARS){
                    if(age==50||age==74||age==84)photo(mc,"ground_"+age,actor);
                }else if(move==PILLARS){
                    for(int k:new int[]{10,25,36,60,84,108,126})
                        if(age>=k&&age<k+4)photo(mc,(elapsed<304?"pillars_":"return_")+k,actor);
                }
                if(move==OVERLOAD)for(int k:new int[]{14,25,36})if(age>=k&&age<k+4)photo(mc,"phase_"+k,actor);
                if(elapsed==300)photo(mc,"hot",actor);
            }
            if(elapsed<615)return;
            if(taken.add("done")){
                perf(idle,"idle");perf(waves,"waves");Collections.sort(times);
                System.out.println("[PERF] frames="+times.size()+" medianMs="+times.get(times.size()/2)/1e6+" p95Ms="+times.get(times.size()*95/100)/1e6);
                mc.stop();
            }
            return;
        }
        if(i>=8)return;
        for(var duke:mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(48))){
            Art a=of(duke.cast());if(a!=order[i])continue;
            int dt=duke.age()-a.hit;
            if(dt < -6||dt>6)continue;
            String stage=dt<0?"warn":dt>=2?"hit":"";
            if(stage.isEmpty())continue;
            String file=i+"_"+a+"_"+stage+".png";
            if(taken.add(file)){
                System.out.println("[SHOT] "+file+" dt="+dt+" fps="+mc.getFps()+" entities="+mc.level.getEntityCount()+" particles="+mc.particleEngine.countParticles()+" hand="+Arrays.toString(DukeClient.pose(duke).hand));
                Screenshot.grab(new java.io.File(OUT),file,mc.getMainRenderTarget(),msg->{});
            }
        }
    }
}
