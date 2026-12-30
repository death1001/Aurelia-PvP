package pvp.eclipseking.client;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.KingSync;
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class RoyalSky {
 @Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
 public static class Resources {@SubscribeEvent public static void register(RegisterShadersEvent e) throws java.io.IOException {Sky.register(e);}}
 public static boolean replacesVanillaClouds(){
  var mc=Minecraft.getInstance();if(mc.level==null||!Sky.available()||!mc.level.dimensionType().hasSkyLight()||mc.gameRenderer.getMainCamera().getFluidInCamera()!=net.minecraft.world.level.material.FogType.NONE)return false;
  return RoyalVisuals.skyBlend>.28f||TotalityFX.dark()>.28f;
 }
 @SubscribeEvent public static void draw(RenderLevelStageEvent e){
  var st=e.getStage();if(st!=RenderLevelStageEvent.Stage.AFTER_SKY&&st!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
  var mc=Minecraft.getInstance();if(mc.level==null||!mc.level.dimensionType().hasSkyLight())return;
  boolean late=ShaderPackSky.active();if((late&&st!=RenderLevelStageEvent.Stage.AFTER_LEVEL)||(!late&&st!=RenderLevelStageEvent.Stage.AFTER_SKY))return;
  float best=RoyalVisuals.skyBlend,age=-1,weight=0;var cam=e.getCamera().getPosition();
  for(var v:KingSync.skills())if(v.kind()==11&&RoyalVisuals.current(v)){
   float t=RoyalVisuals.age(v)+e.getPartialTick();
   float w=(float)(TotalityFX.sat((96-cam.distanceTo(v.origin()))/32)*TotalityFX.sat(t/19)*TotalityFX.sat((134-t)/29));
   if(w>weight){weight=w;age=t;best=Math.max(best,w);}
  }
  if(best>.001f)Sky.draw(e,age,best,((mc.level.getGameTime()%24000L)+e.getPartialTick())/20f,late);
 }
}