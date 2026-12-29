package test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.lang.reflect.*;
import java.net.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.pvpbattle.BattleManager;
import pvp.pvpbattle.PvpBattleConfig;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Opt-in client witness: one actual rendering client, two full registered server players via in-process connections. */
@Mod.EventBusSubscriber(modid="crownwitness",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
@SuppressWarnings({"rawtypes","unchecked"})
public final class JudgmentWitness {
    static final boolean ON=Boolean.getBoolean("king.judgment.verify"), REGULAR=Boolean.getBoolean("king.judgment.regularKill");
    static final UUID A=UUID.fromString("cdaf2694-1e19-4014-9dc8-03fa1f8d1341"),B=UUID.fromString("cdaf2694-1e19-4014-9dc8-03fa1f8d1342");
    static final double CX=14304.5,CZ=-2352.5;
    static final Vec3 KSPAWN=new Vec3(14660.5,-34,-2159.5),HSPAWN=new Vec3(14684.5,-34,-2159.5);
    static final Class<?> J=clazz("pvp.pvpbattle.Judgment");static final Class<?> BM=BattleManager.class;
    static int checks,stage,ticks,since,warningStage;static boolean realWarningChecked;static long expectedDue,started;static float exterior,max,baseline,hunterAfterHit;
    static UUID chosen,outsider;static Vec3 originKing,originHunter;static float kingYaw,kingPitch,hunterYaw,hunterPitch;
    static volatile int capture;static int clientShot,clientDelay;static volatile boolean stop,click,hold;static boolean reject;
    static ServerPlayer king;static final Map<UUID,Guest> guests=new HashMap<>();static Method mouse;
    static Class<?> clazz(String s){try{return Class.forName(s);}catch(Exception e){throw new ExceptionInInitializerError(e);}}
    static final class Wire extends Connection {
        int pending=-1;Long keepAlive;final List<String> titles=new ArrayList<>();
        Wire(){super(PacketFlow.SERVERBOUND);}
        @Override public void send(Packet<?> packet){accept(packet);}
        @Override public void send(Packet<?> packet,PacketSendListener callback){accept(packet);}
        void accept(Packet<?> packet){if(packet instanceof ClientboundPlayerPositionPacket p)pending=p.getId();if(packet instanceof ClientboundKeepAlivePacket k)keepAlive=k.getId();if(packet instanceof ClientboundSetTitleTextPacket title)titles.add(title.getText().getString());}
        @Override public SocketAddress getRemoteAddress(){return new InetSocketAddress(InetAddress.getLoopbackAddress(),0);}
        @Override public boolean isMemoryConnection(){return true;}
    }
    record Guest(ServerPlayer player,Wire wire,EmbeddedChannel channel){}
    static Guest connect(MinecraftServer s,UUID id,String name){Wire w=new Wire();EmbeddedChannel c=new EmbeddedChannel(w);w.setProtocol(ConnectionProtocol.PLAY);var p=new ServerPlayer(s,s.overworld(),new GameProfile(id,name));s.getPlayerList().placeNewPlayer(w,p);Guest g=new Guest(p,w,c);guests.put(id,g);must(s.getPlayerList().getPlayer(id)==p,"real registered player "+name);return g;}
    static void disconnect(MinecraftServer s,UUID id){Guest g=guests.remove(id);if(g!=null){s.getPlayerList().remove(g.player);g.channel.finishAndReleaseAll();}}
    static ServerPlayer p(MinecraftServer s,UUID id){return s.getPlayerList().getPlayer(id);}
    static Field field(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    static Object get(Class<?> c,String n)throws Exception{return field(c,n).get(null);}
    static void put(Class<?> c,String n,Object v)throws Exception{field(c,n).set(null,v);}
    static Object invoke(Class<?> c,String n,Class<?>[] args,Object... v)throws Exception{var m=c.getDeclaredMethod(n,args);m.setAccessible(true);return m.invoke(null,v);}
    static Object duel()throws Exception{return get(J,"duel");}
    static UUID id(Object d,String key)throws Exception{return (UUID)field(d.getClass(),key).get(d);}
    static long due()throws Exception{return (long)get(J,"due");}
    static boolean out(UUID id)throws Exception{return ((Set)get(BM,"ELIMINATED")).contains(id);}
    static boolean near(Vec3 a,Vec3 b){return a.distanceTo(b)<.15;}
    static void must(boolean value,String label){if(!value)throw new AssertionError("stage="+stage+" "+label);checks++;System.out.println("JUDGMENT OK "+label);}
    static void floatNear(float got,float expected,String label){must(Math.abs(got-expected)<.06f,label+" actual="+got+" expected="+expected);}
    static void next(){stage++;since=ticks;}
    static long now(MinecraftServer s){return s.overworld().getGameTime();}
    static ServerPlayerPatch patch(ServerPlayer p){return EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);}
    static void land(ServerPlayer p,Vec3 pos,float y,float pitch){p.teleportTo(p.serverLevel(),pos.x,pos.y,pos.z,y,pitch);}
    static void ticker(){for(Guest g:guests.values()){var p=g.player;var w=g.wire;if(!w.isConnected())continue;if(w.pending>=0){int id=w.pending;w.pending=-1;p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(id));}if(w.keepAlive!=null){long id=w.keepAlive;w.keepAlive=null;p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(id));}p.connection.tick();if(w.pending<0&&!p.isRemoved()&&p.isAlive())p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),true));}}
    static void setup(MinecraftServer s)throws Exception{
        king=s.getPlayerList().getPlayers().get(0);s.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION).set(false,s);var a=connect(s,A,"JudgmentA").player;var b=connect(s,B,"JudgmentB").player;
        // Import only the verified standalone structure in the disposable flat QA world.
        for(int x=14652>>4;x<=14692>>4;x++)for(int z=-2180>>4;z<=-2140>>4;z++)s.overworld().getChunk(x,z);
        int placed=s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),"execute in minecraft:overworld run place template crownwitness:tribunal 14652 -36 -2180");
        must(placed>0,"placed actual 41x18x41 tribunal structure in isolated world");
        for(int x=(int)CX-16;x<CX+32;x+=16)for(int z=(int)CZ-16;z<CZ+32;z+=16)s.overworld().getChunk(x>>4,z>>4);
        // Exact safe pad for external restoration.
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),String.format(Locale.ROOT,"fill %d 80 %d %d 80 %d minecraft:quartz_block",(int)CX-5,(int)CZ-5,(int)CX+12,(int)CZ+6));
        int i=0;for(ServerPlayer p:List.of(king,a,b)){p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setHealth(p.getMaxHealth());land(p,new Vec3(CX+i*3,81,CZ),20+i,7+i);i++;}
    }
    static void prepareRaid(MinecraftServer s)throws Exception{
        put(BM,"mode",BattleManager.MODE_WAITING);put(BM,"phase",3);put(BM,"maxPhases",5);put(BM,"ticksRemaining",40000);put(BM,"phaseTotalTicks",40000);put(BM,"curX",CX);put(BM,"curZ",CZ);put(BM,"curR",1080d);put(BM,"currentDps",0d);put(BM,"multiTeamMatch",true);
        int i=0;for(ServerPlayer p:s.getPlayerList().getPlayers()){int t=i++==0?1:2;p.getTags().removeIf(tag->tag.matches("al_t[1-4]"));p.addTag("al_t"+t);((Map)get(BM,"SCROLL_ROSTER")).put(p.getUUID(),"t"+t);((Set)get(BM,"START_PRESENT")).add(p.getUUID());((Map)get(BM,"INITIAL_MATCH_TEAMS")).put(p.getUUID(),t);((Map)get(BM,"INITIAL_MATCH_NAMES")).put(p.getUUID(),p.getScoreboardName());}
        must(BattleManager.crownError(king,2)==null,"actual crown gate accepts registered players");king.getInventory().setItem(king.getInventory().selected,new ItemStack(ForgeRegistries.ITEMS.getValue(ResourceLocation.parse("eclipseking:authority"))));if(king==s.getPlayerList().getPlayers().get(0))click=true;else king.getMainHandItem().getItem().use(king.level(),king,InteractionHand.MAIN_HAND);
    }
    static void damageChecks(MinecraftServer s)throws Exception{
        must(BattleManager.raidActive()&&!BattleManager.isRespawnAllowed(),"permanent raid respawn lock on crown");
        must(guests.values().stream().allMatch(g->g.wire.titles.stream().anyMatch(t->t.contains("终局降临"))),"all registered clients got coronation title");capture=1;
        ServerPlayer a=p(s,A),b=p(s,B);max=king.getMaxHealth();king.setHealth(max-.25f);long x=due();king.invulnerableTime=0;king.hurt(a.damageSources().playerAttack(a),4);
        must(king.getHealth()<max-.25f&&due()>=x&&due()==now(s)+1200,"opponent direct real health loss resets full 60s");
        king.invulnerableTime=0;reject=true;float hp=king.getHealth();long d=due();king.hurt(b.damageSources().playerAttack(b),9);reject=false;must(king.getHealth()==hp&&due()==d,"cancelled hit does not reset");
        king.invulnerableTime=0;var arrow=new net.minecraft.world.entity.projectile.Arrow(s.overworld(),b);king.hurt(b.damageSources().arrow(arrow,b),4);must(king.getHealth()<hp&&due()==now(s)+1200,"projectile owner real health loss resets clock");
        long old=due();king.invulnerableTime=0;king.hurt(king.damageSources().magic(),3);must(due()==old,"unattributed environmental damage does not reset");
        king.setHealth(max*.75f+.125f);exterior=king.getHealth();originKing=king.position();kingYaw=king.getYRot();kingPitch=king.getXRot();
        baseline=0;for(var h:List.of(a,b)){h.setHealth(h.getMaxHealth());h.invulnerableTime=0;float before=h.getHealth();h.hurt(king.damageSources().indirectMagic(king,king),3);float lost=before-h.getHealth();if(baseline==0)baseline=lost;floatNear(lost,baseline,"same baseline king magic damage");h.setHealth(4);h.getFoodData().setFoodLevel(3);h.getFoodData().setSaturation(0);patch(h).setStamina(1);}
        must(baseline>0,"baseline nonzero");king.setHealth(exterior);expectedDue=due();started=now(s);must(BattleManager.judgmentWarning(king)==0,"warning hidden during first fifty seconds");
    }
    static void confirmDuel(MinecraftServer s,Object d)throws Exception{
        chosen=id(d,"hunter");outsider=chosen.equals(A)?B:A;var h=p(s,chosen);var o=p(s,outsider);
        originHunter=new Vec3(CX+(chosen.equals(A)?3:6),81,CZ);hunterYaw=chosen.equals(A)?21:22;hunterPitch=chosen.equals(A)?8:9;
        floatNear(king.getMaxHealth(),100,"true synced maxHP 100");floatNear(king.getHealth(),100,"king starts at 100 true HP");floatNear(h.getHealth(),h.getMaxHealth(),"challenger full health");floatNear(patch(h).getStamina(),patch(h).getMaxStamina(),"challenger full native stamina");must(h.getFoodData().getFoodLevel()==20,"challenger full hunger");must(near(king.position(),KSPAWN)&&near(h.position(),HSPAWN),"both reached correct arena pads");
        long end=(long)field(d.getClass(),"end").get(d);must(end-now(s)>=1198&&end-now(s)<=1200,"exact 1200 tick duel deadline");
        must(guests.values().stream().allMatch(g->g.wire.titles.stream().anyMatch(t->t.contains("被征召"))),"selected player title sent to both registered hunters");
        var outside=BattleManager.judgmentOutsideVitals(king,outsider);must(outside!=null&&outside[0]==exterior&&outside[1]==max,"outside watchers retain external HP");must(BattleManager.judgmentOutsideVitals(king,chosen)==null,"duel challenger sees genuine 100HP");
        capture=2;king.invulnerableTime=0;float hp=king.getHealth();king.hurt(o.damageSources().playerAttack(o),20);floatNear(king.getHealth(),hp,"outsider incoming blocked");o.invulnerableTime=0;float hpo=o.getHealth();o.hurt(king.damageSources().indirectMagic(king,king),3);floatNear(o.getHealth(),hpo,"outsider outgoing blocked");
        h.invulnerableTime=0;float before=h.getHealth();h.hurt(king.damageSources().indirectMagic(king,king),3);floatNear(before-h.getHealth(),baseline*2,"exact post-mitigation duel damage x2");hunterAfterHit=h.getHealth();
        // Test direct teleports (including custom mods that bypass Forge teleport events).
        land(o,HSPAWN,0,0);land(h,new Vec3(CX,81,CZ),0,0);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)public static void reject(LivingAttackEvent e){if(ON&&reject&&e.getEntity()==king)e.setCanceled(true);}
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(!ON||stop||event.phase!=TickEvent.Phase.END||!event.getServer().isSingleplayer()||event.getServer().getPlayerCount()<1)return;
        MinecraftServer s=event.getServer();ticks++;
        try{
            ticker();int dt=ticks-since;
            if(stage==0&&ticks>=40){setup(s);next();}
            else if(stage==1&&dt>=35){prepareRaid(s);next();}
            else if(stage==2&&BattleManager.raidActive()){damageChecks(s);next();}
            else if(stage==3){
                Object d=duel();if(warningStage==0&&dt>=30){put(J,"due",now(s)+180);must(BattleManager.judgmentWarning(king)>now(s),"simulated warning edge for cancellation test only");warningStage=1;capture=5;}
                else if(warningStage==1&&dt>=80){king.invulnerableTime=0;var h=p(s,A);king.hurt(h.damageSources().playerAttack(h),7);must(BattleManager.judgmentWarning(king)==0,"effective hurt immediately cancels warning");king.setHealth(exterior);expectedDue=due();started=now(s);warningStage=2;capture=6;}
                else if(warningStage==2&&now(s)<expectedDue){if(d!=null)throw new AssertionError("duel before exact 60s");long left=expectedDue-now(s);if(left>200&&BattleManager.judgmentWarning(king)!=0)throw new AssertionError("warning too early");if(left<=200&&!realWarningChecked){must(BattleManager.judgmentWarning(king)==expectedDue,"actual last ten seconds warning deadline");realWarningChecked=true;capture=7;}}
                else if(warningStage==2&&d!=null){must(BattleManager.judgmentWarning(king)==0,"warning off on entering duel");must(now(s)-started>=1198,"real elapsed 60 seconds without opponent damage: "+(now(s)-started));confirmDuel(s,d);next();}
            }
            else if(stage==4&&dt>=85){var h=p(s,chosen);var o=p(s,outsider);must(h.position().distanceTo(HSPAWN)<1,"duel escape corrected");must(o.position().distanceTo(HSPAWN)>10,"outsider ingress corrected");disconnect(s,chosen);next();}
            else if(stage==5&&dt>=25){var h=connect(s,chosen,chosen.equals(A)?"JudgmentA":"JudgmentB").player;floatNear(h.getHealth(),hunterAfterHit,"reconnect preserved duel damage");must(h.position().distanceTo(HSPAWN)<1,"reconnect remained in chamber");next();}
            else if(stage==6&&dt>=15){var h=p(s,chosen);king.invulnerableTime=0;king.hurt(h.damageSources().playerAttack(h),100000);must(king.isAlive()&&king.getHealth()==1&&!out(king.getUUID()),"lethal king duel hit atomically held at one HP");king.invulnerableTime=0;king.hurt(h.damageSources().playerAttack(h),100000);must(king.getHealth()==1,"repeat lethal denied before settlement");next();}
            else if(stage==7&&dt>=20){var h=p(s,chosen);must(duel()==null&&near(king.position(),originKing)&&near(h.position(),originHunter),"both returned to own original positions");floatNear(king.getHealth(),exterior,"outside HP restored exactly");floatNear(king.getMaxHealth(),max,"outside max restored exactly");must(!out(king.getUUID())&&!out(chosen)&&BattleManager.raidActive()&&!BattleManager.isRespawnAllowed(),"challenger wins without formal king elimination; lock persists");floatNear(h.getHealth(),hunterAfterHit,"challenger current HP retained");must(king.getAttribute(Attributes.MAX_HEALTH).getModifier(pvp.pvpbattle.Judgment.HP_TOKEN)==null,"temporary max token removed");must(due()>now(s)+1100,"next invocation clock reset; no immediate chain");capture=3;next();}
            else if(stage==8&&dt==45){put(J,"due",now(s)+1);}
            else if(stage==8&&duel()!=null){Object d=duel();chosen=id(d,"hunter");outsider=chosen.equals(A)?B:A;must((long)field(d.getClass(),"end").get(d)-now(s)>1190,"second duel full deadline");started=now(s);next();}
            else if(stage==9&&REGULAR&&dt==20&&duel()!=null){var h=p(s,chosen);h.invulnerableTime=0;h.hurt(king.damageSources().indirectMagic(king,king),1000);must(!h.isAlive(),"regular actual king magic kill");}
            else if(stage==9&&duel()==null){if(!REGULAR)must(now(s)-started>=1199,"real elapsed full timeout: "+(now(s)-started));else must(now(s)-started<1200,"normal kill before deadline");must(out(chosen)&&!out(king.getUUID()),"settlement eliminated exactly the challenger");must(guests.values().stream().anyMatch(g->g.wire.titles.stream().anyMatch(t->t.contains(REGULAR?"被君王击败":"被处决"))),"distinct actual verdict title");floatNear(king.getHealth(),exterior,"timeout restores external king HP");var h=p(s,chosen);must(!h.isAlive()||h.isSpectator(),"challenger real death or eliminated mode");if(!h.isAlive()){Guest prior=guests.get(chosen);h.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));guests.put(chosen,new Guest(p(s,chosen),prior.wire,prior.channel));}next();}
            else if(stage==10&&dt>=50){var h=p(s,chosen);must(h.isSpectator()&&out(chosen),"real respawn only observer");must(h.position().distanceTo(HSPAWN)>100,"real respawn returned outside chamber");must(!h.getPersistentData().contains("pvpbattle.royal_judgment_return"),"respawn return journal clear after stable tick");must(!h.setGameMode(GameType.SURVIVAL)&&h.isSpectator(),"alternate revival gamemode cancelled");var o=p(s,outsider);var revive=ForgeRegistries.ITEMS.getValue(ResourceLocation.parse("pvpbattle:revival_scroll"));o.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(revive));revive.use(o.level(),o,InteractionHand.MAIN_HAND);must(o.getMainHandItem().is(revive)&&o.getMainHandItem().getCount()==1&&out(chosen),"revival scroll not consumed and failed to revive");capture=4;next();}
                        else if(stage==11&&dt>=30){put(J,"due",now(s)+1);next();}
            else if(stage==12&&duel()!=null){chosen=id(duel(),"hunter");var h=p(s,chosen);must(h!=null,"remaining challenger enters third duel");disconnect(s,chosen);next();}
            else if(stage==13&&dt>=25){BattleManager.stopMatch(s,false,false);must(!BattleManager.raidActive()&&!out(chosen),"normal match stop restores rights");must(king.getAttribute(Attributes.MAX_HEALTH).getModifier(pvp.pvpbattle.Judgment.HP_TOKEN)==null&&near(king.position(),originKing),"active trial abort restores position and clears temporary HP");var h=connect(s,chosen,chosen.equals(A)?"JudgmentA":"JudgmentB").player;must(h.position().distanceTo(HSPAWN)>100,"offline trial member restored on real disk-backed login after match stop");next();}
            else if(stage==14&&dt>=20){king=p(s,A);for(ServerPlayer person:s.getPlayerList().getPlayers()){person.setGameMode(GameType.SURVIVAL);person.setHealth(person.getMaxHealth());person.getInventory().clearContent();}prepareRaid(s);next();}
            else if(stage==15&&BattleManager.raidActive()){put(J,"due",now(s)+180);must(BattleManager.judgmentWarning(king)>now(s),"hunter audience warning issued");capture=8;next();}
            else if(stage==16&&dt>=60){BattleManager.stopMatch(s,false,false);for(UUID id:List.copyOf(guests.keySet()))disconnect(s,id);System.out.println("JUDGMENT WITNESS PASS "+checks);stop=true;}
            if(ticks>3900)throw new AssertionError("witness timed out stage="+stage);
        }catch(Throwable t){System.err.println("JUDGMENT FAILED "+t);t.printStackTrace();try{if(BattleManager.isRunning())BattleManager.stopMatch(s,false,false);for(UUID id:List.copyOf(guests.keySet()))disconnect(s,id);}catch(Throwable q){q.printStackTrace();}stop=true;}
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(!ON||e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();if(stop){mc.stop();return;}if(mc.player==null||mc.level==null)return;
        try{if(mouse==null){for(var m:MouseHandler.class.getDeclaredMethods())if(Arrays.equals(m.getParameterTypes(),new Class<?>[]{long.class,int.class,int.class,int.class})){mouse=m;break;}mouse.setAccessible(true);}
            if(hold){mouse.invoke(mc.mouseHandler,mc.getWindow().getWindow(),1,0,0);hold=false;}
            if(click){mc.setWindowActive(true);mouse.invoke(mc.mouseHandler,mc.getWindow().getWindow(),1,1,0);click=false;hold=true;}
                        if(capture>0){clientShot=capture;capture=0;clientDelay=clientShot==2?42:16;}
            if(clientDelay>0&&--clientDelay==0){
                if(clientShot>=5){Class<?> hud=Class.forName("pvp.eclipseking.client.CrownHUD");int v=(int)hud.getMethod("judgmentTicks").invoke(null);int local=(int)hud.getMethod("localJudgmentTicks").invoke(null);
                    if(clientShot==6)must(v<0&&local<0,"actual client preview hidden after effective hit");
                    else if(clientShot==8)must(v>=0&&local<0,"actual hunter client receives warning under boss bar");
                    else must(v>=0&&local>=0,"actual King client shows final-ten-second warning");
                }
                Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),"judgment_"+clientShot+".png",mc.getMainRenderTarget(),c->{});
            }
        }catch(Throwable t){System.err.println("JUDGMENT FAILED CLIENT "+t);t.printStackTrace();stop=true;}
    }
}
