package pvp.pvpbattle;

import java.util.*;
import java.util.function.Predicate;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import com.mojang.logging.LogUtils;

/** Server-thread-only collection, event driven. One anonymous immutable snapshot per match. */
public final class MatchStats {
    public static final int API_VERSION=1;
    private static MatchMetrics.Session session;
    private static MinecraftServer server;
    private static volatile MatchMetricsStore store;
    private static int snapshotsQueued;
    private static Finish scheduled;
    private static final int CAP=256;
    private static final Map<UUID,Receipt> lethal=new HashMap<>();
    private static final Map<UUID,Death> deaths=new HashMap<>();
    private static final Set<UUID> confirmed=new HashSet<>();
    private static final Map<UUID,String> bossInstances=new HashMap<>();
    private static final Map<UUID,Receipt> bossLethal=new HashMap<>();
    private static final Map<UUID,BossDeath> bossPending=new HashMap<>();
    private record BossDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event,LivingEntity entity,long tick){}
    private static final Map<String,Predicate<LivingEntity>> bossKinds=new HashMap<>();
    private record Receipt(long tick,DamageSource source,UUID owner,String weapon){}
    private record Death(long tick,Receipt hit,boolean finalElimination){}
    private record Finish(MatchMetrics.Outcome outcome,Set<UUID> winners){}
    private MatchStats(){}
    private static boolean active(MinecraftServer s){return session!=null&&server==s&&s.isSameThread()&&PvpBattleConfig.STATS_ENABLED.get();}
    public static boolean collecting(ServerPlayer p){return p!=null&&active(p.server)&&scheduled==null&&BattleManager.statsActor(p);}
    public static boolean collecting(MinecraftServer s){return active(s)&&scheduled==null;}
    private static long now(){return server.overworld().getGameTime();}
    private static Path directory(){return FMLPaths.GAMEDIR.get().resolve("aurelia-match-stats");}
    private static String version(){
        try{
            String revision=PvpBattleConfig.STATS_REVISION.get();
            var versions=ModList.get().getMods().stream().map(m->m.getModId()+"="+m.getVersion()).sorted().toList();
            String manifest=String.join(";",versions)+";revision="+revision+";grace="+PvpBattleConfig.GRACE_SECONDS.get()+";cutoff="+PvpBattleConfig.RESPAWN_CUTOFF_PHASE.get()+";keep="+PvpBattleConfig.KEEP_INVENTORY_DURING_RESPAWN.get()+";wait="+PvpBattleConfig.WAIT_SECONDS.get()+";shrink="+PvpBattleConfig.SHRINK_SECONDS.get()+";radii="+PvpBattleConfig.TARGET_RADII.get()+";dps="+PvpBattleConfig.STORM_DPS.get();
            return "1.3.2-"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(manifest.getBytes(StandardCharsets.UTF_8))).substring(0,16);
        }catch(Exception ex){return "1.3.2-unversioned";}
    }
    static void start(MinecraftServer s,Collection<UUID> participants){
        end(s); if(!PvpBattleConfig.STATS_ENABLED.get()||participants.isEmpty())return;
        server=s; session=new MatchMetrics.Session(UUID.randomUUID(),version(),System.currentTimeMillis());
        for(UUID id:participants)session.participant(id);
    }
    static void admit(MinecraftServer s,UUID id){if(active(s)&&scheduled==null)session.participant(id);}
    static void forfeit(MinecraftServer s,UUID id){if(active(s)&&BattleManager.statsRoster(id))session.forfeit(id);}
    public static void weaponUse(ServerPlayer p,String id){if(collecting(p)&&id!=null)session.weaponUse(p.getUUID(),id);}
    public static void transformation(ServerPlayer p,String id){if(collecting(p)&&id!=null)session.transformation(p.getUUID(),id);}
    /** Explicit boss registry, for future mods. Current official arena admission is reused. */
    public static synchronized boolean registerBoss(ResourceLocation entity,Predicate<LivingEntity> eligibility){
        if(entity==null||eligibility==null||bossKinds.size()>=128)return false;
        return bossKinds.putIfAbsent(entity.toString(),eligibility)==null;
    }
    private static String identifyBoss(LivingEntity v){
        var key=ForgeRegistries.ENTITY_TYPES.getKey(v.getType());if(key==null)return null;
        String id=key.toString();var matcher=bossKinds.get(id);
        try{if(matcher!=null)return matcher.test(v)?id:null;var b=BossAnnounce.identify(v);return b==null?null:b.id();}
        catch(RuntimeException|LinkageError ex){CombatReadability.failure(key,ex);return null;}
    }
    static void settled(CombatReadability.Settlement hit){
        if(!(hit.target().level() instanceof net.minecraft.server.level.ServerLevel level)||!collecting(level.getServer()))return;
        var owner=hit.owner();var target=hit.target();
        if(owner==null||!collecting(owner)||owner==target||owner.level()!=level)return;
        if(target instanceof ServerPlayer p){
            if(!BattleManager.statsVictim(p)||!BattleManager.statsOpponents(owner,p))return;
            String id=MatchSources.weapon(hit);
            if(id!=null)session.weaponUse(owner.getUUID(),id);
            if(p.getHealth()<=0&&lethal.size()<CAP)lethal.put(p.getUUID(),new Receipt(now(),hit.source(),owner.getUUID(),id));
            return;
        }
        if(level!=server.overworld()||target.isAlliedTo(owner)||owner.isAlliedTo(target))return;
        String id=bossInstances.get(target.getUUID());
        if(id==null&&hit.health()>0&&bossInstances.size()<MatchMetrics.MAX_ACTIVE_BOSSES){id=identifyBoss(target);if(id!=null){bossInstances.put(target.getUUID(),id);session.bossBegin(id,target.getUUID(),now());}}
        if(id!=null){String w=MatchSources.weapon(hit);if(w!=null)session.weaponUse(owner.getUUID(),w);if(target.getHealth()<=0&&bossLethal.size()<CAP)bossLethal.put(target.getUUID(),new Receipt(now(),hit.source(),owner.getUUID(),w));}
    }
    /** Boss reset/removal adapter. Called only on a proven native reset. */
    public static void bossReset(LivingEntity e){
        if(!(e.level() instanceof net.minecraft.server.level.ServerLevel w)||!active(w.getServer()))return;
        String id=bossInstances.remove(e.getUUID());bossLethal.remove(e.getUUID());bossPending.remove(e.getUUID());if(id!=null)session.bossEnd(id,e.getUUID(),now(),false);
    }
    static void stageBossDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event){
        var e=event.getEntity();if(!(e.level() instanceof net.minecraft.server.level.ServerLevel w)||!collecting(w.getServer())||!bossInstances.containsKey(e.getUUID()))return;
        if(!event.isCanceled()&&bossPending.size()<CAP)bossPending.put(e.getUUID(),new BossDeath(event,e,now()));
    }
    static void bossLeft(LivingEntity e){if(e.getRemovalReason()!=net.minecraft.world.entity.Entity.RemovalReason.KILLED)bossReset(e);}
    private static void verifyBossDeaths(){
        if(bossPending.isEmpty())return;
        for(var b:bossPending.values()){
            var e=b.entity();var id=e.getUUID();var hit=bossLethal.remove(id);
            if(b.event().isCanceled()||e.isAlive()||!e.isDeadOrDying())continue;
            String kind=bossInstances.remove(id);if(kind==null)continue;
            boolean legal=hit!=null&&hit.tick()==b.tick()&&hit.source()==b.event().getSource();
            session.bossEnd(kind,id,b.tick(),legal);
        }
        bossPending.clear();
    }
    static void stageDeath(ServerPlayer v,DamageSource source){
        if(!collecting(v.server)||!BattleManager.statsVictim(v)||deaths.size()>=CAP)return;
        var hit=lethal.remove(v.getUUID());
        if(hit!=null&&(hit.tick()!=now()||hit.source()!=source||BattleManager.recapCause(v)!=null))hit=null;
        deaths.put(v.getUUID(),new Death(now(),hit,BattleManager.statsFinalDeath(v)));
    }
    public static void commitDeath(ServerPlayer v){
        if(!active(v.server)||v.getHealth()>0)return;
        var id=v.getUUID();var d=deaths.remove(id);
        if(d==null||d.tick()!=now()||confirmed.size()>=CAP||!confirmed.add(id))return;
        if(d.hit()==null)session.unattributedDeath(d.finalElimination());
        else session.kill(d.hit().owner(),d.hit().weapon(),d.finalElimination());
    }
    static void revive(MinecraftServer s,UUID id){if(server==s){confirmed.remove(id);deaths.remove(id);lethal.remove(id);}}
    static void abandon(UUID id){deaths.remove(id);lethal.remove(id);}
    static void victory(MinecraftServer s,MatchMetrics.Outcome outcome,Set<UUID> winners){
        if(active(s)&&scheduled==null){
            var confirmedWinners=new HashSet<>(winners);
            for(UUID id:BattleManager.statsRosterIds())if(s.getPlayerList().getPlayer(id)==null&&!BattleManager.cupidReserved(id)&&!BattleManager.isEliminated(id)){session.forfeit(id);confirmedWinners.remove(id);}
            scheduled=new Finish(outcome,Set.copyOf(confirmedWinners));
        }
    }
    /** Runs at existing start-of-tick boundary. Only pending records, never player/world scans. */
    static void boundary(MinecraftServer s){
        if(session==null||server!=s)return;
        if(!PvpBattleConfig.STATS_ENABLED.get()){clear();return;}
        verifyBossDeaths();
        if(scheduled!=null){flush();return;}
        if(!deaths.isEmpty())deaths.clear();if(!lethal.isEmpty())lethal.clear();if(!bossLethal.isEmpty())bossLethal.clear();
    }
    static void end(MinecraftServer s){if(session!=null&&server==s){if(PvpBattleConfig.STATS_ENABLED.get()){verifyBossDeaths();if(scheduled==null)scheduled=new Finish(MatchMetrics.Outcome.ABORTED,Set.of());flush();}else clear();}}
    static void shutdown(MinecraftServer s){end(s);} // same process/instance writer survives LAN world switches
    private static void flush(){
        try{
            if(store==null){
                store=new MatchMetricsStore(directory(),PvpBattleConfig.STATS_RETAIN.get());
                // JVM shutdown only, never the Minecraft server/main thread. One writer per instance process.
                Runtime.getRuntime().addShutdownHook(new Thread(()->{
                    var current=store;if(current==null)return;current.close();
                    try{if(!current.awaitClosed(1500,java.util.concurrent.TimeUnit.MILLISECONDS))LogUtils.getLogger().warn("Aurelia match statistics final drain exceeded 1.5 seconds");}
                    catch(InterruptedException ex){Thread.currentThread().interrupt();}
                },"Aurelia-statistics-shutdown"));
            }
            var snapshot=session.finish(System.currentTimeMillis(),scheduled.outcome(),scheduled.winners());
            if(store.submit(snapshot))snapshotsQueued++;else LogUtils.getLogger().warn("Aurelia match statistics queue full; skipped one snapshot; gameplay continues");
        }catch(RuntimeException|LinkageError ex){LogUtils.getLogger().warn("Aurelia match statistics failed safely: {}",ex.toString());}
        finally{clear();}
    }
    public static void fail(Throwable ex){LogUtils.getLogger().warn("Aurelia statistics collection stopped safely: {}",ex.toString());clear();}
    static int status(net.minecraft.commands.CommandSourceStack command){
        var st=store==null?null:store.status();
        String state=st==null?"无已写入的数据（仅本进程状态）":"成功保存="+st.written()+"，待写="+st.pending()+"，失败="+st.failures()+"，CSV失败="+st.csvFailures()+"，队列拒绝="+st.rejected();
        command.sendSuccess(()->net.minecraft.network.chat.Component.literal("赛事统计 "+(PvpBattleConfig.STATS_ENABLED.get()?"已启用":"关闭")+"；"+state+"；目录 aurelia-match-stats（单局JSON/汇总CSV）。"),false);
        return 1;
    }
    private static void clear(){session=null;server=null;scheduled=null;lethal.clear();deaths.clear();confirmed.clear();bossInstances.clear();bossLethal.clear();bossPending.clear();}
}

