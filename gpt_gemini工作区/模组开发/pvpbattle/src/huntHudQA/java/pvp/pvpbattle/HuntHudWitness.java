package pvp.pvpbattle;

import java.util.*;
import java.io.File;
import java.net.*;
import java.lang.reflect.Field;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public final class HuntHudWitness {
 static final Minecraft mc=Minecraft.getInstance();
 static int phase,t,total;
 static volatile boolean failed,done;
 static final List<ServerPlayer> guests=new ArrayList<>();
 static final List<Wire> wires=new ArrayList<>();
 static class Wire extends Connection {
   int tel=-1; Wire(){super(PacketFlow.SERVERBOUND);}
   @Override public void send(Packet<?> p){if(p instanceof ClientboundPlayerPositionPacket a)tel=a.getId(); if(p instanceof ClientboundSetActionBarTextPacket a)System.out.println("HUNT_GUEST "+a.getText().getString());}
   @Override public void send(Packet<?> p,PacketSendListener l){send(p);}
   @Override public SocketAddress getRemoteAddress(){return new InetSocketAddress(InetAddress.getLoopbackAddress(),0);}
   @Override public boolean isMemoryConnection(){return true;}
 }
 static void guest(MinecraftServer s,String name){var w=new Wire();new EmbeddedChannel(w);w.setProtocol(ConnectionProtocol.PLAY);
   var g=new ServerPlayer(s,s.overworld(),new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)),name));
   s.getPlayerList().placeNewPlayer(w,g);wires.add(w);guests.add(g);}
 static Field field(String name)throws Exception{Field f=BattleManager.class.getDeclaredField(name);f.setAccessible(true);return f;}
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("HUNT_PASS "+name);}
 static void next(){phase++;t=0;}
 static void actors(MinecraftServer s,ServerPlayer host){
   int i=0;for(var q:s.getPlayerList().getPlayers()){
     int n=i++;q.setGameMode(GameType.ADVENTURE);q.setHealth(q.getMaxHealth());q.setNoGravity(true);
     q.getTags().removeIf(tag->tag.matches("al_t[1-4]"));q.addTag("al_t"+(1+n%3));
     int x=14304+n*2;for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)s.overworld().setBlockAndUpdate(new BlockPos(x+dx,83,-2352+dz),Blocks.STONE_BRICKS.defaultBlockState());
     q.teleportTo(s.overworld(),x+.5,84,-2351.5,35,5);
   }
   BattleManager.startMatch(s);
 }
 static void crown(MinecraftServer s,ServerPlayer k)throws Exception{
   // Speed through the pre-raid wait only. Item right-click and the entire coronation ritual run normally.
   field("mode").set(null,BattleManager.MODE_WAITING);field("phase").set(null,3);field("ticksRemaining").set(null,5500);
   int n=0;for(var q:s.getPlayerList().getPlayers()){q.setGameMode(GameType.ADVENTURE);q.setNoGravity(true);q.teleportTo(s.overworld(),14304.5+(n++)*2,84,-2351.5,35,3);}
   check(BattleManager.crownError(k,1)==null,"crown eligibility "+BattleManager.crownError(k,1));
   k.getInventory().setItem(39,ItemStack.EMPTY);k.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation("eclipseking","authority")))));
   k.gameMode.useItem(k,k.serverLevel(),k.getMainHandItem(),InteractionHand.MAIN_HAND);
   check(!k.getInventory().getItem(39).isEmpty(),"production authority right click");
   // Packet-sink guests have no client movement loop of their own. Run the identical server item ticks.
   if(guests.contains(k)){
      var c=Class.forName("pvp.eclipseking.Crowning");var advance=c.getDeclaredMethod("advance",ServerPlayer.class);advance.setAccessible(true);
      for(int i=0;i<80;i++)advance.invoke(null,k);
      check(BattleManager.raidActive(),"packet-sink wearer completed 80 real crown steps");
   }
 }
 static volatile String picture="";
 static void resize(int size){mc.execute(()->{mc.options.guiScale().set(size);mc.resizeDisplay();mc.gui.getChat().clearMessages(false);mc.gui.clear();mc.getToasts().clear();});}
 static volatile String requested="";
 static void shot(String id){picture="pending";requested=id;}
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e){
    String id=requested;if(e.phase!=TickEvent.Phase.END || id.isEmpty() || mc.screen!=null || mc.options.hideGui)return;
    try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
       // Refuse an in-between black render target (level travel, camera or GUI resize).
       int rgb=id.startsWith("observer")?0xB9B8C8:id.startsWith("king")?0xF4BE69:0x69DAE7;
       int abgr=((rgb&255)<<16)|(rgb&0xFF00)|((rgb>>16)&255);int hits=0;
       for(int x=0;x<img.getWidth() && hits<8;x+=2)for(int y=0;y<img.getHeight() && hits<8;y+=4)
           if((img.getPixelRGBA(x,y)&0xFFFFFF)==abgr)hits++;
       if(hits<8)return;img.writeToFile(new File(System.getProperty("taotie.vfx.capture"),id+".png"));requested="";picture=id;
       System.out.println("HUNT_FRAME "+id+" actual="+mc.getWindow().getGuiScale()+" viewport="+mc.getWindow().getGuiScaledWidth()+"x"+mc.getWindow().getGuiScaledHeight()+" liveRail="+hits);
    }catch(Exception ex){ex.printStackTrace();failed=true;mc.stop();}
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
   if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean("aurelia.huntHudQA")||failed||done)return;
   var s=e.getServer();var h=s.getPlayerList().getPlayers().stream().filter(q->s.isSingleplayerOwner(q.getGameProfile())).findFirst().orElse(null);if(h==null||mc.player==null)return;
   try {++t;if(++total>1600||t>300)throw new AssertionError("timeout "+phase+" role "+(PvpBattleClient.currentBattleState()==null?"null":PvpBattleClient.currentBattleState().huntRole()));
    for(int i=0;i<wires.size();i++){var w=wires.get(i);if(w.tel>=0){int id=w.tel;w.tel=-1;guests.get(i).connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(id));}}
    var st=PvpBattleClient.currentBattleState();
    switch(phase){
     case 0->{if(t<30)return;check(s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString().contains("HuntHud"),"isolated");guest(s,"Aster");guest(s,"Moonrise");guest(s,"Amber");actors(s,h);next();}
     case 1->{if(t<15||st==null)return;check(st.huntRole()==0,"normal match before crown");crown(s,guests.get(0));next();}
     case 2->{if(st==null||st.huntRole()!=2)return;check(st.t2Alive()==3&&st.huntTotal()==3&&!st.respawnAllowed(),"client hunter live count no revive");
      check(st.teamRosters().isEmpty()&&st.killBoard().isEmpty()&&st.squadMates().size()==2&&st.squadMates().stream().noneMatch(m->m.hasPos()||m.name().equals("Aster")),"no enemy or location in decoded hunter packet");
      check(BattleManager.huntRole(guests.get(0))==1,"king recipient");guests.get(1).setHealth(11);guests.get(1).setAbsorptionAmount(3);resize(2);next();}
     case 3->{if(t<30||st.squadMates().stream().noneMatch(m->m.absorption()>0))return;shot("hunter-gui2");next();}
     case 4->{if(!picture.equals("hunter-gui2"))return;resize(3);next();}
     case 5->{if(t<12)return;shot("hunter-gui3");next();}
     case 6->{if(!picture.equals("hunter-gui3"))return;resize(4);next();}
     case 7->{if(t<12)return;shot("hunter-gui4");next();}
     case 8->{if(!picture.equals("hunter-gui4"))return;
       var gone=guests.remove(2);wires.remove(2);s.getPlayerList().remove(gone);BattleManager.syncAll(s);phase=16;t=0;}
     case 16->{if(st==null||st.squadMates().stream().noneMatch(m->m.name().equals("Amber")&&m.status()==3))return;
       check(st.t2Alive()==3,"disconnect grace retains hunter; offline label");guest(s,"Amber");phase=17;t=0;}
     case 17->{if(st==null||st.squadMates().stream().noneMatch(m->m.name().equals("Amber")&&m.status()==0))return;
       check(st.t2Alive()==3,"same UUID reconnect restores live row exactly once");
       var r=Judgment.Room.current();for(var at:List.of(r.king(),r.hunter())){var b=BlockPos.containing(at);s.overworld().getChunk(b);
          for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){var f=b.offset(dx,0,dz);s.overworld().setBlockAndUpdate(f.below(),Blocks.STONE_BRICKS.defaultBlockState());
             for(int dy=0;dy<4;dy++)s.overworld().setBlockAndUpdate(f.above(dy),Blocks.AIR.defaultBlockState());}}
       var due=Judgment.class.getDeclaredField("due");due.setAccessible(true);due.setLong(null,s.overworld().getGameTime()+2);
       phase=18;t=0;}
     case 18->{if(st==null||(!st.inJudgment()&&st.squadMates().stream().noneMatch(m->m.status()==4)))return;
       check(st.inJudgment()?st.squadMates().stream().allMatch(m->m.status()==5&&m.maxHealth()==0&&!m.hasPos()):
          st.squadMates().stream().anyMatch(m->m.status()==4&&m.maxHealth()==0&&!m.hasPos()),"real duel isolates teammate locations/vitals; custom label");
       Judgment.abort(s);BattleManager.judgmentForfeit(s,h.getUUID());BattleManager.syncAll(s);phase=9;t=0;}
     case 9->{if(st==null||st.huntRole()!=3)return;check(st.squadMates().isEmpty()&&st.teamRosters().isEmpty()&&!st.respawnAllowed()&&st.t2Alive()==2,"eliminated client only public status");resize(4);phase=19;t=0;}
     case 19->{if(t<12)return;shot("observer-gui4");phase=20;t=0;}
     case 20->{if(!picture.equals("observer-gui4"))return;BattleManager.stopMatch(s,false,false);phase=10;t=0;}
     case 10->{if(st!=null||t<8)return;check(true,"returned lobby clears overlay");actors(s,h);next();}
     case 11->{if(t<12||st==null)return;check(st.huntRole()==0,"new match no stale raid");crown(s,h);next();}
     case 12->{if(st==null||st.huntRole()!=1)return;check(st.squadMates().isEmpty()&&st.killBoard().isEmpty()&&st.teamRosters().isEmpty(),"king receives no private hunter entries");
      resize(3);next();}
     case 13->{if(t<20)return;shot("king-gui3");next();}
     case 14->{if(!picture.equals("king-gui3"))return;resize(4);phase=21;t=0;}
     case 21->{if(t<12)return;shot("king-gui4");phase=22;t=0;}
     case 22->{if(!picture.equals("king-gui4"))return;BattleManager.stopMatch(s,false,false);phase=15;t=0;}
     case 15->{if(st!=null||t<8)return;done=true;System.out.println("HUNT_HUD_COMPLETE");mc.execute(mc::stop);}
    }
   }catch(Throwable x){failed=true;x.printStackTrace();System.out.println("HUNT_HUD_FAIL phase="+phase+" "+x);mc.execute(mc::stop);}
 }
}
