package pvp.pvpbattle;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.core.*;
import net.minecraft.client.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.*;
import net.minecraft.server.level.*;
import dev.ftb.mods.ftblibrary.ui.ScreenWrapper;
import dev.ftb.mods.ftbchunks.client.gui.*;
import java.nio.file.*;
import java.util.*;
@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public class AirDropQA {
 static final String OUT=System.getProperty("taotie.vfx.capture","");
 static int ticks,steps,count;static long mark;static boolean terminal;static volatile String shot; static BlockPos seed;static volatile int handleId;static volatile Runnable action;
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);System.out.println("[DROP_PASS] "+(++count)+" "+message);}
 static void finish(Throwable err){if(terminal)return;terminal=true;if(err!=null){System.out.println("[DROP_FAIL] "+err);err.printStackTrace();}else System.out.println("[DROP_COMPLETE] "+count+" assertions");Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
 static void map(BlockPos p)throws Exception{var mc=Minecraft.getInstance(); dev.ftb.mods.ftbchunks.client.FTBChunksClient.INSTANCE.keyPressed(mc,77,0,1,0);check(mc.screen instanceof ScreenWrapper sw && sw.getGui() instanceof LargeMapScreen,"M opens FTB map");
 var m=(LargeMapScreen)((ScreenWrapper)mc.screen).getGui();var z=LargeMapScreen.class.getDeclaredField("zoom");z.setAccessible(true);z.setInt(m,128);var f=LargeMapScreen.class.getDeclaredField("regionPanel");f.setAccessible(true);RegionMapPanel panel=(RegionMapPanel)f.get(m);panel.alignWidgets();panel.scrollTo(p.getX()/512d,p.getZ()/512d);}
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void server(TickEvent.ServerTickEvent ev){if(ev.phase!=TickEvent.Phase.END||OUT.isBlank()||terminal)return;
 var s=ev.getServer();if(s.getPlayerCount()==0)return; var sp=s.getPlayerList().getPlayers().get(0);var l=s.overworld();long t=l.getGameTime();try{
 if(++ticks==6){var cfg=FMLPaths.CONFIGDIR.get().toAbsolutePath().normalize();if(!cfg.toString().contains(".work")&&!cfg.toString().contains("airdrop-sandbox"))throw new AssertionError("never run in formal instance: "+cfg);
 check(!AirDrops.marker.active()&&!BattleManager.airWindow(),"idle suppresses drops");
 int x=14304,z=-2352,y=84;seed=new BlockPos(x,y,z);for(int a=-12;a<13;a++)for(int b=-13;b<11;b++){for(int h=0;h<3;h++)l.setBlockAndUpdate(seed.offset(a,h,b),Blocks.AIR.defaultBlockState());l.setBlockAndUpdate(seed.offset(a,-1,b),Blocks.SMOOTH_STONE.defaultBlockState());}
 var path=cfg.resolve("pvploot/spawn_points.json");Files.createDirectories(path.getParent());Files.writeString(path,"{\"zones\":[{\"points\":[{\"tag\":\"wild\",\"x\":14304,\"y\":84,\"z\":-2352},{\"tag\":\"roof\",\"x\":14310,\"y\":160,\"z\":-2350}]}]}");
 sp.setGameMode(GameType.SURVIVAL);PvpBattleConfig.TEAM_SPAWN_TOGETHER.set(false);PvpBattleConfig.AUTO_START_PVPLOOT.set(false);PvpBattleConfig.AIR_FIRST.set(12);PvpBattleConfig.AIR_NOTICE.set(7);PvpBattleConfig.AIR_LOCK.set(3);PvpBattleConfig.AIR_LIFE.set(30);l.setDayTime(6000);
 sp.teleportTo(l,x+.5,y,z-11.5,0,-21); s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle start");check(BattleManager.airWindow()&&BattleManager.canCast(sp),"actual match start registers survival participant");check(ArenaBounds.airdropRoads().equals(List.of(seed)),"road cache excluded rooftop");check(AirDrops.validGround(l,seed),"walkable 3x3 road");check(!AirDrops.validGround(l,seed.above()),"reject floating");l.setBlockAndUpdate(seed,Blocks.WATER.defaultBlockState());check(!AirDrops.validGround(l,seed),"reject water");l.setBlockAndUpdate(seed,Blocks.AIR.defaultBlockState());l.setBlockAndUpdate(seed.above(7),Blocks.STONE.defaultBlockState());check(!AirDrops.validGround(l,seed),"reject obstructed sky");l.removeBlock(seed.above(7),false); check(!BattleManager.airSafe(new BlockPos(13651,80,-2300)),"exclude lobby");}
 if(steps==0&&AirDrops.marker.active()){var m=AirDrops.marker;mark=m.announce();check(ticks>=95&&ticks<=140,"scheduled, not forced");check(m.land()-mark==140&&m.unlock()-m.land()==60,"notice and lock durations");sp.teleportTo(l,m.pos().getX()+.5,84,m.pos().getZ()-12,0,-25);steps++;}
 if(steps==1&&t-mark>=25){var p=AirDrops.marker.pos();action=()->{try{check(AirDropClient.visible(),"recipient got S2C marker");map(p);}catch(Exception er){throw new RuntimeException(er);}};steps++;}
 if(steps==2&&t-mark>=49){shot="01-map.png";steps++;}if(steps==3&&t-mark>=68){action=()->{var mc=Minecraft.getInstance();mc.setScreen(null);};steps++;}
 if(steps==4&&t-mark>=110){shot="02-descent.png";steps++;}
 if(steps==5&&t-mark>=148){var p=AirDrops.marker.pos();sp.teleportTo(l,p.getX()+.5,p.getY(),p.getZ()-3.0,0,9);check(AirDrops.handle!=null&&!AirDrops.handle.shouldBeSaved(),"nonpersistent real interaction entity");check(!AirDrops.open(sp)&&AirDrops.inventory==null,"locked: no inventory roll");steps++;}
 if(steps==6&&t-mark>=186){shot="03-landed.png";steps++;}
 if(steps==7&&t-mark>=207){handleId=AirDrops.handle.getId();action=()->{var mc=Minecraft.getInstance();var entity=mc.level.getEntity(handleId);check(entity!=null,"tracked interaction target");mc.gameMode.interact(mc.player,entity,InteractionHand.MAIN_HAND);};steps++;}
 if(steps==8&&t-mark>=223){check(sp.containerMenu instanceof ChestMenu,"right-click network packet opened real container");var menu=(ChestMenu)sp.containerMenu;var bag=menu.getContainer();check(bag==AirDrops.inventory&&bag.countItem(Items.GOLDEN_APPLE)==2&&bag.countItem(Items.ENDER_PEARL)==3,"data-driven loot rolled exactly once");check(!menu.getSlot(4).mayPlace(new ItemStack(Items.DIRT)),"deposits rejected");shot="04-shared-loot.png";steps++;}
 if(steps==9&&t-mark>=242){var menu=(ChestMenu)sp.containerMenu;menu.quickMoveStack(sp,0);var bag=AirDrops.inventory;sp.closeContainer();AirDrops.open(sp);check(AirDrops.inventory==bag&&bag.countItem(Items.GOLDEN_APPLE)==0&&sp.getInventory().countItem(Items.GOLDEN_APPLE)==2,"reopening cannot duplicate claimed items");
 var other=net.minecraftforge.common.util.FakePlayerFactory.get(l,new com.mojang.authlib.GameProfile(UUID.fromString("00000000-4781-4000-8000-000000000021"),"DropOther"));other.setPos(sp.getX(),sp.getY(),sp.getZ());check(!AirDrops.open(other),"unregistered secondary player rejected");
 var rfield=BattleManager.class.getDeclaredField("SCROLL_ROSTER");rfield.setAccessible(true);((Map<UUID,String>)rfield.get(null)).put(other.getUUID(),"solo:"+other.getUUID());other.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
 var second=AirDrops.lootMenu(77,other.getInventory(),bag);check(second.stillValid(other),"independently eligible second server player can view same bag");int pearlSlot=-1;for(int i=0;i<27;i++)if(bag.getItem(i).is(Items.ENDER_PEARL)){pearlSlot=i;break;}check(pearlSlot>=0,"shared pearls exist");
 second.quickMoveStack(other,pearlSlot);var reopened=(ChestMenu)sp.containerMenu;reopened.quickMoveStack(sp,pearlSlot);check(other.getInventory().countItem(Items.ENDER_PEARL)==3&&sp.getInventory().countItem(Items.ENDER_PEARL)==0,"second participant won same-slot race; no duplicate");for(int i=0;i<27;i++)if(!bag.getItem(i).isEmpty())reopened.quickMoveStack(sp,i);check(bag.isEmpty(),"last claim drains shared container");steps++;}
 if(steps==10&&t-mark>=247){check(!AirDrops.marker.active()&&AirDrops.handle==null&&sp.containerMenu==sp.inventoryMenu,"empty pickup closes all views and clears marker");AirDrops.begin(s,seed);var rf=BattleManager.class.getDeclaredField("raid");rf.setAccessible(true);var otherId=UUID.fromString("00000000-4781-4000-8000-000000000021");rf.set(null,new RaidRound(UUID.randomUUID(),sp.getUUID(),Map.of(sp.getUUID(),"t1",otherId,"t2")));AirDrops.tick(s);check(!AirDrops.marker.active()&&!BattleManager.airWindow(),"active King raid cancels outstanding contest");rf.set(null,null);
 var pf=BattleManager.class.getDeclaredField("phase");pf.setAccessible(true);int old=pf.getInt(null);pf.setInt(null,99);AirDrops.tick(s);check(!BattleManager.airWindow()&&!AirDrops.marker.active(),"final zone suppresses spawn");pf.setInt(null,old);AirDrops.begin(s,seed);s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle stop");check(!AirDrops.marker.active()&&!BattleManager.airWindow(),"real round stop removes pending event");steps++;}
 if(steps==11&&t-mark>=258){finish(null);}if(ticks>650)throw new AssertionError("stalled step="+steps+" ticks="+ticks+" eligible="+BattleManager.airWindow());}catch(Throwable er){finish(er);}}
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent ev){if(ev.phase!=TickEvent.Phase.END||terminal)return;try{var op=action;if(op!=null){action=null;op.run();}String n=shot;if(n!=null){shot=null;var mc=Minecraft.getInstance();Screenshot.grab(new java.io.File(OUT),n,mc.getMainRenderTarget(),msg->{});}}catch(Throwable ex){finish(ex);}}
}