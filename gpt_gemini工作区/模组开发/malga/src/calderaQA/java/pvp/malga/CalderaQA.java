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
public class CalderaQA {
    static final String OUT=System.getProperty("taotie.vfx.capture","");
    static volatile int tick;
    static Duke b;
    static FakePlayer target;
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
        if(tick<135)return;
        if(BENCH){benchmark(p,tick-135);return;}
        if(tick>=495){benchmark(p,tick-495);return;}
        int i=(tick-135)/57,n=(tick-135)%57;
        if(i>=6){if(b!=null){b.discard();b=null;}return;}
        Art a=i%2==0?QUAKE:BLAST;
        if(n==0){
            if(b!=null)b.discard();
            if(i==0)p.teleportTo(w,3,163,-9,16,18);
            if(i==1)p.teleportTo(w,.5,162,-9,0,8);
            if(i==2)p.teleportTo(w,9,168,-17,12,29);
            if(i==3)p.teleportTo(w,6,165,-13,3,17);
            if(i==4)p.teleportTo(w,-1.5,160,-6.5,-19,6);
            if(i==5)p.teleportTo(w,.5,160,-5,0,-11);
            b=Malga.DUKE.get().create(w);b.moveTo(.5,160,.5,180,0);b.yBodyRot=b.yHeadRot=180;
            w.addFreshEntity(b);b.setNoAi(true);
            target=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"Sample"));
            target.setGameMode(GameType.SURVIVAL);target.setPos(.5,160,-5);
            b.hurt(b.damageSources().playerAttack(target),3);b.begin(REST,target);
        }
        if(n==12){b.begin(a,target);System.out.println("[CAST] "+i+" "+b.cast());}
        if(n>12){if(n-12<a.duration)b.advance(n-12);b.pulse();}
    }
    static final boolean BENCH=Boolean.getBoolean("malga.calderaProfile");
    static final List<Duke> group=new ArrayList<>();
    static void benchmark(net.minecraft.server.level.ServerPlayer p,int ticks){
        var w=p.serverLevel();
        int groupId=ticks/600,age=ticks%600,step=age%60;
        if(ticks==0)p.teleportTo(w,3,167,-18,9,22);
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
                dummy.setGameMode(GameType.SURVIVAL);dummy.setPos(x,160,z-6);
                caster.hurt(caster.damageSources().playerAttack(dummy),3);caster.begin(REST,dummy);
                group.add(caster);
            }
        }
        for(int j=0;j<group.size();j++){
            Duke caster=group.get(j);
            if(step==8)caster.begin((j+age/60)%2==0?QUAKE:BLAST,caster.party.values().iterator().next().player);
            if(step>8&&step-8<of(caster.cast()).duration)caster.advance(step-8);
            caster.pulse();
        }
        if(step==25)System.out.println("[GROUP] group="+groupId+" cycle="+age/60+" count="+group.size());
    }
    static long prev;
    static final List<String> frames=new ArrayList<>();
    @SubscribeEvent public static void capture(TickEvent.RenderTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||tick<75)return;
        int n=tick,i=(n-135)/57;
        boolean third=!BENCH&&(i==2||i==3);
        mc.options.hideGui=third;
        mc.options.setCameraType(third?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON);
        long now=System.nanoTime();
        if(prev!=0)frames.add(n+","+(now-prev)/1e6);
        prev=now;
        if(!BENCH&&n>=135&&n<480)for(var actor:mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(50))){
            Art a=of(actor.cast());
            if(a!=QUAKE&&a!=BLAST)continue;
            int dt=actor.age()-a.hit;
            if(dt!=-4&&dt!=3&&!(dt==11&&i<3)&&!(dt==1&&i==1))continue;
            String k="v"+i+"_"+a+"_"+dt;
            if(seen.add(k)){
                System.out.println("[SHOT] "+k+" cam="+mc.options.getCameraType()+" yaw="+mc.player.getYRot()+" pitch="+mc.player.getXRot()+" fps="+mc.getFps()+" entities="+mc.level.getEntityCount()+" particles="+mc.particleEngine.countParticles()+" "+Arrays.toString(DukeClient.pose(actor).anchors));
                Screenshot.grab(new java.io.File(OUT),k+".png",mc.getMainRenderTarget(),msg->{});
            }
        }
        if(BENCH&&n>=3145&&seen.add("clear"))Screenshot.grab(new java.io.File(OUT),"clean.png",mc.getMainRenderTarget(),msg->{});
        if(n>=(BENCH?3160:3520)&&seen.add("done")){
            try{java.nio.file.Files.write(java.nio.file.Path.of(OUT,"frames.csv"),frames);}catch(Exception ex){ex.printStackTrace();}
            System.out.println("[FINISH] frames="+frames.size()+" shots="+(seen.size()-1)+" remaining="+mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(50)).size());
            mc.stop();
        }
    }
}
