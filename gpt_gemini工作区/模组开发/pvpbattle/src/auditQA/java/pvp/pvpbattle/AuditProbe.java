package pvp.pvpbattle;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/** Isolated test driver only. A real integrated client with extra simulated server-player slots. */
@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public final class AuditProbe {
    static boolean ran;static int ticks;
    static final List<ServerPlayer> owned=new ArrayList<>();
    static List<ServerPlayer> list;static Map<UUID,ServerPlayer> index;
    static Field fld(String n)throws Exception{var f=BattleManager.class.getDeclaredField(n);f.setAccessible(true);return f;}
    static void put(String n,Object o)throws Exception{fld(n).set(null,o);}
    static Object call(String n,MinecraftServer s)throws Exception{var m=BattleManager.class.getDeclaredMethod(n,MinecraftServer.class);m.setAccessible(true);return m.invoke(null,s);}
    static <T> T data(String n)throws Exception{return (T)fld(n).get(null);}
    static Map<UUID,String> roster()throws Exception{return data("SCROLL_ROSTER");}
    static Set<UUID> eliminated()throws Exception{return data("ELIMINATED");}
    static void check(boolean v,String key){if(!v)throw new AssertionError(key);System.out.println("[AUDIT_PASS] "+key);}
    static void discover(MinecraftServer s,ServerPlayer a)throws Exception{
        for(Field f:net.minecraft.server.players.PlayerList.class.getDeclaredFields()){f.setAccessible(true);Object v=f.get(s.getPlayerList());
            if(v instanceof List l&&l.contains(a)){try{int n=l.size();l.add(a);l.remove(n);list=l;}catch(UnsupportedOperationException ignored){}}
            if(v instanceof Map m&&m.get(a.getUUID())==a){try{m.put(a.getUUID(),a);index=m;}catch(UnsupportedOperationException ignored){}}}
        if(list==null||index==null)throw new AssertionError("test slot discovery");
    }
    static final class Actor extends FakePlayer {
        int pulses;float lastPulse;
        Actor(ServerLevel w,String name){this(w,name,UUID.randomUUID());}
        Actor(ServerLevel w,String name,UUID id){super(w,new GameProfile(id,name));}
        @Override public boolean isInvulnerableTo(DamageSource ds){return false;}
        @Override public void die(DamageSource ds){setHealth(0);BattleManager.onPlayerDeath(this,null);}
        @Override public boolean hurt(DamageSource s,float n){pulses++;lastPulse=n;return super.hurt(s,n);}
    }
    static Actor respawnActor(Actor old){
        exclude(old);Actor p=new Actor(old.serverLevel(),old.getGameProfile().getName(),old.getUUID());
        for(String tag:old.getTags())p.addTag(tag);p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.setPos(old.position());p.setHealth(20);
        owned.remove(old);owned.add(p);include(p);BattleManager.onPlayerRespawn(p,false);return p;
    }
    static void include(ServerPlayer p){if(!list.contains(p))list.add(p);index.put(p.getUUID(),p);}
    static void exclude(ServerPlayer p){list.remove(p);index.remove(p.getUUID());}
    static Actor actor(ServerLevel w,String name,int team)throws Exception{
        Actor p=new Actor(w,name);p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.addTag("al_t"+team);p.setPos(14304.5,84,-2352.5);p.setHealth(20);owned.add(p);include(p);roster().put(p.getUUID(),"t"+team);return p;
    }
    static void setup(MinecraftServer s,ServerPlayer a)throws Exception{
        var w=s.overworld();PvpBattleConfig.AUTO_START_PVPLOOT.set(false);PvpBattleConfig.TEAM_SPAWN_TOGETHER.set(false);
        for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++)w.setBlockAndUpdate(new BlockPos(14304+dx,83,-2352+dz),Blocks.SMOOTH_STONE.defaultBlockState());
        a.setGameMode(GameType.SURVIVAL);a.teleportTo(w,14304.5,84,-2352.5,0,0);a.addTag("al_t1");
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle start");discover(s,a);
        put("mode",BattleManager.MODE_WAITING);put("phase",1);put("multiTeamMatch",false);
        roster().put(a.getUUID(),"t1");check(BattleManager.scrollView(a).actor(),"real /pvpbattle start + live roster");
    }
    static void resetCase(MinecraftServer s,ServerPlayer a)throws Exception{
        Cupid.reset();for(var p:owned){exclude(p);roster().remove(p.getUUID());}owned.clear();eliminated().clear();
        for(String n:List.of("DISCONNECTED_AT","DISCONNECTED_TEAM","AWAY_HP","AWAY_STORM","SCROLL_DEATHS"))((Map)fld(n).get(null)).clear();
        ((Set)fld("PENDING_SAFE_RESPAWN").get(null)).clear();put("mode",BattleManager.MODE_WAITING);put("phase",1);put("multiTeamMatch",false);put("raid",null);
        a.setGameMode(GameType.SURVIVAL);a.setHealth(a.getMaxHealth());
    }
    static void probe(String type,MinecraftServer s,ServerPlayer a)throws Exception{
        var m=Class.forName(type).getDeclaredMethod("run",MinecraftServer.class,ServerPlayer.class);m.setAccessible(true);
        try{m.invoke(null,s,a);}catch(InvocationTargetException ex){throw new AssertionError(type,ex.getCause());}
    }
    static void late()throws Exception{put("phase",PvpBattleConfig.RESPAWN_CUTOFF_PHASE.get());}
    static void pair(Actor a,Actor b){Cupid.spent=true;check(Cupid.bind(a,b),"real Cupid.bind on separate eligible squads");}
    static void four(MinecraftServer s,ServerPlayer local)throws Exception{
        var w=s.overworld();ServerPlayer k=local;local.teleportTo(w,14304.5,84,-2352.5,0,0);var h=actor(w,"QA_ReturnH",2);
        var token=UUID.randomUUID();put("raid",new RaidRound(token,k.getUUID(),Map.of(k.getUUID(),"t1",h.getUUID(),"t2")));
        var j=JudgmentJournal.get(s);k.setHealth(16);j.begin(s,k,h);
        var persisted=j.save(new CompoundTag());check(token.equals(JudgmentJournal.load(persisted).get(k.getUUID()).roundId()),"4.1 return token survives SavedData serialization");
        k.setPos(k.getX()+2,k.getY(),k.getZ());k.setHealth(6);check(j.recover(k)&&k.getHealth()==16&&Math.abs(k.getX()-14304.5)<.02,"4.2 valid same-raid return restores position and HP");
        put("raid",new RaidRound(UUID.randomUUID(),k.getUUID(),Map.of(k.getUUID(),"t1",h.getUUID(),"t2")));
        h.setPos(14306.5,84,-2352.5);h.setHealth(5);check(!j.recover(h)&&Math.abs(h.getX()-14306.5)<.02&&h.getHealth()==5&&!j.pending(h),"4.3 new raid discards old SavedData and backup; no movement/HP restore");
        j.begin(s,k,h);var backup=k.getPersistentData().getCompound("pvpbattle.royal_judgment_return").copy();exclude(k);JudgmentJournal.invalidateAll(s);include(k);
        put("raid",null);k.setPos(14306.5,84,-2352.5);k.setHealth(4);k.getPersistentData().put("pvpbattle.royal_judgment_return",backup);
        k.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(Judgment.HP_TOKEN,"qa-return",100,AttributeModifier.Operation.ADDITION));
        check(!Judgment.recoverLogin(k)&&Math.abs(k.getX()-14306.5)<.02&&k.getHealth()==4&&k.getAttribute(Attributes.MAX_HEALTH).getModifier(Judgment.HP_TOKEN)==null&&!j.pending(k),"4.4 offline old-round login: no teleport/heal and duel modifier removed");
        put("raid",new RaidRound(token,k.getUUID(),Map.of(k.getUUID(),"t1",h.getUUID(),"t2")));j.begin(s,k,h);eliminated().add(h.getUUID());h.setPos(14305.5,84,-2352.5);
        check(!Judgment.recoverRespawn(h)&&Math.abs(h.getX()-14305.5)<.02&&!j.pending(h),"4.5 eliminated hunter keeps spectator respawn authority");JudgmentJournal.invalidateAll(s);
    }
    static void five(MinecraftServer s,ServerPlayer local)throws Exception{
        var w=s.overworld();var a=actor(w,"QA_EchoA",2);var b=actor(w,"QA_EchoB",3);pair(a,b);
        a.kill();a=respawnActor(a); // confirmed respawn before the deferred Cupid boundary
        check(Cupid.pending(b.getUUID()),"5.1 fast real respawn preserves observed early debt");
        late();Cupid.tick(s);check(!Cupid.finalLoss&&!BattleManager.isEliminated(a.getUUID())&&!BattleManager.isEliminated(b.getUUID())&&BattleManager.cupidNaturallyPending(b.getUUID()),"5.2 delayed revivable debt never escalates to a terminal pair loss");
        b=respawnActor(b);check(!BattleManager.cupidNaturallyPending(b.getUUID())&&!b.isSpectator()&&a.isAlive(),"5.3 late co-death honors its one original respawn");
        resetCase(s,local);a=actor(w,"QA_PendA",2);b=actor(w,"QA_PendB",3);pair(a,b);
        a.kill();Cupid.tick(s);b=respawnActor(b);late();a=respawnActor(a);Cupid.tick(s);
        System.out.println("[AUDIT_DIAG] pending transition A="+BattleManager.isEliminated(a.getUUID())+" B="+BattleManager.isEliminated(b.getUUID())+" finalLoss="+Cupid.finalLoss+" debt="+Cupid.debt+" retry="+Cupid.retryAt+" pair="+Cupid.paired());
        check(BattleManager.isEliminated(a.getUUID())&&BattleManager.isEliminated(b.getUUID())&&Cupid.finalLoss,"5.4 outstanding ordinary death crosses cutoff: permanent pair elimination once");
    }
    static void six(MinecraftServer s,ServerPlayer local)throws Exception{
        var w=s.overworld();var a=actor(w,"QA_ElseA",2);var b=actor(w,"QA_ElseB",3);pair(a,b);late();a.setPos(12,78,12);check(!BattleManager.inCombatArea(a),"6.1 out-of-combat-area fixture");
        a.kill();Cupid.tick(s);check(BattleManager.isEliminated(b.getUUID())&&Cupid.lockedRevival(a.getUUID()),"6.2 real roster death outside arena propagates and locks single revival");
        resetCase(s,local);a=actor(w,"QA_SwapA",2);b=actor(w,"QA_SwapB",3);pair(a,b);
        BattleManager.applySwapTeamChanges(s,Map.of(a,0));late();eliminated().add(local.getUUID());
        check(BattleManager.scrollView(a).team().equals("solo:"+a.getUUID()),"6.3 real swap-team effect preserves authoritative solo identity");
        BattleManager.cupidEndTick(s);check(fld("mode").getInt(null)==BattleManager.MODE_VICTORY&&((String)fld("winnerDisplay").get(null)).contains("恋人"),"6.4 sole surviving pair across solo and team wins only at two-team boundary");
    }
    static void seven(MinecraftServer s,ServerPlayer local)throws Exception{
        var n=s.getLevel(Level.NETHER);var a=actor(n,"QA_OtherDim",2);var by=actor(n,"QA_Outsider",3);roster().remove(by.getUUID());
        late();put("currentDps",3d);call("applyStormDamage",s);check(a.pulses==1&&a.lastPulse==3&&by.pulses==0,"7.1 active outsider dimension receives storm; nonparticipant untouched");
        a.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);call("applyStormDamage",s);check(a.pulses==1,"7.2 spectator in other dimension never receives storm");
        a.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);put("mode",BattleManager.MODE_FINAL_CLOSED);call("applyStormDamage",s);check(a.pulses==2,"7.3 final global storm covers other dimensions");
    }
    static void eight(MinecraftServer s,ServerPlayer local)throws Exception{
        late();put("mode",BattleManager.MODE_FINAL_CLOSED);put("currentDps",4d);PvpBattleConfig.DISCONNECT_GRACE_SECONDS.set(45);
        var w=s.overworld();var a=actor(w,"QA_Away",2);BattleManager.onPlayerLogout(a);exclude(a);
        put("multiTeamMatch",true);call("checkVictoryNow",s);check(BattleManager.cupidReserved(a.getUUID())&&fld("mode").getInt(null)==BattleManager.MODE_FINAL_CLOSED,"8.1 ordinary final disconnect reserves team; no early result");
        call("applyStormDamage",s);include(a);BattleManager.noteScrollLogin(a);check(!BattleManager.cupidReserved(a.getUUID())&&!eliminated().contains(a.getUUID())&&a.pulses==1&&a.lastPulse==4,"8.2 reconnect within grace charges exactly missed final storm");
        a.setHealth(4);BattleManager.onPlayerLogout(a);exclude(a);call("applyStormDamage",s);check(eliminated().contains(a.getUUID())&&!BattleManager.cupidReserved(a.getUUID()),"8.3 lethal offline storm ends seat rather than granting offline win");
        var b=actor(w,"QA_Expired",3);BattleManager.onPlayerLogout(b);exclude(b);Map<UUID,Long> at=data("DISCONNECTED_AT");at.put(b.getUUID(),w.getGameTime()-901);
        include(b);BattleManager.noteScrollLogin(b);check(eliminated().contains(b.getUUID())&&b.isSpectator(),"8.4 login just after deadline cannot steal an expired slot");
    }
    @FunctionalInterface interface Case { void run() throws Exception; }
    static int failures;
    static void each(String name,Case test,MinecraftServer s,ServerPlayer p)throws Exception{
        try{test.run();}catch(Throwable ex){failures++;System.out.println("[AUDIT_GROUP_FAIL] "+name+" : "+ex);ex.printStackTrace();}
        finally{resetCase(s,p);}
    }
    static void realCrown(MinecraftServer s, ServerPlayer local)throws Exception {
        late();actor(s.overworld(),"QA_Hunt1",2);actor(s.overworld(),"QA_Hunt2",3);
        local.getInventory().setItem(39,new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("eclipseking","authority")))); 
        Method m=Class.forName("pvp.eclipseking.RaidLink").getDeclaredMethod("coronate",ServerPlayer.class);m.setAccessible(true);
        Object result=m.invoke(null,local);check(result==null&&BattleManager.raidActive(),"3.1 production RaidLink.coronate registers real raid: "+result);
        local.getInventory().add(new ItemStack(Items.ARROW));BattleManager.endRaidTick(s);
        check(BattleManager.raidActive()&&!BattleManager.isEliminated(local.getUUID())&&!local.isSpectator(),"3.2 actual tickRaid retains a living crowned player after item entered inventory");
        call("finishRaid",s);
    }
    @SubscribeEvent public static void step(TickEvent.ServerTickEvent e){
        if(ran||e.phase!=TickEvent.Phase.END||e.getServer().getPlayerCount()==0||++ticks<50)return;ran=true;var s=e.getServer();var local=s.getPlayerList().getPlayers().get(0);
        if(!FMLPaths.GAMEDIR.get().toString().contains(".work")||System.getProperty("taotie.vfx.capture","").isBlank())throw new IllegalStateException("QA sandbox only");
        try{
            setup(s,local);each("bell",()->probe("pvp.pvpbattle.BellAuditProbe",s,local),s,local);
            each("king",()->probe("pvp.eclipseking.KingAuditProbe",s,local),s,local);
            each("real crown",()->realCrown(s,local),s,local);
            each("journal",()->four(s,local),s,local);each("cutoff",()->five(s,local),s,local);each("solo",()->six(s,local),s,local);
            each("dimensions",()->seven(s,local),s,local);each("offline",()->eight(s,local),s,local);
            if(failures>0)throw new AssertionError("group failures="+failures);
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle stop");System.out.println("[AURELIA_AUDIT_COMPLETE]");
            local.sendSystemMessage(Component.literal("Aurelia | multiplayer rules QA passed"));
            var mc=Minecraft.getInstance();mc.execute(()->Screenshot.grab(new java.io.File(System.getProperty("taotie.vfx.capture")),"audit-result.png",mc.getMainRenderTarget(),msg->mc.execute(mc::stop)));
        }catch(Throwable t){System.out.println("[AURELIA_AUDIT_FAIL] "+t);t.printStackTrace();Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
    }
}