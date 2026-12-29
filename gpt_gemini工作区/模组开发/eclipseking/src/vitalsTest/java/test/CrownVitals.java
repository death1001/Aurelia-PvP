package test;

import java.lang.reflect.*;
import java.io.File;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("crownvitalswitness")
@Mod.EventBusSubscriber(modid="crownvitalswitness",value=Dist.CLIENT)
public final class CrownVitals {
 static final boolean ON=Boolean.getBoolean("king.vitals.verify");static volatile int stage,ownerShot,hunterShot;static int clock,frames,expect;static volatile boolean failed,finished;static Object arena,round;static FakePlayer ruler;
 static Class<?> type(String n)throws Exception{return Class.forName(n);}
 static Object get(Object o,String n)throws Exception{Field f=(o instanceof Class<?> c?c:o.getClass()).getDeclaredField(n);f.setAccessible(true);return f.get(o instanceof Class?null:o);}
 static Object call(Object o,String n,Class<?>[] types,Object... a)throws Exception{Method m=(o instanceof Class<?> c?c:o.getClass()).getDeclaredMethod(n,types);m.setAccessible(true);return m.invoke(o instanceof Class?null:o,a);}
 static Object scalar(Object o,String n)throws Exception{return call(o,n,new Class<?>[0]);}
 static void set(Class<?> c,String n,Object value)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);f.set(null,value);}
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("CROWN_VITAL_OK "+s);}
 static int cmd(ServerPlayer p,String s){return p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(),s);}
 static void click(ServerPlayer p,int slot){if(!p.containerMenu.getClass().getName().equals("pvp.training.Panel"))throw new AssertionError("not real /train panel");p.containerMenu.clicked(slot,0,ClickType.PICKUP,p);}
 static int falls()throws Exception{return (int)get(arena,"falls");}
 static void ground(ServerLevel w,int x,int y,int z){for(int a=-5;a<=5;a++)for(int b=-5;b<=5;b++)w.setBlock(new BlockPos(x+a,y-1,z+b), ((Math.abs(a)==5||Math.abs(b)==5)?Blocks.POLISHED_ANDESITE:Blocks.SMOOTH_STONE).defaultBlockState(),3);}
 static void next(int n){stage=n;clock=0;System.out.println("CROWN_VITAL_STAGE "+n);}
 static void fail(Throwable x){x.printStackTrace();System.out.println("CROWN_VITAL_FAIL "+stage+" "+x);failed=true;}
 static boolean scoped(Minecraft mc){return mc.gameDirectory.toString().replace('\\','/').toLowerCase(Locale.ROOT).contains("/tools/vfx/.work/vfx_client_v2/runs/qa-");}
 @SubscribeEvent(priority=EventPriority.LOWEST)public static void server(TickEvent.ServerTickEvent e){
   if(!ON||failed||finished||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()!=1||!scoped(Minecraft.getInstance()))return;
   var player=e.getServer().getPlayerList().getPlayers().get(0); if(!"VfxTester".equals(player.getScoreboardName()))return;var p=player;
   try{clock++;if(clock>460)throw new IllegalStateException("server timeout "+stage+" HP="+p.getHealth()+"/"+p.getMaxHealth()+" menu="+p.containerMenu.getClass().getName());
   switch(stage){
   case 0->{if(clock<32)return;var w=p.server.getLevel(ResourceKey.create(Registries.DIMENSION,new ResourceLocation("aurelia","training_ground")));ok(w!=null,"actual training_ground dimension registered");p.setGameMode(GameType.SURVIVAL);cmd(p,"gamerule doMobSpawning false");cmd(p,"gamerule naturalRegeneration false");cmd(p,"scoreboard objectives add alba dummy");cmd(p,"scoreboard players set #state alba 0");
     ground(w,0,231,44);ground(w,112,221,136);ground(w,112,221,104);p.teleportTo(w,.5,231,44.5,0,0);next(1);}
   case 1->{if(clock==12)ok(cmd(p,"train")>0,"/train main menu");if(clock==19){click(p,23);next(2);}}
   case 2->{if(clock<6)return;click(p,22);var sessions=(Map<?,?>)get(type("pvp.training.Training"),"sessions");arena=get(sessions.get(p.getUUID()),"arena");ok((int)get(arena,"area")==0&&falls()==0,"red flag free fight entered through real menu");p.closeContainer();next(3);}
   case 3->{if(clock==20){p.closeContainer();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("eclipseking:authority"))));p.getMainHandItem().use(p.level(),p,InteractionHand.MAIN_HAND);ok(p.getInventory().getItem(39).is(ForgeRegistries.ITEMS.getValue(new ResourceLocation("eclipseking:authority"))),"equipped actual crown");}
   if(clock<104)return;ok(p.getMaxHealth()==700&&p.getHealth()==700,"four-hunter trial actual 700/700");p.invulnerableTime=0;p.hurt(p.damageSources().magic(),40);ok(Math.abs(p.getHealth()-666)<.01&&falls()==0,"40 magic => 34 after mitigation; no false defeat");next(4);}
   case 4->{if(ownerShot==0)return;p.invulnerableTime=0;p.hurt(p.damageSources().magic(),2000);ok(falls()==1&&p.isAlive()&&p.getHealth()==700&&p.deathTime==0,"lethal counted exactly once, full real HP");
     p.invulnerableTime=0;p.hurt(p.damageSources().magic(),2000);ok(falls()==1&&p.getHealth()==700,"spawn protection does not double count");next(5);}
   case 5->{if(clock<70)return;p.invulnerableTime=0;p.hurt(p.damageSources().magic(),40);ok(falls()==1&&Math.abs(p.getHealth()-666)<.01,"protection expired; nonlethal still not counted");ok(cmd(p,"eclipseking off")>0 && p.getMaxHealth()==20 && Math.abs(p.getHealth()-20*666f/700)<.01,"revert restores ordinary proportional real HP");ok(cmd(p,"train")>0,"/train reopen after normal equipment lock released");next(6);}
   case 6->{if(clock<7)return;click(p,31);p.closeContainer();ok((int)get(arena,"area")==-1&&p.getHealth()==20,"exit arena restores ordinary live health");ground(p.server.overworld(),0,112,0);p.teleportTo(p.server.overworld(),.5,112,.5,180,0);next(7);}
   case 7->{if(clock==1){ruler=new FakePlayer(p.serverLevel(),new GameProfile(UUID.randomUUID(),"RaidFixture"));ruler.setGameMode(GameType.SURVIVAL);ruler.setPos(p.getX()+1,p.getY(),p.getZ()-4);UUID token=UUID.randomUUID();
     Object error=call(type("pvp.eclipseking.Transformation"),"equip",new Class<?>[]{ServerPlayer.class,InteractionHand.class,boolean.class,UUID.class,int.class},ruler,null,false,token,4);
     ok(error==null&&ruler.getMaxHealth()==700,"real hostile crown holder: error="+error+" maximum="+ruler.getMaxHealth());ruler.setHealth(666);
     var ctor=type("pvp.pvpbattle.RaidRound").getDeclaredConstructors()[0];ctor.setAccessible(true);round=ctor.newInstance(token,ruler.getUUID(),Map.of(ruler.getUUID(),"t1",p.getUUID(),"t2"));
   }
   var battle=type("pvp.pvpbattle.BattleManager");Object mode=get(battle,"mode"),old=get(battle,"raid");
   try{set(battle,"mode",2);set(battle,"raid",round);call(type("pvp.eclipseking.HudChannel"),"update",new Class<?>[]{List.class},List.of(ruler,p));}finally{set(battle,"raid",old);set(battle,"mode",mode);}
   if(hunterShot!=0){call(type("pvp.eclipseking.Transformation"),"end",new Class<?>[]{ServerPlayer.class},ruler);finished=true;System.out.println("CROWN_VITAL_PASS true arena + owner and hunter rendered; single physical client, simulated hostile roster");}
   }}
   }catch(Throwable x){fail(x);}
 }
 @SubscribeEvent(priority=EventPriority.LOWEST)public static void frame(TickEvent.RenderTickEvent e){
   if(!ON||e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();if(mc.player==null||!scoped(mc)||!"VfxTester".equals(mc.player.getScoreboardName()))return;
   if(failed||finished){mc.stop();return;}
   try{if(stage!=4&&stage!=7)return; if(mc.screen!=null)return;
     mc.options.hideGui=false;if(mc.options.guiScale().get()!=2){mc.options.guiScale().set(2);mc.resizeDisplay();}mc.getToasts().clear();
     var hud=type("pvp.eclipseking.client.CrownHUD");Object v=scalar(hud,"current");if(v==null)return;
     int role=((Number)scalar(v,"role")).intValue();if(expect!=stage){expect=stage;frames=0;}
     if((stage==4&&role!=1)||(stage==7&&role!=2))return;
     if(((Number)scalar(v,"hp")).floatValue()!=666||((Number)scalar(v,"max")).floatValue()!=700)return;
     if(stage==4){var panel=type("pvp.hud.client.BattlePanel");Object stats=call(panel,"stats",new Class<?>[]{Minecraft.class},mc);if(stats==null||((Number)scalar(stats,"hp")).floatValue()!=666||mc.player.getHealth()!=666||mc.player.getMaxHealth()!=700)return;}
     if(++frames!=12)return;
     var out=new File(System.getProperty("taotie.vfx.capture"),stage==4?"01-owner-666-of-700.png":"02-hunter-666-of-700.png");
     try(var pix=Screenshot.takeScreenshot(mc.getMainRenderTarget())){pix.writeToFile(out);}
     ok(out.isFile(),"real framebuffer role="+role+" 666/700 clientPlayer="+mc.player.getHealth()+"/"+mc.player.getMaxHealth());
     if(stage==4)ownerShot=1;else hunterShot=1;
   }catch(Throwable x){fail(x);}
 }
}
