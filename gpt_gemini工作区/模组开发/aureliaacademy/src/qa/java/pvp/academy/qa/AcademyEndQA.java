package pvp.academy.qa;

import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.academy.*;
import pvp.academy.client.AcademyClient;

/** Isolated QA ONLY. The driving fixture can place the player next to exercises; it cannot certify attendance.
 * All credits below are read back from authoritative course progression; never call Academy.proof/ui.
 * Client controls use the actual game mappings and render/HUD; separate from human or latency testing. */
@Mod.EventBusSubscriber(modid="aureliaacademy",value=Dist.CLIENT)
public final class AcademyEndQA {
 static final org.slf4j.Logger L=com.mojang.logging.LogUtils.getLogger();
 static final String FLAG="aurelia.academy.endqa";
 static final ResourceKey<Level> DIM=ResourceKey.create(Registries.DIMENSION,new ResourceLocation("aurelia:training_ground"));
 static final List<String> PASS=new ArrayList<>(),FAIL=new ArrayList<>();
 static volatile boolean armed,finished,ok,iso;static volatile String authoritative="";
 static int age,t,lastIndex=-1,at,stage,off,held;
 static String clientLast="",serverLast="",oldHall="";static int ca,sa;
 static ListTag saved;
 static void chk(String s,boolean pass){if(!pass)throw new IllegalStateException(s);L.info("ACADEMY_END_CHECK {}",s);}
 static void cmd(MinecraftServer s,String c){s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),c);}
 static int as(ServerPlayer p,String c){return p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),c);}
 static void logFail(String x){FAIL.add(x);L.error("ACADEMY_END_BLOCKED {}",x);}
 static int mask(ServerPlayer p,String name){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("AureliaAcademyHistory_v1").getInt(name);}
 static void seed(ServerPlayer p){
   p.getInventory().clearContent();var a=new ItemStack(Items.MAP,3);a.setHoverName(Component.literal("Whitecourt end-to-end sentinel"));a.getOrCreateTag().putString("fixture","keep");
   p.getInventory().setItem(2,a);p.getInventory().setItem(36,new ItemStack(Items.LEATHER_BOOTS));p.getInventory().setItem(40,new ItemStack(Items.AMETHYST_SHARD,7));p.getInventory().selected=2;
   p.totalExperience=99;p.experienceLevel=7;p.experienceProgress=.625f;saved=p.getInventory().save(new ListTag()).copy();
 }
 static void release(Minecraft m){m.options.keyUp.setDown(false);m.options.keySprint.setDown(false);m.options.keyJump.setDown(false);m.options.keyShift.setDown(false);}
 static void stance(ServerPlayer p,double x,double y,double z,float yaw){p.teleportTo(p.serverLevel(),x,y,z,yaw,0);p.setDeltaMovement(0,0,0);}
 static volatile int jumpSegment;
 static void moveSrv(ServerPlayer p,String k,int n){
   if(k.equals("walk")&&n==1) stance(p,324.5,231,35.5,180);
   if(k.equals("jump")&&n==1){jumpSegment=0;stance(p,329.5,232,32.5,-90);}
   if(k.equals("jump")&&jumpSegment==0&&p.onGround()&&Math.abs(p.getY()-233)<.25&&p.getX()>332.99&&p.getX()<335.99){
     // Server player tick has observed the middle landing before this end-tick.
     jumpSegment=1;stance(p,339.5,233,32.5,-90);
   }
   if(k.equals("sneak")&&n==1)stance(p,322.5,231,44.5,-90);
   if(k.equals("sprint")&&n==1)stance(p,325.5,231,44.5,-90);
 }
 static void moveCli(Minecraft m,String k,int n){
  if(n<8)return;
  if(k.equals("walk")){m.player.setYRot(180);m.options.keyUp.setDown(true);m.options.keyJump.setDown(true);}
  if(k.equals("jump")){m.player.setYRot(-90);m.options.keySprint.setDown(true);m.options.keyUp.setDown(true);
    if(jumpSegment==0)m.options.keyJump.setDown(m.player.getX()>=330.30&&m.player.getX()<333.3);
    else m.options.keyJump.setDown(false);}
  if(k.equals("sneak")||k.equals("sprint")){m.player.setYRot(-90);m.options.keyUp.setDown(true);m.options.keyShift.setDown(k.equals("sneak"));m.options.keySprint.setDown(k.equals("sprint"));}
  if(k.equals("camera")&&n==12)KeyMapping.click(m.options.keyTogglePerspective.getKey());
 }
 static String driver(String i){return switch(i){case "combat","weapon","professions"->"CombatPilot";case "loot","team"->"SupplyPilot";default->"";};}
 static final Map<String,java.lang.reflect.Method> METHODS=new java.util.concurrent.ConcurrentHashMap<>();
 static Object invoke(String type,String method,Class<?>[] sig,Object... vals)throws Exception {
  String key=type+"."+method;var m=METHODS.get(key);if(m==null){m=Class.forName("pvp.academy.qa."+type).getMethod(method,sig);METHODS.put(key,m);}try{return m.invoke(null,vals);}catch(java.lang.reflect.InvocationTargetException e){throw new IllegalStateException(key,e.getCause());}
 }
 static volatile String clientError="";
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
  if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean(FLAG))return;
  var mc=Minecraft.getInstance();if(finished){if(++off==4&&ok)try(var pic=net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())){pic.writeToFile(new java.io.File(System.getProperty("taotie.vfx.capture"),"academy-verified.png"));}catch(Exception ex){L.error("ACADEMY_END_FAIL capture",ex);}
   if(off>=12)mc.stop();return;}
  if(mc.player==null||mc.getSingleplayerServer()==null||!"VfxTester".equals(mc.player.getScoreboardName())||!mc.gameDirectory.getAbsolutePath().replace('\\','/').toLowerCase(Locale.ROOT).contains("/tools/vfx/.work/vfx_client_v2/runs/qa-"))return;
  armed=true;if(iso)return;
  var v=AcademyClient.view();String k=v.expected();if(!k.equals(clientLast)){release(mc);if(CombatPilot.handles(clientLast))CombatPilot.release();if(clientLast.startsWith("loot_")||clientLast.startsWith("team_"))try{invoke("SupplyPilot","client",new Class<?>[]{String.class,int.class},"",1);}catch(Exception ex){L.error("input release failed",ex);}clientLast=k;ca=0;}
  if(!k.equals(authoritative)||k.isEmpty()){if(mc.screen!=null&&mc.screen.isPauseScreen()&&!k.equals(authoritative))mc.screen.onClose();return;}
  ca++;try{String d=driver(v.hall());if(!d.isEmpty())invoke(d,"client",new Class<?>[]{String.class,int.class},k,ca);else moveCli(mc,k,ca);}
  catch(Throwable ex){if(clientError.isEmpty()){clientError=ex.toString();L.error("ACADEMY_END_CLIENT_ERROR {}",k,ex);}}
 }
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
  if(!armed||finished||e.phase!=TickEvent.Phase.END)return;var s=e.getServer();if(!s.isSingleplayer())return;
  var p=s.getPlayerList().getPlayerByName("VfxTester");if(p==null)return;
  try{t++;if(stage==0){if(t<12)return;
    chk("no auto-install",s.getScoreboard().getObjective("ac_build")==null);cmd(s,"gamemode adventure @a");cmd(s,"gamerule doMobSpawning false");cmd(s,"gamerule doDaylightCycle false");cmd(s,"time set noon");cmd(s,"scoreboard objectives add alba dummy");cmd(s,"scoreboard players set #state alba 0");
    var l=new BlockPos(13680,74,-2336);for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){p.serverLevel().setBlockAndUpdate(l.offset(x,0,z),Blocks.SMOOTH_QUARTZ.defaultBlockState());for(int j=1;j<=8;j++)p.serverLevel().setBlockAndUpdate(l.offset(x,j,z),Blocks.AIR.defaultBlockState());}
    p.teleportTo(s.overworld(),13680.5,75,-2335.5,0,0);seed(p);chk("refuses incomplete building",as(p,"academy enter")==0&&!Academy.active(p));cmd(s,"function whitecourt:install");stage=1;return;}
   if(stage==1){var b=s.getScoreboard();var o=b.getObjective("ac_build");if(t>1600)throw new IllegalStateException("build timed out");
    if(o==null||b.getOrCreatePlayerScore("#complete",o).getScore()!=1)return;
    chk("64 actual installed tiles",b.getOrCreatePlayerScore("#tile",o).getScore()==64);
    var w=s.getLevel(DIM);chk("target floor actual",w!=null&&!w.getBlockState(new BlockPos(408,230,73)).isAir());
    cmd(s,"function whitecourt:install");chk("double install no active/tile reset",b.getOrCreatePlayerScore("#tile",o).getScore()==64&&b.getOrCreatePlayerScore("#active",o).getScore()!=1);
    chk("voluntary admission and correct dimension",as(p,"academy enter")==1&&p.serverLevel()==w);stage=2;return;}
   if(stage==2){
    String hall=Academy.hall(p);int i=Coursebook.index(hall);String k=i<0?"":Coursebook.HALLS.get(i).tasks().get(Academy.step(p)).id();
    if(!k.equals(serverLast)){
      if(!serverLast.isEmpty()){PASS.add(serverLast);L.info("ACADEMY_END_STEP {} {} (authoritative next: {})",PASS.size(),serverLast,k);}
      sa=0;serverLast=k;
    }
    authoritative=k;
    if(k.isEmpty()){if(++held<8)return;held=0;if(lastIndex>=5){stage=3;at=t;return;}
     int next=++lastIndex;String id=Coursebook.HALLS.get(next).id();
     chk("real admission to "+id,as(p,"academy lesson "+id)==1);return;}
    held=0;sa++;String d=driver(hall);
    try{if(!clientError.isEmpty())throw new IllegalStateException(clientError);
     if(sa>360)throw new IllegalStateException("360-tick limit feet="+p.position()+" grounded="+p.onGround()+" target="+Academy.step(p));
     if(!d.isEmpty())invoke(d,"server",new Class<?>[]{ServerPlayer.class,String.class,int.class},p,k,sa);else moveSrv(p,k,sa);
    }catch(Throwable ex){logFail(hall+"/"+k+": "+ex);L.error("ACADEMY_END_SCOPE_EXCEPTION",ex);clientError="";serverLast="";authoritative="";as(p,"academy skip");}return;}
   if(stage==3){if(t-at==1){L.info("ACADEMY_END_MASK complete={} skipped={} pass={}",mask(p,"completed"),mask(p,"skipped"),PASS);
     if(mask(p,"completed")!=63||mask(p,"skipped")!=0||PASS.size()!=29)logFail("not all 29 steps proven");
     stance(p,408.5,231,-70.5,180);}
    if(t-at>80)throw new IllegalStateException("north gate exit timeout: "+p.position()+" "+p.level().dimension());
    if(Academy.active(p))return;
    if(p.serverLevel()!=s.overworld()||p.distanceToSqr(13680.5,75,-2335.5)>=4){if(t-at%80==1||t-at<8)L.info("ACADEMY_END_RETURN waiting actual {} pos {}",p.level().dimension(),p.position());if(t-at<35)return;logFail("north gate returned to unexpected "+p.position()+" "+p.level().dimension());p.teleportTo(s.overworld(),13680.5,75,-2335.5,0,0);}else chk("north exit home",true);
    chk("full property NBT / original slot / level / XP restored",saved.equals(p.getInventory().save(new ListTag()))&&p.getInventory().selected==2&&p.experienceLevel==7&&p.totalExperience==99&&p.experienceProgress==.625f);
    iso=true;stage=4;at=t;return;}
   if(stage==4){if(t-at>450)throw new IllegalStateException("secondary scenarios timeout");
     if(!(boolean)invoke("IsolationPilot","tick",new Class<?>[]{ServerPlayer.class,int.class},p,t-at))return;
     ok=FAIL.isEmpty();L.info("ACADEMY_END_{} verified={} blocked={} scope=integrated-native-not-human",ok?"PASS":"FAIL",PASS,FAIL);finished=true;}
  }catch(Throwable x){L.error("ACADEMY_END_FAIL stage={} at={} steps={} failed={}",stage,t,PASS,FAIL,x);finished=true;}
 }
}