package pvp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.puffish.skillsmod.SkillsMod;
import static pvp.Qinggong.*;

@Mod.EventBusSubscriber(modid="qinggong",value=Dist.CLIENT)
public class Probe {
 static boolean made; static int t, st;
 @SubscribeEvent public static void run(TickEvent.ClientTickEvent e){
  if(e.phase!=TickEvent.Phase.END)return;
  var mc=Minecraft.getInstance();
  if(!made && mc.screen!=null && !(mc.screen instanceof net.minecraftforge.client.gui.LoadingErrorScreen) && mc.getOverlay()==null){
   made=true;
   mc.createWorldOpenFlows().createFreshLevel("test"+System.nanoTime(),new LevelSettings("test",GameType.SURVIVAL,false,net.minecraft.world.Difficulty.PEACEFUL,false,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(42,false,false),r->r.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions());
  }
  var p=mc.player;
  if(p==null || mc.screen!=null || mc.getOverlay()!=null)return;
  if(t==0 && !p.onGround())return;
  t++;
  mc.options.keyJump.setDown(t==30 || t==35 || t==41 || t==90 || t==95 || t==150 || t==155 || t==165 || t==175);
  if(t==215 || t==225) p.connection.sendCommand("resetskills");
  if(t>25)System.out.println("QTEST "+t+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+p.getDeltaMovement()+" "+p.onGround()+" "+p.getHealth());
  if(t==245) mc.stop();
 }
 @SubscribeEvent public static void server(TickEvent.PlayerTickEvent e){
  if(!(e.player instanceof ServerPlayer p) || e.phase!=TickEvent.Phase.END)return;
  if(st==0 && !p.onGround())return;
  st++;
  if(st==1 || st==70 || st==135){
   for(String id:st==1?new String[]{"root_node","mobility_1","mobility_fall"}:new String[]{st==70?"mobility_plus":"mobility_triple"})
    SkillsMod.getInstance().unlockSkill(p,TREE,id);
  }
  if(st%10==0)System.out.println("QSERVER "+st+" "+p.getTags()+" "+SkillsMod.getInstance().getPointsLeft(p,TREE));
 }
}


