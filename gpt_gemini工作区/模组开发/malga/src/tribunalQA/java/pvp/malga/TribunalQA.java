package pvp.malga;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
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
public class TribunalQA {
    static final String OUT=System.getProperty("taotie.vfx.capture","");
    static final boolean SIDE=Boolean.getBoolean("malga.chainSide");
    static volatile int tick;
    static Duke b;
    static net.minecraft.server.level.ServerPlayer target;
    static final Set<String> seen=new HashSet<>();
    @SubscribeEvent public static void stage(TickEvent.ServerTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer())return;
        var players=e.getServer().getPlayerList().getPlayers();
        if(players.size()!=1)return;
        var p=players.get(0);var w=p.serverLevel();
        if(++tick==10){
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            p.teleportTo(w,3,163,-9,16,18);
            w.setDayTime(5700);w.setWeatherParameters(100000,0,false,false);
            for(int x=-21;x<=21;x++)for(int z=-30;z<=14;z++)
                w.setBlock(new BlockPos(x,159,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),2);
        }
        if(SIDE&&tick==135)tick=306;
        if(SIDE&&tick>=363){if(b!=null){b.discard();b=null;}return;}
        if(tick<135)return;
        if(BENCH){benchmark(p,tick-135);return;}
        if(tick>=615){benchmark(p,tick-615);return;}
        int i=(tick-135)/57,n=(tick-135)%57;
        if(i>=8){if(b!=null){b.discard();b=null;}return;}
        Art a=new Art[]{A1,A2,A3,CHAIN,RUSH,A1,CHAIN,RUSH}[i];
        if(n==0){
            if(b!=null)b.discard();
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            p.setHealth(20);
            if(i<3||i==4)p.setGameMode(GameType.SPECTATOR);
            if(i<3)p.teleportTo(w,4,163,-9,22,19);
            if(i==3||i==6){
                p.setGameMode(GameType.SURVIVAL);
                p.teleportTo(w,.5,160,-11,0,-8);
            }
            if(i==4)p.teleportTo(w,-9,164,-15,-46,18);
            if(i==5)p.teleportTo(w,1.2,160,-5,6,-5);
            if(i==7)p.teleportTo(w,.5,160,-14,0,-12);
            b=Malga.DUKE.get().create(w);b.moveTo(.5,160,.5,180,0);b.yBodyRot=b.yHeadRot=180;
            w.addFreshEntity(b);b.setNoAi(true);
            target=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"Sample"));
            target.setGameMode(GameType.SURVIVAL);target.setPos(.5,160,a==RUSH?-12:-5);if(a==CHAIN)target=p;
            b.hurt(b.damageSources().playerAttack(target),3);b.begin(REST,target);
        }
        if(n==12){b.begin(a,target);System.out.println("[CAST] "+i+" "+b.cast());}
        if(a==CHAIN&&(n==29||n==39))System.out.println("[CATCH] "+b.cast()+" target="+p.position());
        if(n>12){if(n-12<a.duration)b.advance(n-12);b.pulse();}
    }
    static final boolean BENCH=Boolean.getBoolean("malga.tribunalProfile");
    static final List<Duke> group=new ArrayList<>();
    static void benchmark(net.minecraft.server.level.ServerPlayer p,int ticks){
        var w=p.serverLevel();
        int groupId=ticks/600,age=ticks%600,step=age%60;
        if(ticks==0){p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(w,3,167,-18,9,22);}
        if(groupId>=5){if(!group.isEmpty()){group.forEach(Duke::discard);group.clear();}return;}
        if(step==0){
            group.forEach(Duke::discard);group.clear();
            if(groupId==0||groupId==1&&age!=240)return;
            int count=groupId==4?8:groupId==3?4:1;
            for(int j=0;j<count;j++){
                Duke caster=Malga.DUKE.get().create(w);
                double x=count==1?.5:((j%4)-1.5)*5+.5,z=j>=4?7:.5;
                caster.moveTo(x,160,z,180,0);caster.yBodyRot=caster.yHeadRot=180;
                w.addFreshEntity(caster);caster.setNoAi(true);
                var dummy=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"Bench"));
                dummy.setGameMode(GameType.SURVIVAL);dummy.setPos(x,160,z-12);
                caster.hurt(caster.damageSources().playerAttack(dummy),3);caster.begin(REST,dummy);
                group.add(caster);
            }
        }
        for(int j=0;j<group.size();j++){
            Duke caster=group.get(j);
            if(step==8){
                var dummy=caster.party.values().iterator().next().player;
                Art a=new Art[]{CHAIN,RUSH,A1,A2,A3}[(j+age/60)%5];
                if(a==CHAIN)dummy.setPos(caster.getX(),160,caster.getZ()-17);
                caster.begin(a,dummy);
            }
            if(step>8&&step-8<of(caster.cast()).duration)caster.advance(step-8);
            caster.pulse();
        }
        if(step==25)System.out.println("[GROUP] group="+groupId+" cycle="+age/60+" count="+group.size());
    }
    static net.minecraft.world.entity.decoration.ArmorStand view;
    static long prev;
    @SubscribeEvent public static void camera(TickEvent.RenderTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.START||BENCH)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null)return;
        if(tick>=306&&tick<363){
            if(view==null){
                view=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,10,163.5,-6);
                view.moveTo(10,163.5,-6,87,18);
                view.yHeadRot=view.yHeadRotO=view.yBodyRot=view.yBodyRotO=87;
                view.setOldPosAndRot();
            }
            if(mc.getCameraEntity()!=view)mc.setCameraEntity(view);
        }else if(view!=null){
            mc.setCameraEntity(mc.player);view=null;
        }
    }
    static final List<String> frames=new ArrayList<>();
    @SubscribeEvent public static void capture(TickEvent.RenderTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||tick<75)return;
        int n=tick,i=(n-135)/57;
        boolean third=!BENCH&&i<5;
        mc.options.hideGui=third;
        mc.options.setCameraType(third?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON);
        long now=System.nanoTime();
        if(prev!=0)frames.add(n+","+(now-prev)/1e6);
        prev=now;
        if(!BENCH&&n>=135&&n<591)for(var actor:mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(50))){
            Art a=of(actor.cast());
            if(!Tribunal.handles(a))continue;
            int dt=actor.age()-a.hit;
            if(i<5 ? !(dt==-3||dt==1||a==RUSH&&(dt==-11||dt==0||dt==4)||a==CHAIN&&dt==6) : dt!=1)continue;
            String k="v"+i+"_"+a+"_"+dt;
            if(seen.add(k)){
                System.out.println("[SHOT] "+k+" cam="+mc.options.getCameraType()+" yaw="+mc.player.getYRot()+" pitch="+mc.player.getXRot()+" fps="+mc.getFps()+" entities="+mc.level.getEntityCount()+" particles="+mc.particleEngine.countParticles()+" "+Arrays.toString(DukeClient.pose(actor).anchors)+" chain="+Arrays.toString(DukeClient.pose(actor).hand));
                Screenshot.grab(new java.io.File(OUT),k+".png",mc.getMainRenderTarget(),msg->{});
            }
        }
        if(BENCH&&n>=3145&&seen.add("clear"))Screenshot.grab(new java.io.File(OUT),"clean.png",mc.getMainRenderTarget(),msg->{});
        if(n>=(SIDE?370:BENCH?3160:3640)&&seen.add("done")){
            try{java.nio.file.Files.write(java.nio.file.Path.of(OUT,"frames.csv"),frames);}catch(Exception ex){ex.printStackTrace();}
            System.out.println("[FINISH] frames="+frames.size()+" shots="+(seen.size()-1)+" remaining="+mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(50)).size());
            mc.stop();
        }
    }
}
