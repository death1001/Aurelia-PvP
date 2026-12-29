package tribunal;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameType;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.level.block.Blocks;
import java.io.File;
@Mod("tribunalqa")
public class QA {
 @Mod.EventBusSubscriber(modid="tribunalqa",value=Dist.CLIENT)
 public static class Driver{
 static volatile String shot;
 static int t=-30;
 static boolean done; static int waiting; static boolean requested;
 static final String OUT=System.getProperty("taotie.vfx.capture","");
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||OUT.isEmpty()||e.getServer().getPlayerCount()==0)return;
  var p=e.getServer().getPlayerList().getPlayers().get(0);var w=p.serverLevel();
  switch(++t){
  case 0 -> {p.setGameMode(GameType.SPECTATOR);p.teleportTo(w,14672.5,30,-2159.5,0,0);}
  case 120 -> {
   var src=e.getServer().createCommandSourceStack().withPermission(4).withSuppressedOutput();
   int n=e.getServer().getCommands().performPrefixedCommand(src,"execute in minecraft:overworld run place template tribunalqa:tribunal 14652 -36 -2180");
   if(n==0)throw new AssertionError("template failed");
   int count=0;
   for(int z=-14;z<=14;z++)for(int x=-14;x<=14;x++)if(x*x+z*z<=196){
    if(w.getBlockState(new BlockPos(14672+x,-35,-2160+z)).isAir())throw new AssertionError("hole");
    for(int y=-34;y<=-30;y++){
      if(!w.getBlockState(new BlockPos(14672+x,y,-2160+z)).isAir())throw new AssertionError("combat obstruction");
    }
    count++;
   }
   for(int x:new int[]{14660,14684}){
    if(!w.getBlockState(new BlockPos(x,-35,-2160)).is(Blocks.OCHRE_FROGLIGHT))throw new AssertionError("spawn light");
   }
   System.out.println("[TRIBUNAL] plan placement and flat "+count+" center tiles pass");
  }
  case 130 -> {p.teleportTo(w,14672.5,-34,-2145.5,180,0);p.setGameMode(GameType.CREATIVE);}
  case 180 -> shot="01_central_eclipse.png";
  case 195 -> p.teleportTo(w,14660.5,-34,-2159.5,-90,0);
  case 215 -> shot="02_spawn_east.png";
  case 230 -> p.teleportTo(w,14680.5,-30,-2150.5,148,-18);
  case 250 -> shot="03_domed_vault.png";
  case 270 -> done=true;
  }
 }
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){
  if(e.phase!=TickEvent.Phase.END||OUT.isEmpty())return;
  var mc=Minecraft.getInstance();if(mc.level==null){ if(mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen && ++waiting>90 && !requested){requested=true;mc.createWorldOpenFlows().loadLevel(mc.screen,"tribunal_space"); System.out.println("[TRIBUNAL] QA world open requested");}else if(requested && ++waiting>1200){System.out.println("[TRIBUNAL] QA world open failure, shutdown");mc.stop();}return;}
  if(shot!=null){var s=shot;shot=null;mc.options.hideGui=true;Screenshot.grab(new File(OUT),s,mc.getMainRenderTarget(),m->{});System.out.println("[TRIBUNAL] Captured "+s);}
  if(done){done=false;mc.stop();}
 }
 }
}
