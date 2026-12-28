package pvp.academy.client;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.academy.Academy;
import pvp.academy.Coursebook;
import java.io.File;

/** QA-only: opt-in, private launcher/new world/VfxTester required. Captures the real framebuffer, not a drawn mockup. */
@Mod.EventBusSubscriber(modid="aureliaacademy",value=Dist.CLIENT)
public final class AcademyGuideQA {
 private static final org.slf4j.Logger LOG=LogUtils.getLogger();
 private static volatile boolean armed,ready,failed;
 private static int ts,step,t,checks,wait;private static String out;
 private static void check(boolean b,String what){if(!b)throw new IllegalStateException(what);LOG.info("ACADEMY_GUIDE_OK {} {}",++checks,what);}
 private static void fail(Exception ex){if(!failed){LOG.error("ACADEMY_GUIDE_FAIL",ex);failed=true;}}
 private static void sys(MinecraftServer s,String c){s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),c);}
 private static void shot(Minecraft mc,String file)throws Exception{try(var frame=net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())){frame.writeToFile(new File(out,file));}LOG.info("ACADEMY_GUIDE_CAPTURE {} scaled={}x{}",file,mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight());}
 private static void button(Minecraft mc,String text){if(!(mc.screen instanceof GuideScreen g))throw new IllegalStateException("guide not open");
   Button b=g.children().stream().filter(x->x instanceof Button).map(x->(Button)x).filter(x->x.active&&x.getMessage().getString().equals(text)).findFirst().orElseThrow();
   b.onPress();
 }
 private static void open(){check(ClientCommandHandler.runCommand("academyguide"),"native client command dispatched");}
 private static void go(int s){step=s;t=0;}
 private static void as(Minecraft mc,String c){mc.player.connection.sendCommand("academy "+c);}
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
   if(!armed||ready||failed||e.phase!=TickEvent.Phase.END)return;var s=e.getServer();if(!s.isSingleplayer()||s.getPlayerList().getPlayerCount()!=1)return;
   var p=s.getPlayerList().getPlayers().get(0);if(!"VfxTester".equals(p.getScoreboardName()))return;
   try{if(++ts==2){
     sys(s,"gamemode adventure @a");sys(s,"gamerule doMobSpawning false");sys(s,"gamerule doDaylightCycle false");sys(s,"time set noon");
     var lobby=new BlockPos(13680,74,-2336);for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++){s.overworld().setBlockAndUpdate(lobby.offset(i,0,j),Blocks.SMOOTH_QUARTZ.defaultBlockState());for(int k=1;k<=6;k++)s.overworld().setBlockAndUpdate(lobby.offset(i,k,j),Blocks.AIR.defaultBlockState());}
     p.teleportTo(s.overworld(),13680.5,75,-2335.5,0,0);sys(s,"scoreboard objectives add alba dummy");sys(s,"scoreboard players set #state alba 0");
     sys(s,"function whitecourt:install");
   }
   var b=s.getScoreboard();var o=b.getObjective("ac_build");if(o!=null&&b.hasPlayerScore("#complete",o)&&b.getOrCreatePlayerScore("#complete",o).getScore()==1){check(b.getOrCreatePlayerScore("#tile",o).getScore()==64,"64/64 real academy pieces installed");ready=true;}
   if(ts>1600)throw new IllegalStateException("installed building did not become ready");
   }catch(Exception ex){fail(ex);}
 }
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
  if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean("aurelia.academy.guideqa"))return;
  var mc=Minecraft.getInstance();if(failed){mc.stop();return;}
  if(mc.player==null||mc.getSingleplayerServer()==null||!"VfxTester".equals(mc.player.getScoreboardName()))return;
  String dir=mc.gameDirectory.getAbsolutePath().replace('\\','/').toLowerCase(java.util.Locale.ROOT);out=System.getProperty("taotie.vfx.capture","");
  if(!dir.contains("/tools/vfx/.work/vfx_client_v2/runs/qa-")||out.isBlank())return;armed=true;
  if(!ready)return;
  try{
   ++t;if(t>300)throw new IllegalStateException("time out at UI phase "+step+" view="+AcademyClient.view()+" screen="+mc.screen);
   var v=AcademyClient.view();
   switch(step){
    case 0->{if(t<25)return;check(!GuideText.member(v),"at lobby: no personal session, no academy HUD");mc.options.guiScale().set(2);mc.resizeDisplay();open();go(1);}
    case 1->{if(!(mc.screen instanceof GuideScreen)||t<6)return;button(mc,"自愿入院");check(!GuideText.member(v),"first activation is consent prompt, not teleport");button(mc,"取消");button(mc,"自愿入院");button(mc,"确认");go(2);}
    case 2->{if(!AcademyGuide.inside(mc,v)||v.active())return;if(t<85){mc.player.setYRot(132);mc.player.setXRot(-7);return;}check(v.nonce()>0&&GuideText.next(v,-1)==0,"empty hall + nonce at entry; first route points to western courtyard");mc.gui.getChat().clearMessages(false);shot(mc,"01-south-gate.png");open();go(3);}
    case 3->{if(!(mc.screen instanceof GuideScreen)||t<12)return;shot(mc,"02-handbook.png");button(mc,"前往下一厅");go(4);}
    case 4->{if(!v.expects("walk")||t<32)return;check(GuideText.keys(GuideText.cue("walk")).contains(GuideText.key("key.forward")),"move key labels use active binding");
      check(GuideText.cue("loot_reload").keys()[0].equals("key.swapOffhand"),"reload reads context swap mapping, not standalone TaCZ grave key");
      for(var hall:Coursebook.HALLS) for(var task:hall.tasks())check(!GuideText.cue(task.id()).heading().startsWith("等待"),"localized instruction: "+task.id());
      mc.options.guiScale().set(3);mc.resizeDisplay();mc.player.setYRot(145);mc.player.setXRot(-5);mc.gui.getChat().clearMessages(false);go(5);}
    case 5->{if(t<30)return;shot(mc,"03-footwork.png");open();go(6);}
    case 6->{if(!(mc.screen instanceof GuideScreen)||t<6)return;button(mc,"跳过本厅");button(mc,"取消");check(AcademyClient.view().expects("walk"),"cancel skip does not grant progress");button(mc,"跳过本厅");button(mc,"确认");go(7);}
    case 7->{if(v.active()||(v.skipMask()&1)==0)return;check((v.completeMask()&1)==0&&GuideText.next(v,0)==1,"skip different from practical pass and route advances");as(mc,"lesson team");go(8);}
    case 8->{if(!v.expects("team_roster")||t<10)return;mc.setScreen(new InventoryScreen(mc.player));go(9);}
    case 9->{if(t<9)return;check(mc.screen instanceof InventoryScreen&&AcademyClient.view().expects("team_roster"),"native inventory retains ownership without false roster progression");mc.setScreen(null);open();go(10);}
    case 10->{if(!(mc.screen instanceof GuideScreen)||t<8)return;button(mc,"重试本厅");button(mc,"确认");go(11);}
    case 11->{if(!v.expects("team_roster")||t<8)return;open();go(12);}
    case 12->{if(!(mc.screen instanceof GuideScreen)||t<8)return;button(mc,"离院归还");button(mc,"确认");go(13);}
    case 13->{if(v.nonce()!=0||mc.level.dimension()!=net.minecraft.world.level.Level.OVERWORLD||t<12)return;check(!AcademyGuide.inside(mc,v),"exit returns to overworld, no academy HUD");
      LOG.info("ACADEMY_GUIDE_PASS {} checks; own UI route + consent/skip/retry/exit; no hardware/multiplayer claim",checks);mc.stop();}
   }
  }catch(Exception ex){fail(ex);}
 }
}