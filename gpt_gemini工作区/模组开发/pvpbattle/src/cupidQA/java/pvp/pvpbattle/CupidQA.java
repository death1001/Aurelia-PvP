package pvp.pvpbattle;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.damagesource.DamageSource;
import java.util.*;
import java.lang.reflect.*;
@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public class CupidQA{
 static final String OUT=System.getProperty("taotie.vfx.capture","");
 static int ticks,pass,stage;static boolean done;static volatile Runnable action;static volatile String shot;
 static UUID A=UUID.fromString("00000000-0000-4000-8000-000000000011"),B=UUID.fromString("00000000-0000-4000-8000-000000000012"),
 C=UUID.fromString("00000000-0000-4000-8000-000000000013"),D=UUID.fromString("00000000-0000-4000-8000-000000000014");
 static ServerPlayer b,c,d;static ItemStack oldCopy=ItemStack.EMPTY;static List<ServerPlayer> list;static Map<UUID,ServerPlayer> players;
 static void ck(boolean ok,String m){if(!ok)throw new AssertionError(m);System.out.println("[CUPID_PASS] "+(++pass)+" "+m);}
 static Field f(String name)throws Exception{Field f=BattleManager.class.getDeclaredField(name);f.setAccessible(true);return f;}
 static Map<UUID,String> roster()throws Exception{return (Map<UUID,String>)f("SCROLL_ROSTER").get(null);}
 static Set<UUID> eliminated()throws Exception{return (Set<UUID>)f("ELIMINATED").get(null);}
 static void attach(MinecraftServer s,ServerPlayer a)throws Exception{
   for(Field field:net.minecraft.server.players.PlayerList.class.getDeclaredFields()){field.setAccessible(true);Object o=field.get(s.getPlayerList());if(o instanceof List l&&l.contains(a)){try{int n=l.size();l.add(a);l.remove(n);list=l;}catch(UnsupportedOperationException ignored){}}
   if(o instanceof Map m&&m.get(a.getUUID())==a){try{m.put(a.getUUID(),a);players=m;}catch(UnsupportedOperationException ignored){}}}
   if(list==null||players==null)throw new AssertionError("player list backing unavailable");
 }
 static ServerPlayer fake(MinecraftServer s,UUID id,String name,int team,double x,double z)throws Exception{
   var p=new net.minecraftforge.common.util.FakePlayer(s.overworld(),new com.mojang.authlib.GameProfile(id,name)){
       @Override public boolean isInvulnerableTo(DamageSource ds){return false;}
       @Override public void die(DamageSource ds){setHealth(0);BattleManager.onPlayerDeath(this,null);}
   };p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.addTag("al_t"+team);p.setPos(x,84,z);p.setHealth(20);roster().put(id,"t"+team);return p;
 }
 static void include(ServerPlayer...p){for(var x:p){if(!list.contains(x))list.add(x);players.put(x.getUUID(),x);}}
 static void exclude(ServerPlayer...p){for(var x:p){list.remove(x);players.remove(x.getUUID());}}
 static void forceFinal()throws Exception{f("phase").setInt(null,PvpBattleConfig.RESPAWN_CUTOFF_PHASE.get());f("multiTeamMatch").setBoolean(null,true);}
 static void restoreGrace()throws Exception{f("phase").setInt(null,0);f("mode").setInt(null,BattleManager.MODE_GRACE);}
 static void logicallyBind(ServerPlayer a,ServerPlayer b)throws Exception{Cupid.reset();Cupid.spent=true;ck(Cupid.bind(a,b),"server pair creation");}
 static void physicallyCheck(ServerPlayer a,ServerPlayer b,ServerPlayer c,ServerPlayer d)throws Exception{
  Cupid.reset();Cupid.spent=true;ck(!Cupid.bind(a,a),"self target invalid");
  c.removeTag("al_t2");c.removeTag("al_t3");c.removeTag("al_t4");c.addTag("al_t1");roster().put(C,"t1");ck(!Cupid.bind(a,c),"same team invalid");
  for(int i=1;i<=4;i++)b.removeTag("al_t"+i);roster().put(B,"solo:"+B);ck(!Cupid.bind(a,b),"unassigned target invalid");
  b.addTag("al_t2");roster().put(B,"t2");b.setGameMode(GameType.SPECTATOR);ck(!Cupid.bind(a,b),"spectator invalid");b.setGameMode(GameType.SURVIVAL);b.setPos(14304.5,84,-2336.5);Cupid.reset();
 }
 static void pure(){
   ck(Cupid.win(Map.of(A,"t1",B,"t2"),A,B),"1+1");
   ck(Cupid.win(Map.of(A,"t1",B,"t2",C,"t2"),A,B),"1+2");
   ck(Cupid.win(Map.of(A,"t1",B,"t2",C,"t1"),A,B),"2+1");
   ck(!Cupid.win(Map.of(A,"t1",B,"t2",C,"t1",D,"t2"),A,B),"2+2 no victory");
   ck(!Cupid.win(Map.of(A,"t1",B,"t2",C,"t3"),A,B),"three teams no victory");
   ck(!Cupid.win(Map.of(A,"t1",C,"t2"),A,B),"dead member no victory");
   ck(!Cupid.win(Map.of(A,"t1",B,"t1",C,"t2"),A,B),"same-team no victory");
   ck(!Cupid.win(Map.of(A,"t1",B,"solo:2"),A,B),"solo no victory");
 }
 static void end(Throwable t){if(done)return;done=true;try{if(list!=null)exclude(b,c,d);}catch(Throwable ignored){}if(t!=null){System.out.println("[CUPID_FAIL] "+t);t.printStackTrace();}else System.out.println("[CUPID_COMPLETE] "+pass);
  Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void server(TickEvent.ServerTickEvent ev){
 if(done||OUT.isBlank()||ev.phase!=TickEvent.Phase.END)return;var s=ev.getServer();if(s.getPlayerCount()==0)return;var a=s.getPlayerList().getPlayers().get(0);var l=s.overworld();
 try{if(++ticks==10){if(!FMLPaths.CONFIGDIR.get().toString().contains(".work"))throw new AssertionError("sandbox only");
 pure();PvpBattleConfig.AUTO_START_PVPLOOT.set(false);PvpBattleConfig.TEAM_SPAWN_TOGETHER.set(false);PvpBattleConfig.CUPID_CHANCE.set(1d);
 for(int i=-10;i<=10;i++)for(int j=-10;j<=28;j++)l.setBlockAndUpdate(new BlockPos(14304+i,83,-2352+j),Blocks.SMOOTH_STONE.defaultBlockState());
 a.setGameMode(GameType.SURVIVAL);a.addTag("al_t1");a.teleportTo(l,14304.5,84,-2352.5,0,0);
 ck(Cupid.bonus(s).isEmpty(),"no grant outside match");s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle start");
 attach(s,a);b=fake(s,B,"QA_Love",2,14304.5,-2336.5);c=fake(s,C,"QA_C",1,14308.5,-2335.5);d=fake(s,D,"QA_D",2,14301.5,-2335.5);
 l.addFreshEntity(b);a.setHealth(a.getMaxHealth());ck(Cupid.eligible(a)&&Cupid.eligible(b),"enrolled separate squads");
 }
 if(ticks==65){AirDrops.begin(s,a.blockPosition().offset(2,0,2));var m=AirDrops.marker;AirDrops.marker=new AirDrops.Marker(true,m.pos(),m.announce(),m.announce(),m.announce(),m.end());
 ck(AirDrops.open(a),"real airdrop opens with Cupid configured");ItemStack st=ItemStack.EMPTY;for(int i=0;i<27;i++)if(AirDrops.inventory.getItem(i).is(BattleScrolls.CUPID.get()))st=AirDrops.inventory.removeItemNoUpdate(i);
 ck(Cupid.validSeal(st),"unique sealed arrow in airdrop bag");ck(Cupid.bonus(s).isEmpty(),"one per round");ck(!Cupid.validSeal(new ItemStack(BattleScrolls.CUPID.get())),"creative unsealed copy inert");
 oldCopy=st.copy();a.closeContainer();AirDrops.stop(s);a.setItemInHand(InteractionHand.MAIN_HAND,st);a.inventoryMenu.broadcastChanges();}
 if(ticks==73)shot="01-relic.png";
 if(ticks==78){action=()->{var mc=Minecraft.getInstance();ck(mc.player.getMainHandItem().is(BattleScrolls.CUPID.get()),"native client holds arrow");mc.gameMode.useItem(mc.player,InteractionHand.MAIN_HAND);};}
 if(ticks==80){shot="02-flight.png";}
 if(ticks==99){action=()->{ck(CupidClient.active,"private bonded icon received on actual client");};shot="03-private-bond.png";}
 if(ticks==105){ck(Cupid.paired()&&Cupid.first.equals(a.getUUID())&&Cupid.second.equals(b.getUUID()),"native right-click projectile collided with enrolled enemy");ck(b.getHealth()==20,"binding caused zero damage");ck(a.getMainHandItem().isEmpty(),"consumed one");
 ck(!Cupid.bind(a,d),"cannot rebind");ck(!Cupid.validSeal(oldCopy),"duplicated sealed relic cannot be reused");
 include(b);Cupid.deathEvent(b,false);Cupid.tick(s);ck(a.isAlive()&&!Cupid.pending(a.getUUID()),"canceled death does not trigger partner");b.kill();ck(BattleManager.cupidNaturallyPending(B),"first death in natural-respawn window");Cupid.tick(s);ck(!a.isAlive()&&BattleManager.cupidNaturallyPending(a.getUUID())&&!BattleManager.isEliminated(a.getUUID()),"co-death remains naturally respawnable");exclude(b);b.setHealth(20);BattleManager.onPlayerRespawn(b,false);b.setPos(14304.5,84,-2336.5);
 } 
 if(ticks==112){action=()->{var mc=Minecraft.getInstance();mc.player.respawn();};}
 if(ticks==145){ck(a.isAlive()&&!BattleManager.cupidNaturallyPending(a.getUUID())&&Cupid.paired(),"native respawn preserves relationship");a.teleportTo(l,14304.5,84,-2352.5,0,0);
 include(b,c,d);
 forceFinal();BattleManager.cupidEndTick(s);ck(f("mode").getInt(null)!=BattleManager.MODE_VICTORY,"both teams still multiplayer");
 d.addTag("al_t3");d.removeTag("al_t2");roster().put(D,"t3");BattleManager.cupidEndTick(s);ck(f("mode").getInt(null)!=BattleManager.MODE_VICTORY,"three teams blocked");
 d.addTag("al_t2");d.removeTag("al_t3");roster().put(D,"t2");eliminated().add(C);exclude(c);exclude(b);((Map<UUID,Long>)f("DISCONNECTED_AT").get(null)).put(B,l.getGameTime());((Map<UUID,String>)f("DISCONNECTED_TEAM").get(null)).put(B,"t2");BattleManager.cupidEndTick(s);ck(f("mode").getInt(null)!=BattleManager.MODE_VICTORY,"offline lovers do not win");((Map)f("DISCONNECTED_AT").get(null)).clear();((Map)f("DISCONNECTED_TEAM").get(null)).clear();include(b);
 BattleManager.cupidEndTick(s);ck(f("mode").getInt(null)==BattleManager.MODE_VICTORY&&((String)f("winnerDisplay").get(null)).contains("恋人胜利"),"real settlement 1+2");
 restoreGrace();eliminated().clear();logicallyBind(a,b);forceFinal();exclude(d);BattleManager.cupidEndTick(s);ck(f("mode").getInt(null)==BattleManager.MODE_VICTORY,"real settlement 1+1");
 restoreGrace();logicallyBind(a,b);forceFinal();include(c,d);
 f("mode").setInt(null,BattleManager.MODE_WAITING);ck(BattleManager.crown(a,1,(token,n)->null,p->true,p->{})==null,"actual King crowning path");ck(BattleManager.raidActive()&&!Cupid.paired()&&Cupid.denied&&Cupid.bonus(s).isEmpty(),"King cancels relation and future loot");
 s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle stop");a.setGameMode(GameType.SURVIVAL);a.teleportTo(l,14304.5,84,-2352.5,0,0);a.removeTag("al_t2");a.addTag("al_t1");b.removeTag("al_t1");b.addTag("al_t2");b.setHealth(20);b.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);b.setPos(14304.5,84,-2336.5);c.setPos(14308.5,84,-2335.5);d.setPos(14301.5,84,-2335.5);
 s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle start");ck(!Cupid.denied&&!Cupid.paired()&&!Cupid.validSeal(oldCopy),"new match re-enables one relic, old copies invalid");physicallyCheck(a,b,c,d);
 BlockPos wall=new BlockPos(14304,85,-2350);l.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());ItemStack wallArrow=Cupid.bonus(s);a.setItemInHand(InteractionHand.MAIN_HAND,wallArrow);
 ck(wallArrow.getItem().use(l,a,InteractionHand.MAIN_HAND).getResult().consumesAction(),"wall test launched unique arrow");
 for(int i=0;i<8&&Cupid.arrow!=null;i++)Cupid.arrow.tick();
 ck(Cupid.arrow==null&&!Cupid.paired(),"wall intercepted real projectile, no relation");l.removeBlock(wall,false);
 var shield=new net.minecraftforge.common.util.FakePlayer(l,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"QA_Shield")){@Override public boolean isBlocking(){return true;}};shield.setYRot(180);shield.yRotO=180;shield.setYHeadRot(180);shield.yHeadRotO=180;
 ck(Cupid.blocked(shield,new net.minecraft.world.phys.Vec3(0,0,1))&&!Cupid.blocked(shield,new net.minecraft.world.phys.Vec3(0,0,-1)),"shield only blocks front-facing collision");
 logicallyBind(a,b);forceFinal();eliminated().add(D);Cupid.died(C,false);Cupid.died(B,true);exclude(b);b.setHealth(0);ck(Cupid.pending(a.getUUID())&&Cupid.lockedRevival(B),"paired terminal loss queues surviving player and bars resurrection");Cupid.tick(s);ck(eliminated().contains(B),"offline partner with no grace seat forfeited");ck(!a.isAlive()&&eliminated().contains(a.getUUID()),"forced living ServerPlayer death used vanilla death path");ck(f("mode").getInt(null)==BattleManager.MODE_VICTORY&&!((String)f("winnerDisplay").get(null)).contains("恋人胜利"),"dead lovers cannot win; regular surviving squad wins");
 exclude(b,c,d);b.discard();s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle stop");ck(!Cupid.paired()&&Cupid.seal==null,"round stop cleared pair and token");shot="04-result.png";}
 if(ticks==157){end(null);}
 if(ticks>240)throw new AssertionError("timeout");}catch(Throwable t){end(t);}
 }
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e){if(done||e.phase!=TickEvent.Phase.END)return;try{var r=action;if(r!=null){action=null;r.run();}var n=shot;if(n!=null){shot=null;var mc=Minecraft.getInstance();Screenshot.grab(new java.io.File(OUT),n,mc.getMainRenderTarget(),msg->{});}}catch(Throwable t){end(t);}}
}
