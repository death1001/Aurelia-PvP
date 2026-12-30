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
   if(s.shiftStart()>=0)sum+=pulse(now-s.shiftStart()-10,8,1.4,d,17);
  }
  double quake=0;
  for(var v:KingSync.skills())if(v.kind()==12&&RoyalVisuals.current(v)){
    double q=pulse(now-v.start()-40,6,.82,v.origin().distanceTo(cam),48);
    if(Math.abs(q)>Math.abs(quake))quake=q;
  }
  sum+=quake;
  var hit=KingSync.latest(mc.player.getUUID());
  if(hit!=null){
    double strength=switch(hit.kind()){
        case NORMAL -> .88; case FINISH -> 1.85; case COUNTER -> 1.5;
        case SKILL -> 1.24; case PARRY -> .95; case DOMAIN,GUARD -> .26;
    };
    double t=now-hit.tick();
    sum+=pulse(t,strength>1.4?5:3.5,hit.incoming()?-.65*strength:strength,0,1);
  }
  e.setRoll(e.getRoll()+(float)Math.max(-1.55,Math.min(1.55,sum*scale)));
 }
}