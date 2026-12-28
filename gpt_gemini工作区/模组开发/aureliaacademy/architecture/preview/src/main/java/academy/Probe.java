package academy;
import java.io.File;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
@Mod("whitecourtpreview")
public class Probe {
 @Mod.EventBusSubscriber(modid="whitecourtpreview",value=Dist.CLIENT)
 public static class Client {
 @SubscribeEvent public static void fog(net.minecraftforge.client.event.ViewportEvent.RenderFog e){if(started){e.setNearPlaneDistance(300f);e.setFarPlaneDistance(560f);e.setCanceled(true);}} static int tick=0, tile=0;static volatile int stage=0;static volatile boolean started=false;static int wait=0,view=0;
 static void cmd(MinecraftServer s,String c){s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),c);}
 static boolean check(MinecraftServer s){return s.overworld().getBlockState(new BlockPos(366,230,-27)).is(Blocks.POLISHED_DEEPSLATE)&&s.overworld().getBlockState(new BlockPos(408,230,-70)).is(Blocks.CYAN_GLAZED_TERRACOTTA);}
 static final double[][] views={{448.5,378,88.5,155,57},{408.5,235,103.5,180,-2},{370,235,43,-91,0},{465,250,-24,83,18}};
 static String[] labels={"01-campus","02-south-gate","03-cloister","04-court"};
 static void cam(ServerPlayer p,int i){double[] v=views[i];p.teleportTo(p.serverLevel(),v[0],v[1],v[2],(float)v[3],(float)v[4]);}
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||!started||stage>=2)return;MinecraftServer s=e.getServer();if(s.getPlayerList().getPlayers().isEmpty())return;ServerPlayer p=s.getPlayerList().getPlayers().get(0);if(!"VfxTester".equals(p.getScoreboardName()))return;
 try{tick++;if(tick==2){cmd(s,"gamemode spectator @a");cmd(s,"time set 4200");cmd(s,"gamerule doDaylightCycle false");cmd(s,"weather clear");cmd(s,"gamerule doWeatherCycle false");cam(p,0);cmd(s,"function whitecourt:load_chunks");}
 if(tick>75&&tick%3==0&&tile<105){int k=tile++,xx=(k%7)*32,zz=((k/7)%5)*32,y=(k/35)*32;String key="whitecourt:t_"+xx+"_"+y+"_"+zz;
 var loc=net.minecraft.resources.ResourceLocation.tryParse(key);if(loc!=null&&s.getStructureManager().get(loc).isPresent())cmd(s,"place template "+key+" "+(304+xx)+" "+(208+y)+" "+(-79+zz));}
 if(tile>=105&&tick%10==0){if(!check(s))throw new IllegalStateException("block probes failed");System.out.println("WHITECOURT_QA structure probes passed");stage=2;}
 }catch(Throwable problem){problem.printStackTrace();stage=99;}}
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();String out=System.getProperty("taotie.vfx.capture","");if(out.isBlank()||!mc.gameDirectory.toPath().toAbsolutePath().toString().replace('\\','/').contains("/tools/vfx/.work/")||mc.player==null||mc.getSingleplayerServer()==null||!"VfxTester".equals(mc.player.getScoreboardName()))return;
 started=true;mc.options.hideGui=true;mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);if(stage==99){mc.stop();return;}if(stage<2)return;wait++;
 if(wait==1&&view<views.length){int next=view;var s=mc.getSingleplayerServer();s.execute(()->cam(s.getPlayerList().getPlayers().get(0),next));}
 if(wait==150){try{File dst=new File(out,labels[view]+".png");try(var frame=Screenshot.takeScreenshot(mc.getMainRenderTarget())){frame.writeToFile(dst);}System.out.println("WHITECOURT_FRAME "+dst);}catch(Exception failure){failure.printStackTrace();stage=99;return;}}
 if(wait>=168){wait=0;view++;if(view>=views.length){System.out.println("WHITECOURT_COMPLETE");stage=99;}}
 }
 }
}
