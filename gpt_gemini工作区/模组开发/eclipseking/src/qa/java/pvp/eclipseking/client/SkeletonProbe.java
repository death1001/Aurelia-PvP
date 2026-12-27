package pvp.eclipseking.client;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.cache.GeckoLibCache;
import net.minecraft.client.player.AbstractClientPlayer;
import pvp.eclipseking.KingSync;
import org.joml.Vector3f;
import java.util.*;
/** Instrumented JAR only. Secures actual physical entry in both Epic Fight modes and samples render matrices. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class SkeletonProbe {
    static boolean modeSet;static long lastMode=-99;
    static Set<String> seen=new HashSet<>();
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void mode(TickEvent.ClientTickEvent e){
        var mc=Minecraft.getInstance(); if(!Boolean.getBoolean("king.rigtest")||mc.player==null||e.phase!=TickEvent.Phase.START)return;
        if(!KingSync.clientActive(mc.player.getUUID())){modeSet=false;return;}
        if(mc.player.tickCount%10!=0 || (long)mc.player.tickCount==lastMode)return;lastMode=mc.player.tickCount;
        boolean battle=Boolean.getBoolean("king.testbattle");
        try{
          var cap=Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
          Object p=cap.getMethod("getPlayerPatch", Player.class).invoke(null,mc.player);if(p==null)return;
          Class<?> patch=Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
          boolean current=(boolean)patch.getMethod("isEpicFightMode").invoke(p);
          if(current!=battle)patch.getMethod(battle?"toEpicFightMode":"toVanillaMode",boolean.class).invoke(p,true);
          boolean actual=(boolean)patch.getMethod("isEpicFightMode").invoke(p);
          if(!modeSet || actual!=battle){System.out.println("RIG MODE requested="+battle+" actual="+actual);modeSet=true;}
        }catch(ReflectiveOperationException x){throw new IllegalStateException("Unable to verify Epic Fight player mode",x);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true) public static void probe(RenderPlayerEvent.Pre e){
        if(!Boolean.getBoolean("king.rigtest")||!(e.getEntity() instanceof AbstractClientPlayer p)||!KingSync.clientActive(p.getUUID()))return;
        var model=GeckoLibCache.getBakedModels().get(KingRenderer.GEO);if(model==null)return;
        var pose=KingPose.sample(p,e.getPartialTick(),-100);int k=KingMotion.kind(pose);if(k==0)return;
        int t=(int)KingMotion.time(pose,k);boolean remote=p!=Minecraft.getInstance().player;
        if(!seen.add(k+"/"+t+"/"+remote))return;
        var rig=new KingRig(model.topLevelBones().get(0),pose);var g=rig.at("red_grip");var d=rig.axis();var hand=rig.at("hand_l");
        var a=new Vector3f(hand).sub(g);float along=a.dot(d);float gap=a.fma(-along,d).length();
        System.out.printf(Locale.ROOT,"RIG FRAME %s %d remote=%s canceledVanilla=%s blade=%.4f butt=%.4f shaftWrist=%.4f footL=%.4f footR=%.4f%n",KingMotion.N[k],t,remote,e.isCanceled(),g.y+d.y*2.16f+pose.elevation(),g.y-d.y*1.09f+pose.elevation(),gap,rig.at("foot_l").y,rig.at("foot_r").y);
    }
}