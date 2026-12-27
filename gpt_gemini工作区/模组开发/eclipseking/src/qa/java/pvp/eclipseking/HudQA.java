package pvp.eclipseking;

import java.util.*;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.client.CrownHUD;
import static pvp.eclipseking.HudChannel.*;

/** QA-only: real integrated server and native framebuffer. Formal enemy roster is a scoped fixture;
 * only one human-client process is launched. Nothing here ships in the release. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class HudQA{
 static final boolean ON=Boolean.getBoolean("king.hud");
 static final String[] SHOTS={"01-crown","02-ready","03-cooldown","04-core","05-domain","06-hunter","07-danger","08-safe","09-spectator","10-restored"};
 static volatile int step=0,serverStep=-1;static int frames;static boolean rebound,clicked;
 static final boolean COMPAT=Boolean.getBoolean("king.hudCompat");static int mapFrames;static boolean mapDone;
 static FakePlayer boss,ally;static UUID token;static Object round;
 static void gameMode(ServerPlayer p,GameType m){if(p.gameMode.getGameModeForPlayer()!=m)p.setGameMode(m);}
 static void initHunter(ServerPlayer p)throws Exception{
  Transformation.end(p);token=UUID.randomUUID();boss=new FakePlayer(p.serverLevel(),new GameProfile(UUID.randomUUID(),"CrownHudFixture"));
  ally=new FakePlayer(p.serverLevel(),new GameProfile(UUID.randomUUID(),"WingHudFixture"));
  boss.setPos(p.getX()+6,p.getY(),p.getZ()+6);ally.setPos(p.getX()-7,p.getY(),p.getZ());
  String err=Transformation.equip(boss,null,false,token,2);if(err!=null)throw new AssertionError(err);
  var ctor=Class.forName("pvp.pvpbattle.RaidRound").getDeclaredConstructors()[0];ctor.setAccessible(true);
  round=ctor.newInstance(token,boss.getUUID(),Map.of(p.getUUID(),"t2",ally.getUUID(),"t2",boss.getUUID(),"t1"));
  var r=Regalia.of(boss);r.d.putFloat("hp",287.5f);r.d.putInt("form",2);r.d.putInt("guard",44);
 }
 @SuppressWarnings({"unchecked","rawtypes"})
 static void withSquad(ServerPlayer p)throws Exception{
  // Build the real PvP overlay packet with temporary online fixtures; never tick the server while they are registered.
  var pl=p.server.getPlayerList();java.util.List players=null;java.util.Map ids=null;
  for(var fld:net.minecraft.server.players.PlayerList.class.getDeclaredFields()){fld.setAccessible(true);var x=fld.get(pl);if(x instanceof java.util.List l&&l.contains(p)&&!l.getClass().getName().contains("Unmodifiable"))players=l;if(x instanceof java.util.Map m&&m.get(p.getUUID())==p)ids=m;}
  if(players==null||ids==null)throw new AssertionError("online roster");
  try{p.addTag("al_t2");ally.addTag("al_t2");boss.addTag("al_t1");players.add(boss);players.add(ally);ids.put(boss.getUUID(),boss);ids.put(ally.getUUID(),ally);
    pvp.pvpbattle.BattleManager.syncPlayer(p.server,p);
    if(COMPAT){p.addTag("pvp_class_archer");pvp.classskills.ClassSkillsMod.syncPlayer(p);}
  }finally{players.remove(boss);players.remove(ally);ids.remove(boss.getUUID());ids.remove(ally.getUUID());p.removeTag("al_t2");}
 }
 static void hunter(ServerPlayer p,int scene)throws Exception{
  var rf=RaidQA.field("raid");var mf=RaidQA.field("mode");Object old=rf.get(null),om=mf.get(null);
  var phase=RaidQA.field("phase");var timer=RaidQA.field("ticksRemaining");var cx=RaidQA.field("curX");var cz=RaidQA.field("curZ");var rad=RaidQA.field("curR");
  var nx=RaidQA.field("nextX");var nz=RaidQA.field("nextZ");var nr=RaidQA.field("nextR");
  Object[] saved={phase.get(null),timer.get(null),cx.get(null),cz.get(null),rad.get(null),nx.get(null),nz.get(null),nr.get(null)};
  try{mf.set(null,2);rf.set(null,round);phase.setInt(null,3);timer.setInt(null,1200);cx.setDouble(null,p.getX());cz.setDouble(null,p.getZ());rad.setDouble(null,175);nx.setDouble(null,p.getX());nz.setDouble(null,p.getZ());nr.setDouble(null,110);
   gameMode(p,scene==8?GameType.SPECTATOR:GameType.SURVIVAL);
   var r=Regalia.of(boss);if(scene==6||scene==7){
    var cast=new RoyalSkills.Cast(boss,RoyalSkills.G,r);cast.yaw=scene==6?0:45;RoyalSkills.casts.put(boss,cast);r.expose(25);
   }
   HudChannel.update(List.of(boss,p,ally));if(serverStep!=scene||p.tickCount%10==0)withSquad(p);
  }finally{rf.set(null,old);mf.set(null,om);int ix=0;for(var field:List.of(phase,timer,cx,cz,rad,nx,nz,nr))field.set(null,saved[ix++]);}
 }
 @SubscribeEvent(priority=EventPriority.LOWEST)public static void server(TickEvent.ServerTickEvent e){
  if(!ON||e.phase!=TickEvent.Phase.END||!ModelQA.ready||ModelQA.done||ModelQA.failed)return;
  var p=e.getServer().getPlayerList().getPlayers().get(0);int s=step;boolean init=serverStep!=s;
  try{
   if(s<5){
    var r=Regalia.of(p);if(init&&s==1){r.d.putInt("form",2);r.d.putFloat("hp",r.max()*.6f);}
    if(init&&s==3){r.d.putInt("guard",1);r.hit(UUID.randomUUID(),true,true,true);}
    if(init&&s==4){RoyalSkills.clear(p);r.d.remove("open");r.d.remove("down");r.d.remove("action");r.d.putInt("sun",8);RoyalSkills.input(p,RoyalSkills.V);}
   }else if(s<=8){if(init&&s==5)initHunter(p);hunter(p,s);}
   else if(s==9){gameMode(p,GameType.SURVIVAL);HudChannel.update(List.of(p));if(init){pvp.pvpbattle.BattleManager.syncPlayer(p.server,p);if(COMPAT){p.removeTag("pvp_class_archer");pvp.classskills.ClassSkillsMod.syncPlayer(p);}}}
   else{System.out.println("CROWN HUD COMPLETE 10/10 mixed real-input + scoped server roster fixture");ModelQA.done=true;}
   serverStep=s;
  }catch(Throwable ex){ex.printStackTrace();System.out.println("CROWN HUD FAILED "+ex);ModelQA.failed=true;}
 }
 static void rebind(Minecraft mc){
  for(var k:mc.options.keyMappings)if(k.getName().equals("key.alexweapon.skill_1"))k.setKey(InputConstants.Type.KEYSYM.getOrCreate(75));
  KeyMapping.resetMapping();mc.options.guiScale().set(2);mc.resizeDisplay();mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=false;
  mc.setWindowActive(true);mc.player.setYRot(0);mc.player.setXRot(5);rebound=true;
 }
 @SubscribeEvent(priority=EventPriority.LOWEST)public static void render(TickEvent.RenderTickEvent e){
  if(!ON||!ModelQA.ready||ModelQA.done||ModelQA.failed||e.phase!=TickEvent.Phase.END||step>=10||step!=serverStep)return;
  var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
  if(COMPAT&&step==5&&!mapDone&&CrownHUD.current()!=null&&CrownHUD.current().role()==HUNTER){
   try{if(++mapFrames==18){ModelQA.snap("compat-class-squad");Class.forName("dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen").getMethod("openMap").invoke(null);}
    if(mapFrames<40)return;
    if(mc.screen==null)throw new AssertionError("FTB map did not open");
    if(mapFrames==40){System.out.println("HUD FTB MAP SCREEN "+mc.screen.getClass().getName());ModelQA.snap("compat-full-map");return;}
    if(mapFrames==43){mc.screen.onClose();mc.setScreen(null);mapDone=true;}else return;
   }catch(Throwable x){x.printStackTrace();System.out.println("CROWN HUD FAILED "+x);ModelQA.failed=true;return;}
  }
  if(mc.screen!=null)return;if(!rebound){rebind(mc);return;}
  var v=CrownHUD.current();var s=KingSync.get(mc.player.getUUID());int t=step;
  if(t==2&&!clicked){mc.setWindowActive(true);RoyalQA.input(75);clicked=true;}
  boolean match=switch(t){
   case 0->v!=null&&v.role()==KING&&v.phase()==1;
   case 1->v!=null&&v.ultReady();case 2->v!=null&&s!=null&&v.clocks().q()>mc.level.getGameTime()&&!v.ultReady();
   case 3->v!=null&&v.down();case 4->v!=null&&v.domainEnd()>mc.level.getGameTime();
   case 5->v!=null&&v.role()==HUNTER&&v.remaining()==2&&v.allies()!=0;
   case 6->v!=null&&v.role()==HUNTER&&v.impact()>0&&v.danger();
   case 7->v!=null&&v.role()==HUNTER&&v.impact()>0&&!v.danger();
   case 8->v==null&&mc.player.isSpectator();case 9->v==null&&!mc.player.isSpectator();default->false;};
  if(!match)return;if(++frames<5)return;frames=0;
  System.out.println("HUD SHOT "+SHOTS[t]+" window "+mc.getWindow().getWidth()+"x"+mc.getWindow().getHeight()+" gui "+mc.getWindow().getGuiScaledWidth()+"x"+mc.getWindow().getGuiScaledHeight()+" scale "+mc.getWindow().getGuiScale()+" "+v);
  ModelQA.snap("hud-"+SHOTS[t]);
  if(t==2){mc.options.guiScale().set(3);mc.resizeDisplay();}
  if(t==6){mc.options.guiScale().set(2);mc.resizeDisplay();}
  step++;
 }
}