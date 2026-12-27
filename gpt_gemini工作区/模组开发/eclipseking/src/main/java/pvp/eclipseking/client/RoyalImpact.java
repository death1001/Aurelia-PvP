package pvp.eclipseking.client;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.*;
/** Roll about the optical axis, so neither the reticle direction nor server aim wanders. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class RoyalImpact {
 private static double pulse(double t,double length,double degrees,double distance,double radius){
   if(t<0||t>=length||distance>=radius)return 0;
   double f=t/length,env=(1-f)*(1-f)*Math.min(1,t*2);return degrees*env*(1-distance/radius)*Math.sin(f*8.8);
 }
 @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e){
  var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||!HudLayout.SPEC.isLoaded())return;
  double scale=HudLayout.IMPULSE.get();if(scale<.001)return;
  double dt=e.getPartialTick(),now=mc.level.getGameTime()+dt,sum=0;var cam=e.getCamera().getPosition();
  for(var p:mc.level.players()){double d=p.position().distanceTo(cam);if(d>18)continue;var s=KingSync.get(p.getUUID());if(s==null)continue;
   if(s.melee()==3)sum+=pulse(s.meleeFrame((float)(now-s.meleeStart()))-13,7,1.8,d,16);
   if(s.shiftStart()>=0)sum+=pulse(now-s.shiftStart()-10,8,1.4,d,17);if(s.flash()>=0)sum+=pulse(now-s.flash(),4,.9,d,8);}
  for(var s:KingSync.skills()){if(!RoyalVisuals.current(s))continue;double t=now-s.start(),d=cam.distanceTo(s.origin());
   switch(s.kind()){case 6->sum+=pulse(t-9,7,2.05,d,18);case 7->{if(s.end()>=0)sum+=pulse(t-s.end(),7,1.65,s.position().distanceTo(cam),12);}
    case 9->sum+=pulse(t-64,7,1.7,d,14);case 11->sum+=pulse(t-100,11,3.5,d,40);}}
  e.setRoll(e.getRoll()+(float)Math.max(-2.4,Math.min(2.4,sum*scale)));
 }
}