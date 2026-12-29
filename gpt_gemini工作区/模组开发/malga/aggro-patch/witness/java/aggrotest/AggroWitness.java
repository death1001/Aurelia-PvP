package aggrotest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.lang.reflect.*;
import java.net.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("aggrowitness")
@Mod.EventBusSubscriber(modid="aggrowitness",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
@SuppressWarnings({"rawtypes","unchecked"})
public final class AggroWitness {
    static final boolean ON=Boolean.getBoolean("malga.aggro.verify");
    static final UUID A=UUID.fromString("cdaf2694-1e19-4014-9dc8-1234531341a1"),B=UUID.fromString("cdaf2694-1e19-4014-9dc8-1234531341b2");
    static final Vec3 O=new Vec3(.5,80,.5);
    static final Class<?> D=clazz("pvp.malga.Duke"), ART=clazz("pvp.malga.Art"), T=clazz("pvp.malga.Tuning");
    static PathfinderMob boss;
    static ServerPlayer observer;
    static final Map<UUID,Guest> guests=new LinkedHashMap<>();
    static int stage,ticks,since,checks,skillIndex;static float wounded,obsHP;static Vec3 initial;static boolean generated;
    static volatile int capture;static volatile boolean stop;static int delay,shot,waiting;static boolean requested;
    static Class<?> clazz(String n){try{return Class.forName(n);}catch(Exception e){throw new ExceptionInInitializerError(e);}}
    static Field f(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    static Object get(String n)throws Exception{return f(D,n).get(boss);}
    static void put(String n,Object v)throws Exception{f(D,n).set(boss,v);}
    static Object call(String n,Class<?>[] types,Object... args)throws Exception{Method m=D.getDeclaredMethod(n,types);m.setAccessible(true);return m.invoke(boss,args);}
    static Object art(String n){return Enum.valueOf((Class)ART,n);}
    static String cast()throws Exception{return ((Object[])ART.getEnumConstants())[((CompoundTag)call("cast",new Class[0])).getInt("skill")].toString();}
    static Map roster()throws Exception{return (Map)get("party");}
    static ServerPlayer focus()throws Exception{return (ServerPlayer)get("focus");}
    static boolean fighting()throws Exception{return (boolean)get("fightActive");}
    static long alone()throws Exception{return (long)get("alone");}
    static boolean member(ServerPlayer p)throws Exception{return (boolean)call("member",new Class[]{ServerPlayer.class},p);}
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError("stage "+stage+" "+msg);checks++;System.out.println("AGGRO OK "+msg);}
    static void near(float got,float expect,String msg){check(Math.abs(got-expect)<.05f,msg+" actual="+got+" expected="+expect);}
    static void next(){stage++;since=ticks;}
    static final class Wire extends Connection {
        int pending=-1; Long keepAlive;Wire(){super(PacketFlow.SERVERBOUND);}
        @Override public void send(Packet<?> packet){accept(packet);}
        @Override public void send(Packet<?> packet,PacketSendListener callback){accept(packet);}
        void accept(Packet<?> packet){if(packet instanceof ClientboundPlayerPositionPacket p)pending=p.getId();if(packet instanceof ClientboundKeepAlivePacket k)keepAlive=k.getId();}
        @Override public SocketAddress getRemoteAddress(){return new InetSocketAddress(InetAddress.getLoopbackAddress(),0);}
        @Override public boolean isMemoryConnection(){return true;}
    }
    record Guest(ServerPlayer p,Wire w,EmbeddedChannel c){}
    static ServerPlayer connect(MinecraftServer s,UUID id,String name){
        Wire w=new Wire();EmbeddedChannel c=new EmbeddedChannel(w);w.setProtocol(ConnectionProtocol.PLAY);
        var p=new ServerPlayer(s,s.overworld(),new GameProfile(id,name));s.getPlayerList().placeNewPlayer(w,p);
        guests.put(id,new Guest(p,w,c));p.setGameMode(GameType.SURVIVAL);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(1000);
        check(s.getPlayerList().getPlayer(id)==p,"real registered server player "+name);return p;
    }
    static void leave(MinecraftServer s,UUID id){Guest g=guests.remove(id);if(g!=null){s.getPlayerList().remove(g.p);g.c.finishAndReleaseAll();}}
    static ServerPlayer p(UUID id){return guests.get(id).p;}
    static Vec3 at(double x,double y,double z){return O.add(x,y,z);}
    static void place(ServerPlayer p,Vec3 at,float yaw){p.teleportTo(p.serverLevel(),at.x,at.y,at.z,yaw,0);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;}
    static void ticker(){for(Guest g:guests.values()){var p=g.p;var w=g.w;if(!w.isConnected())continue;if(w.pending>=0){int id=w.pending;w.pending=-1;p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(id));}if(w.keepAlive!=null){long id=w.keepAlive;w.keepAlive=null;p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(id));}p.connection.tick();if(w.pending<0&&!p.isRemoved()&&p.isAlive())p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),true));}}
    static void setCfg(String n,Object value)throws Exception{((ForgeConfigSpec.ConfigValue)f(T,n).get(null)).set(value);}
    static void fill(ServerLevel w,int x1,int y1,int z1,int x2,int y2,int z2,net.minecraft.world.level.block.Block block){for(int x=x1;x<=x2;x++)for(int y=y1;y<=y2;y++)for(int z=z1;z<=z2;z++)w.setBlockAndUpdate(new BlockPos(x,y,z),block.defaultBlockState());}
    static PathfinderMob newBoss(ServerLevel w){var type=ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.parse("malga:ashen_grand_duke"));return (PathfinderMob)type.create(w);}
    static void setup(MinecraftServer s)throws Exception{
        ServerLevel w=s.overworld();observer=s.getPlayerList().getPlayers().get(0);
        var a=connect(s,A,"AggroA");var b=connect(s,B,"AggroB");
        observer.setGameMode(GameType.SURVIVAL);observer.setHealth(observer.getMaxHealth());obsHP=observer.getHealth();
        s.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION).set(false,s);
        for(int x=-6;x<=6;x++)for(int z=-5;z<=5;z++)w.getChunk(x,z);
        setCfg("ARENA",59.0);setCfg("PATROL",0.0);setCfg("MAP","minecraft:overworld;0.5,80,0.5;45.5,80,0.5;41.5,80,31.5;0.5,80,45.5;-40.5,80,31.5;-44.5,80,0.5;-40.5,80,-30.5;0.5,80,-44.5;41.5,80,-30.5;court");
        var arts=(Object[])f(T,"ARTS").get(null);for(int slot:new int[]{5,6}){Method range=arts[slot].getClass().getDeclaredMethod("range");range.setAccessible(true);((ForgeConfigSpec.ConfigValue)range.invoke(arts[slot])).set(59.0);}
        // Physical pillar blocks line of sight, but the floor on either side is navigable.
        fill(w,11,80,-3,12,89,3,Blocks.POLISHED_BLACKSTONE_BRICKS);
        // Closed small observation cage at the outer edge forces real sustained no-path/LOS.
        for(int x=64;x<=72;x++)for(int z=-5;z<=5;z++)if(x==64||x==72||z==-5||z==5)fill(w,x,80,z,x,97,z,Blocks.STONE);
        check(w.getBlockState(BlockPos.containing(O).below()).isCollisionShapeFullBlock(w,BlockPos.containing(O).below()),"QA flat physical floor at feet");boss=newBoss(w);boss.setPos(O.x,O.y,O.z);w.addFreshEntity(boss);
        place(observer,at(-7,0,0),-90);place(a,at(62,0,10),90);place(b,at(38,0,-12),90);capture=1;
    }
    static boolean hurt(ServerPlayer p,float hp){boss.invulnerableTime=0;return boss.hurt(p.damageSources().playerAttack(p),hp);}
    static void freezeSkills()throws Exception{Arrays.fill((long[])get("next"),Long.MAX_VALUE);call("begin",new Class[]{ART,ServerPlayer.class},art("REST"),null);put("free",Long.MAX_VALUE);}
    static void skill(int i)throws Exception{
      String[] names={"A1","CHAIN","QUAKE","RUSH","BLAST","PILLARS","STAR"};double[] distance={4,12,8,15,4,12,12};
      Vec3 launch=at(-20,0,-12+(i%3)*8);
      boss.getNavigation().stop();boss.setDeltaMovement(Vec3.ZERO);boss.setPos(launch.x,launch.y,launch.z);place(p(B),launch.add(0,0,distance[i]),180);
      put("focus",p(B));put("enraged",true);put("pending",false);call("begin",new Class[]{ART,ServerPlayer.class},art("REST"),null);
      Arrays.fill((long[])get("next"),Long.MAX_VALUE);((long[])get("next"))[i]=0;put("free",0L);put("review",boss.level().getGameTime()+50);
      Object result=call("pick",new Class[]{ServerPlayer.class},p(B));check(result!=null&&result.toString().equals(names[i]),"skill "+names[i]+" eligible at off-center origin");
      boss.tick();check(cast().equals(names[i]),"actual AI tick cast "+names[i]+" without running to throne");
      CompoundTag tag=(CompoundTag)call("cast",new Class[0]);Vec3 o=new Vec3(tag.getDouble("ox"),tag.getDouble("oy"),tag.getDouble("oz"));check(o.distanceTo(launch)<.6,"caster origin preserved "+names[i]);
      if(i>=5)check(Math.abs(tag.getDouble("centerx")-O.x)<.01&&Math.abs(tag.getDouble("centerz")-O.z)<.01,"ritual still uses actual court center "+names[i]);
      if(i==6)capture=3;
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(!ON||stop||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()<1)return;
        var s=e.getServer();ticks++;int dt=ticks-since;
        try{ticker();
            if(stage==0&&ticks>=45){setup(s);next();}
            else if(stage==1&&dt>=60){
                check(roster().isEmpty()&&!fighting()&&cast().equals("REST"),"neutral remains neutral despite nearest survival player");
                near(boss.getHealth(),1200,"fixed true health");near((float)boss.getAttributeValue(Attributes.FOLLOW_RANGE),80,"actual navigation range 80");
                place(p(B),at(73,0,-12),90);check(!hurt(p(B),10)&&roster().isEmpty(),"outside new admission radius cannot start");
                place(p(B),at(20,13,-12),90);check(!hurt(p(B),10)&&roster().isEmpty(),"above vertical admission cannot start");
                place(p(B),at(38,0,-12),90);var a=p(A);var arrow=new net.minecraft.world.entity.projectile.Arrow(s.overworld(),a);boss.invulnerableTime=0;
                check(boss.hurt(a.damageSources().arrow(arrow,a),24)&&fighting()&&member(a),"actual owned projectile at 62+ blocks enrolls attacker only");
                wounded=boss.getHealth();check(wounded<1200&&!member(observer)&&!member(p(B)),"damage applied without neutral bystander recruitment");initial=boss.position();capture=2;next();
            }
            else if(stage==2&&dt>=120){
                check(boss.position().distanceTo(initial)>5,"real navigation moves toward remote attacker through court");check(focus()==p(A),"focus remains actual long-distance attacker");
                check(boss.position().distanceTo(O)<64.5,"boss stays inside hard leash");place(p(A),at(68,0,0),90);freezeSkills();next();
            }
            else if(stage==3&&dt>=260){
                check(fighting()&&member(p(A))&&focus()==p(A)&&alone()==0,"sealed wall/no line of sight > old 200t never disengages");
                near(boss.getHealth(),wounded,"no healing despite prolonged obstruction");near(observer.getHealth(),obsHP,"neutral bystander unaffected by AI");
                place(p(A),at(77,0,8),90);next();
            }
            else if(stage==4&&dt>=20){
                check(member(p(A))&&focus()==p(A),"already engaged target retained at 77 blocks");place(p(A),at(76,15,0),90);next();
            }
            else if(stage==5&&dt>=20){
                check(member(p(A)),"engaged target retained through +15 vertical");place(p(B),at(-20,0,-8),90);check(hurt(p(B),24)&&member(p(B)),"second actual attacker admitted without reset");
                wounded=boss.getHealth();place(p(A),at(81,0,0),90);next();
            }
            else if(stage==6&&dt>=30){
                check(!member(p(A))&&member(p(B))&&focus()==p(B),"out-of-bounds combatant switches promptly to next active player");near(boss.getHealth(),wounded,"target swap preserves HP");
                place(p(A),at(50,0,0),90);next();
            }
            else if(stage==7&&dt>=10){
                check(member(p(A)),"previous real combatant returning inside retention is recovered");
                p(A).kill();next();
            }
            else if(stage==8&&dt>=15){
                check(!member(p(A))&&!roster().containsKey(A)&&focus()==p(B),"death invalidates former target, remaining hunter retained");near(boss.getHealth(),wounded,"death does not heal active encounter");
                // Real NBT round-trip while damaged and engaged; no copy of a world.
                CompoundTag n=new CompoundTag();boss.saveWithoutId(n);PathfinderMob prior=boss;boss=newBoss(s.overworld());boss.load(n);prior.discard();s.overworld().addFreshEntity(boss);next();
            }
            else if(stage==9&&dt>=20){
                check(fighting()&&member(p(B))&&focus()==p(B),"active roster resolves after real entity NBT reload");near(boss.getHealth(),wounded,"NBT reload did not heal");near(boss.getMaxHealth(),1200,"max HP unchanged after reload");CompoundTag legacy=new CompoundTag();boss.saveWithoutId(legacy);legacy.remove("malgaAggroVersion");legacy.putBoolean("returning",true);var migrated=newBoss(s.overworld());migrated.load(legacy);migrated.tick();near(migrated.getHealth(),wounded,"legacy active wounded migration does not immediately heal");migrated.discard();freezeSkills();skillIndex=0;next();
            }
            else if(stage==10){
                if(dt%4==0&&skillIndex<7)skill(skillIndex++);
                if(skillIndex==7&&dt>=60){freezeSkills();place(p(B),at(81,0,0),90);wounded=boss.getHealth();next();}
            }
            else if(stage==11&&dt>=295){
                check(fighting()&&alone()>200&&alone()<600,"brief all-player absence in grace, no reset");near(boss.getHealth(),wounded,"grace preserves damaged HP");
                place(p(B),at(50,0,8),90);next();
            }
            else if(stage==12&&dt>=20){
                check(member(p(B))&&focus()==p(B)&&alone()==0,"return within grace cancels reset");
                near(boss.getHealth(),wounded,"return from grace retains health");leave(s,B);next();
            }
            else if(stage==13&&dt>=590){
                check(fighting()&&alone()>=580&&alone()<600,"all offline still pending before exactly 600 ticks");near(boss.getHealth(),wounded,"no early regen on logout");next();
            }
            else if(stage==14&&!fighting()){
                check(roster().isEmpty()&&cast().equals("REST")&&boss.getHealth()==1200,"true full 600 tick empty field resets once to 1200");
                check(observer.getHealth()==obsHP,"neutral survival observer never targeted");
                check((boolean)get("returning"),"only real disengagement activates return-to-throne");capture=4;next();
            }
            else if(stage==15&&dt>=35){for(UUID id:List.copyOf(guests.keySet()))leave(s,id);System.out.println("AGGRO WITNESS PASS "+checks);stop=true;}
            if(ticks>2100)throw new AssertionError("witness timeout stage="+stage);
        }catch(Throwable x){System.err.println("AGGRO FAILED "+x);x.printStackTrace();try{for(UUID id:List.copyOf(guests.keySet()))leave(s,id);}catch(Throwable q){q.printStackTrace();}stop=true;}
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(!ON||e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();if(stop){mc.stop();return;}if(mc.level==null){if(mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen&&++waiting>90&&!requested){requested=true;mc.createWorldOpenFlows().loadLevel(mc.screen,"vfx_stage");System.out.println("AGGRO world open requested");}else if(requested&&++waiting>1200){System.err.println("AGGRO FAILED world open timeout");mc.stop();}return;}if(mc.player==null)return;
        if(capture>0){shot=capture;capture=0;delay=20;}
        if(delay>0&&--delay==0)Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),"aggro_"+shot+".png",mc.getMainRenderTarget(),c->{});
    }
}
