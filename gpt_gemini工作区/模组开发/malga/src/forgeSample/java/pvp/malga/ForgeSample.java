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
import net.minecraftforge.fml.ModList;
import net.minecraftforge.common.util.FakePlayer;
import com.mojang.authlib.GameProfile;
import static pvp.malga.Art.*;

@Mod.EventBusSubscriber(modid="malga",value=Dist.CLIENT)
public class ForgeSample {
    static final String OUT=System.getProperty("taotie.vfx.capture","");
    static {
        var root=(org.apache.logging.log4j.core.Logger)org.apache.logging.log4j.LogManager.getRootLogger();
        root.addFilter(new org.apache.logging.log4j.core.filter.AbstractFilter(){
            @Override public Result filter(org.apache.logging.log4j.core.LogEvent evt){
                if(evt.getLoggerName().contains("GlDebug") && evt.getMessage().getFormattedMessage().contains("GL_INVALID_ENUM")){
                    for(var el:Thread.currentThread().getStackTrace()){
                        String name=el.getClassName();
                        if(name.contains("Effek")||name.contains("aaaparticles")||name.contains("malga")||name.contains("lwjgl"))
                            System.err.println("[GLTRACE] "+el);
                    }
                }
                return Result.NEUTRAL;
            }
        });
    }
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
            p.teleportTo(w,.5,162,-9,0,12);
            w.setDayTime(5700);w.setWeatherParameters(100000,0,false,false);
            for(int x=-13;x<=13;x++)for(int z=-16;z<=10;z++)
                w.setBlock(new BlockPos(x,159,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),2);
            for(int y=160;y<165;y++)w.setBlock(new BlockPos(-2,y,-2),Blocks.BLACKSTONE.defaultBlockState(),2);
        }
        if(tick==140){
            for(int y=160;y<165;y++)w.removeBlock(new BlockPos(-2,y,-2),false);
            p.teleportTo(w,3,163,-9,16,18);
            b=Malga.DUKE.get().create(w);b.moveTo(.5,160,.5,180,0);b.yBodyRot=b.yHeadRot=180;
            w.addFreshEntity(b);
            target=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"Sample"));
            target.setGameMode(GameType.SURVIVAL);target.setPos(.5,160,-5);
            b.hurt(b.damageSources().playerAttack(target),3);b.setNoAi(true);b.begin(REST,target);
        }
        if(tick>=160&&tick<280){
            int t=(tick-160)%40;
            if(t==0)b.begin(tick<200?A3:tick<240?QUAKE:BLAST,target);
            else if(t<of(b.cast()).duration)b.advance(t);
        }
    }
    static long prev;
    static final List<Long> frames=new ArrayList<>();
    @SubscribeEvent public static void capture(TickEvent.RenderTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||tick<80)return;
        int n=tick;mc.options.hideGui=false;mc.options.setCameraType(CameraType.FIRST_PERSON);
        long now=System.nanoTime();if(prev!=0)frames.add(now-prev);prev=now;
        if(n>=105&&n<115&&seen.add("aaa")&&ModList.get().isLoaded("aaa_particles")){
            for(int x:new int[]{-2,2}){
                var info=mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo.create(mc.level,Malga.id("anvil")).position(new Vec3(x+.5,160.75,.5)).scale(1.6f);
                mod.chloeprime.aaaparticles.api.common.AAALevel.addParticle(mc.level,true,info);
            }
        }
        for(int k:new int[]{99,108,173,213,219,255})if(n>=k&&n<k+3&&seen.add("s"+k)){
            for(var actor:mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(40))){
                System.out.println("[ANCHOR] "+of(actor.cast())+" "+actor.age()+" hp="+actor.getHealth()+" "+Arrays.toString(DukeClient.pose(actor).anchors));
            }
            System.out.println("[SAMPLE] "+n+" "+mc.options.graphicsMode().get()+" yaw="+mc.player.getYRot()+" pitch="+mc.player.getXRot());
            Screenshot.grab(new java.io.File(OUT),"s"+k+".png",mc.getMainRenderTarget(),msg->{});
        }
        if(n>285&&seen.add("done")){
            Collections.sort(frames);int size=frames.size();
            System.out.println("[FRAME] "+size+" p95="+frames.get(size*95/100)/1e6+" p99="+frames.get(size*99/100)/1e6+" max="+frames.get(size-1)/1e6);
            mc.stop();
        }
    }
}
