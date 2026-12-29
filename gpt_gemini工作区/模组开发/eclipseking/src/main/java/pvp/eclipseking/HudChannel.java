package pvp.eclipseking;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Recipient-specific view, in the server tick domain. No world positions or player identities in compass data. */
@Mod.EventBusSubscriber(modid="eclipseking")
public final class HudChannel {
 public static final int NONE=0,KING=1,HUNTER=2;
 public record Timers(long q,long e,long r,long f,long v,long g){
  public long at(int i){return switch(i){case 0->q;case 1->e;case 2->r;case 3->f;case 4->v;default->g;};}
 }
 static final Timers BLANK=new Timers(0,0,0,0,0,0);
 public record View(int role,UUID actor,UUID session,String dim,int phase,float hp,int max,int guard,int limit,int sun,
   boolean exposed,boolean down,boolean ultReady,int remaining,long domainEnd,long impact,boolean danger,int bossBearing,int allies,int fastCdMask,int blockedMask,int recastMask,Timers clocks,long judgmentEnd) {}
 public record Frame(View view,long tick){}
 public static final View HIDDEN=new View(0,new UUID(0,0),new UUID(0,0),"",0,0,0,0,0,0,false,false,false,0,0,0,false,-1,0,0,0,0,BLANK,0);
 private static volatile Frame client;
 public static Frame client(){return client;}
 public static void clear(){client=null;}
 private static final Map<ServerPlayer,Frame> sent=new WeakHashMap<>();
 static SimpleChannel channel;
 static void register(SimpleChannel net){
  channel=net;net.messageBuilder(Frame.class,3,NetworkDirection.PLAY_TO_CLIENT)
   .encoder(HudChannel::write).decoder(HudChannel::read).consumerMainThread((m,c)->{
     client=m.view.role==NONE?null:m;c.get().setPacketHandled(true);
   }).add();
 }
 static void write(Frame f,FriendlyByteBuf b){var v=f.view;b.writeByte(v.role);b.writeLong(f.tick);if(v.role==NONE)return;
  b.writeUUID(v.actor);b.writeUUID(v.session);b.writeUtf(v.dim);b.writeByte(v.phase);b.writeFloat(v.hp);
  b.writeVarInt(v.max);b.writeVarInt(v.guard);b.writeVarInt(v.limit);b.writeByte(v.sun);b.writeBoolean(v.exposed);b.writeBoolean(v.down);
  b.writeBoolean(v.ultReady);b.writeVarInt(v.remaining);b.writeLong(v.domainEnd);b.writeLong(v.impact);b.writeBoolean(v.danger);b.writeByte(v.bossBearing);b.writeVarInt(v.allies);b.writeByte(v.fastCdMask);b.writeByte(v.blockedMask);b.writeByte(v.recastMask);if(v.role==KING)for(int i=0;i<6;i++)b.writeVarLong(v.clocks.at(i));b.writeVarLong(v.judgmentEnd); }
 static Frame read(FriendlyByteBuf b){int kind=b.readUnsignedByte();long t=b.readLong();if(kind==0)return new Frame(HIDDEN,t);
  if(kind!=1&&kind!=2)throw new IllegalArgumentException("HUD audience");return new Frame(new View(kind,b.readUUID(),b.readUUID(),b.readUtf(256),b.readUnsignedByte(),b.readFloat(),
    b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readUnsignedByte(),b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readVarInt(),b.readLong(),b.readLong(),b.readBoolean(),b.readByte(),b.readVarInt(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),kind==KING?new Timers(b.readVarLong(),b.readVarLong(),b.readVarLong(),b.readVarLong(),b.readVarLong(),b.readVarLong()):BLANK,b.readVarLong()),t);}
 static int bearing(double dx,double dz){return dx*dx+dz*dz<.01?-1:Math.floorMod((int)Math.round(Totality.bearing(dx,dz)/45),8);}
 static boolean eligible(ServerPlayer p){return p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isCreative();}
 static int role(boolean self,boolean current,boolean raid,boolean sameLevel,boolean eligible,int rel){
  if(!sameLevel||!eligible||raid&&!current)return NONE;if(self)return KING;return raid&&rel==-1?HUNTER:NONE;}
 static boolean ultimate(ServerPlayer k,Regalia r){var m=Halberd.view(k);return r.apex()&&r.sun()==8&&!r.open()&&!r.down()&&!r.shifting()&&!r.active("action")&&!r.active("cdG")&&!r.active("domain")&&RoyalSkills.view(k)==null&&!RoyalSkills.domains.containsKey(k)&&(m==null||m.type==0);}
 static View make(ServerPlayer k,ServerPlayer viewer,int role,int remaining,int allies){
  if(role==NONE)return HIDDEN;Regalia r=Regalia.of(k);long now=k.level().getGameTime();var d=RoyalSkills.domains.get(k);var c=RoyalSkills.view(k);
  long impact=c!=null&&c.type==RoyalSkills.G&&RoyalSkills.age(k,c)<Totality.IMPACT?now+Totality.IMPACT-RoyalSkills.age(k,c):0;
  var delta=c==null?null:viewer.position().subtract(c.origin);
  boolean danger=impact!=0&&delta!=null&&Totality.damage(delta.x,delta.y,delta.z,c.yaw)>0;
  int fast=0,blocked=0,recast=0;
  if(role==KING)for(int i=0;i<6;i++){Regalia.Skill sk=Regalia.Skill.valueOf("QERFVG".substring(i,i+1));if(r.d.getInt("span"+sk)==sk.cd*4/5)fast|=1<<i;if(RoyalSkills.blocked(k,i+6)||i==5&&(r.active("domain")||d!=null))blocked|=1<<i;if(RoyalSkills.canRecast(k,i+6))recast|=1<<i;}
  Timers clocks=role!=KING?BLANK:new Timers(KingSync.ready(k,r,"Q"),KingSync.ready(k,r,"E"),KingSync.ready(k,r,"R"),KingSync.ready(k,r,"F"),KingSync.ready(k,r,"V"),KingSync.ready(k,r,"G"));
    float[] outside=role==HUNTER?RaidLink.outsideVitals(k,viewer.getUUID()):null;
  if(outside!=null)return new View(role,k.getUUID(),Halberd.session(k),k.level().dimension().location().toString(),r.phase(),outside[0],Math.round(outside[1]),r.guard(),r.limit(),r.sun(),r.open(),r.down(),false,remaining,0,0,false,-1,0,0,0,0,BLANK,0);
  return new View(role,k.getUUID(),Halberd.session(k),k.level().dimension().location().toString(),r.phase(),k.getHealth(),Math.round(k.getMaxHealth()),r.guard(),r.limit(),r.sun(),r.open(),r.down(),role==KING&&ultimate(k,r),remaining,
   d==null?0:now+Math.max(0,300-RoyalSkills.age(k,d)),impact,danger,
   role==HUNTER?bearing(k.getX()-viewer.getX(),k.getZ()-viewer.getZ()):-1,role==HUNTER?allies:0,fast,blocked,recast,clocks,RaidLink.judgmentWarning(k));}
 // pvpbattle 1.2.1 has no public offline roster iterator. Read only the two stable, mod-owned ledger fields.
 // If that integration changes, fail closed for membership and mark unverified counts unavailable.
 static final class Ledger{
  static final java.lang.reflect.Field off=field("DISCONNECTED_AT"),out=field("ELIMINATED");
  static java.lang.reflect.Field field(String n){try{var f=pvp.pvpbattle.BattleManager.class.getDeclaredField(n);return f.trySetAccessible()?f:null;}catch(ReflectiveOperationException|RuntimeException ex){return null;}}
  static Set<?> eliminated(){try{return out==null?null:(Set<?>)out.get(null);}catch(ReflectiveOperationException e){return null;}}
  static int offline(ServerPlayer k,Set<?> excluded){try{if(off==null||excluded==null)return -1;int n=0;for(Object o:((Map<?,?>)off.get(null)).keySet())if(o instanceof UUID id&&!excluded.contains(id)&&RaidLink.relation(k.getUUID(),id)==-1&&k.server.getPlayerList().getPlayer(id)==null)n++;return n;}catch(ReflectiveOperationException e){return -1;}}
 }
 static void send(ServerPlayer p,View v,long now){var old=sent.get(p);if(v.role==0 && old==null)return;
  if(old!=null&&old.view.equals(v)&&now>=old.tick&&now-old.tick<20)return;
  var f=new Frame(v,now);if(v.role==0)sent.remove(p);else sent.put(p,f);
  if(p.connection!=null&&!(p instanceof net.minecraftforge.common.util.FakePlayer))channel.send(PacketDistributor.PLAYER.with(()->p),f);}
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||e.getServer().getTickCount()%4!=0)return;
  update(e.getServer().getPlayerList().getPlayers());
 }
 static void update(List<ServerPlayer> players){Map<ServerPlayer,View> views=new IdentityHashMap<>();
  for(var k:players){if(!Transformation.active(k)||!k.isAlive()||k.isSpectator())continue;
   boolean raid=RaidLink.marked(k),current=raid&&RaidLink.current(k);if(raid&&!current)continue;
   Set<?> out=raid?Ledger.eliminated():Set.of();List<ServerPlayer> hs=new ArrayList<>();
   if(current&&out!=null)for(var p:players)if(role(false,current,raid,p.serverLevel()==k.serverLevel(),eligible(p)&&!out.contains(p.getUUID()),RaidLink.relation(k.getUUID(),p.getUUID()))==HUNTER)hs.add(p);
   int grace=raid?Ledger.offline(k,out):0;int count=raid?(grace>=0?hs.size()+grace:-2):-1;
   views.put(k,make(k,k,KING,count,0));
   for(var p:hs){int mask=0;for(var a:hs)if(a!=p){int i=bearing(a.getX()-p.getX(),a.getZ()-p.getZ());if(i>=0)mask|=1<<i;}
    views.putIfAbsent(p,make(k,p,HUNTER,count,mask));}
  }
  for(var p:players)send(p,views.getOrDefault(p,HIDDEN),p.level().getGameTime());
 }
 @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)sent.remove(p);}
 @SubscribeEvent public static void stop(ServerStoppedEvent e){sent.clear();}
}
