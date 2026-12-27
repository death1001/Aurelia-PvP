package pvp.eclipseking;
import net.minecraft.client.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Isolated extra probe never included in the release. No mocked casts and no calls to input on the server. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class SkeletonInterruptQA {
 static boolean on(){return Boolean.getBoolean("king.interrupt");}
 static int step=0,t=0,started=0; static volatile boolean filled=false,ending=false;
 @SubscribeEvent public static void setup(TickEvent.ServerTickEvent e){
  if(!on()||filled||!ModelQA.ready||e.phase!=TickEvent.Phase.END)return;
  var p=e.getServer().getPlayerList().getPlayers().get(0);var r=Regalia.of(p);r.d.putInt("sun",8);KingSync.broadcast(p,true);filled=true;
 }
 static void next(){step++;started=t;}
 @SubscribeEvent public static void frame(TickEvent.ClientTickEvent e){
  if(!on()||!filled||e.phase!=TickEvent.Phase.END||ending)return;
  var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;if(++t>450){ModelQA.failed=true;System.out.println("INTERRUPT FAILED step="+step);return;}
  var id=mc.player.getUUID();var s=KingSync.get(id);
  if(s==null)return;
  var v=KingSync.skills().stream().filter(a->a.actor().equals(id)).findFirst().orElse(null);
  if(t<10)return;
  mc.setWindowActive(true);mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.options.hideGui=true;
  switch(step){
   case 0->{RoyalQA.input(70);next();}
   case 1->{if(v!=null && v.kind()==9 && mc.level.getGameTime()-v.start()>=18){ModelQA.snap("interrupt-01-channel-F");RoyalQA.input(70);next();}}
   case 2->{if(v==null && t-started>=4){ModelQA.snap("interrupt-02-F-canceled");next();}}
   case 3->{if(t-started>60){RoyalQA.input(81);next();}}
   case 4->{if(v!=null && v.kind()==6 && mc.level.getGameTime()-v.start()>=7){ModelQA.snap("interrupt-03-Q-after-F");next();}}
   case 5->{if(v==null && t-started>5){ModelQA.snap("interrupt-04-idle");RoyalQA.input(69);next();}}
   case 6->{if(v!=null && v.kind()==7 && mc.level.getGameTime()-v.start()>=13){ModelQA.snap("interrupt-05-E-moving");RoyalQA.input(69);next();}}
   case 7->{if(v!=null && v.kind()==7 && v.end()>=0){if(v.end()>=22)throw new IllegalStateException("No early E");ModelQA.snap("interrupt-06-E-brake");next();}}
   case 8->{if(v==null && t-started>=5){ModelQA.snap("interrupt-07-restored");System.out.println("INTERRUPT COMPLETE F cancel > Q > E early stop > idle");ending=true;mc.getSingleplayerServer().execute(()->{var p=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);Transformation.end(p);ModelQA.done=true;});}}
  }
 }
}