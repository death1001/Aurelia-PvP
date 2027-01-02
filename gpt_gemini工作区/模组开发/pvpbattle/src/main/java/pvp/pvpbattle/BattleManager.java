package pvp.pvpbattle;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

public final class BattleManager {
    public static final int MODE_IDLE = 0;
    public static final int MODE_GRACE = 1;
    public static final int MODE_WAITING = 2;
    public static final int MODE_SHRINKING = 3;
    public static final int MODE_VICTORY = 4;
    public static final int MODE_FINAL_CLOSED = 5;

    // Raid is an overlay: circle phase, damage and timer keep advancing.
    private static RaidRound raid;
    private static boolean crowning;
    private static java.util.function.BiConsumer<MinecraftServer,Integer> onVerdict;
    private static java.util.function.Consumer<ServerPlayer> releaseKing;
    private static java.util.function.Predicate<ServerPlayer> equippedKing;

    static boolean statsRoster(UUID id){return id!=null&&SCROLL_ROSTER.containsKey(id);}
    static Set<UUID> statsRosterIds(){return Set.copyOf(SCROLL_ROSTER.keySet());}
    static boolean statsVictim(ServerPlayer p){
        if(!bossKillActive()||p==null||!inCombatArea(p)||p.isCreative()||p.isSpectator()||p.isRemoved())return false;
        UUID id=p.getUUID();return SCROLL_ROSTER.containsKey(id)&&!ELIMINATED.contains(id)&&!PENDING_SAFE_RESPAWN.contains(id)&&teamKeyOf(p).equals(SCROLL_ROSTER.get(id));
    }
    static boolean statsActor(ServerPlayer p){return statsVictim(p)&&p.isAlive();}
    static boolean statsOpponents(ServerPlayer a,ServerPlayer b){
        if(a==b||a.level()!=b.level()||a.isAlliedTo(b)||b.isAlliedTo(a)||Judgment.split(a.getUUID(),b.getUUID()))return false;
        return raid!=null?raid.relation(a.getUUID(),b.getUUID())==-1:!Objects.equals(SCROLL_ROSTER.get(a.getUUID()),SCROLL_ROSTER.get(b.getUUID()));
    }
    static boolean statsFinalDeath(ServerPlayer p){return SNAP_FORCED.contains(p.getUUID())||Cupid.forcedFinal(p.getUUID())||(!isRespawnAllowed()&&!Cupid.revivableEcho(p.getUUID()));}
    private static Set<UUID> statsTeamWinners(String team){
        if(team==null)return Set.of();var result=new HashSet<UUID>();SCROLL_ROSTER.forEach((id,k)->{if(team.equals(k))result.add(id);});return result;
    }
    static boolean recapParticipant(ServerPlayer p){
        return bossKillActive() && p.serverLevel()==p.server.overworld() && SCROLL_ROSTER.containsKey(p.getUUID())
            && !ELIMINATED.contains(p.getUUID()) && !p.isSpectator() && !p.isCreative();
    }
    static String recapCause(ServerPlayer p){
        var k=Judgment.executionKing(p);if(k!=null)return "王权决斗超时处决 · "+k.getGameProfile().getName();
        if(SNAP_FORCED.contains(p.getUUID()))return "无限手套 · 响指";
        if(p.getUUID().equals(Cupid.resolving))return "丘比特 · 同生共死";
        return null;
    }
    static boolean bossKillActive(){return livePhase()||mode==MODE_FINAL_CLOSED;}
    static boolean bossAnnouncementActive(){return bossKillActive()||mode==MODE_VICTORY;}
    static boolean bossAudience(ServerPlayer p){
        UUID id=p.getUUID();return p.serverLevel()==p.server.overworld() &&
            (SCROLL_ROSTER.containsKey(id)||p.isSpectator()&&(inCombatArea(p)||START_PRESENT.contains(id)||ELIMINATED.contains(id)));
    }
    static BossAnnounce.Credit bossCredit(MinecraftServer s,UUID id){
        if(id==null)return null;String team=SCROLL_ROSTER.get(id);if(team==null)return null;
        if(raid!=null){int side=raid.side(id);return side==1?new BossAnnounce.Credit("蚀日君王",0xFF5555):side==2?new BossAnnounce.Credit("讨伐军",0x55BFFF):null;}
        return switch(team){
            case "t1"->new BossAnnounce.Credit("赤焰小队",0xFF5555);
            case "t2"->new BossAnnounce.Credit("苍蓝小队",0x55BFFF);
            case "t3"->new BossAnnounce.Credit("翠影小队",0x55FF88);
            case "t4"->new BossAnnounce.Credit("星辉小队",0xDCA4FF);
            default->{var p=s.getPlayerList().getPlayer(id);String name=p!=null?p.getName().getString():KNOWN_NAMES.get(id);
                yield team.equals("solo:"+id)&&name!=null?new BossAnnounce.Credit("自由人 · "+name,0xFFE08C):null;}
        };
    }
    static boolean cupidWindow(){return raid==null&&(livePhase()||mode==MODE_FINAL_CLOSED);}
    static boolean cupidCanAct(ServerPlayer p){return cupidWindow()&&inCombatArea(p)&&scrollView(p).actor()&&!p.isSleeping()&&!p.isPassenger();}
    static boolean airWindow(){return !raidActive() && (mode==MODE_GRACE || mode==MODE_WAITING || mode==MODE_SHRINKING) && phase<maxPhases;}
    static boolean airSafe(BlockPos p){double x=p.getX()+.5,z=p.getZ()+.5; return airWindow() && ArenaBounds.inset(p.getX(),p.getZ(),8) && !ArenaBounds.insideCathedral(x,z) && scrollCircleSafe(x,z,12) && (mode==MODE_GRACE || nextR<=0 || ScrollRules.inCircle(x,z,nextX,nextZ,nextR,12));}
    public static long raidRoundId() { return scrollRound; }
    static boolean raidSettled() { return raid!=null && mode==MODE_VICTORY; }
    public static boolean raidActive() { return raid!=null; }
    public static int raidRelation(UUID a, UUID b) { return raid==null ? 0 : raid.relation(a,b); }
    public static boolean judgmentSplit(UUID a,UUID b){return Judgment.split(a,b);}
    public static float[] judgmentOutsideVitals(ServerPlayer king,UUID viewer){return Judgment.outsideVitals(king,viewer);}
    public static float judgmentHealth(ServerPlayer victim,float requested){return Judgment.protectHealth(victim,requested);}
    public static boolean judgmentDamage(ServerPlayer victim,net.minecraft.world.damagesource.DamageSource source,float lost){return Judgment.actualDamage(victim,source,lost,raid);}
    public static long judgmentWarning(ServerPlayer king){return Judgment.warningEnd(king,raid);}
    static boolean judgmentAudience(UUID id,RaidRound r){return r!=null&&(r.side(id)!=0||START_PRESENT.contains(id)||ELIMINATED.contains(id));}
    static void judgmentForfeit(MinecraftServer s,UUID id){
        if(!ELIMINATED.add(id))return;PENDING_SAFE_RESPAWN.remove(id);SCROLL_DEATHS.remove(id);BattleScrolls.invalidate(id);
        FollowerCleanup.onPlayerEliminated(s,id);var p=s.getPlayerList().getPlayer(id);if(p!=null&&p.isAlive())enforceRaid(p);
        SpectateManager.onTargetInvalidated(s,id,KNOWN_NAMES.getOrDefault(id,id.toString()));scheduleSyncNextTick();
    }
    public static boolean raidKing(ServerPlayer p,UUID token) {
        return raid!=null && mode!=MODE_VICTORY && raid.token().equals(token)
            && raid.king().equals(p.getUUID()) && !ELIMINATED.contains(p.getUUID());
    }
    public static String crownError(ServerPlayer p,int minHunters) {
        if (!p.server.isSameThread() || raid!=null || crowning) return "本局已有君王或正在加冕";
        if (!livePhase() || mode==MODE_GRACE || isRespawnAllowed() || phase>=maxPhases)
            return "仅在复活关闭后、最终圈前可加冕";
        if (!canCast(p) || !scrollCircleSafe(p.getX(),p.getZ(),.5)) return "请在安全区内加冕";
        int others=0;
        for (ServerPlayer q:p.server.getPlayerList().getPlayers())
            if(q!=p && q.serverLevel()==p.server.overworld() && scrollView(q).actor()) others++;
        return others<Math.max(1,minHunters) ? "至少需要 "+Math.max(1,minHunters)+" 名其他在线幸存者" : null;
    }

    public static String crown(ServerPlayer p,int minHunters,java.util.function.BiFunction<UUID,Integer,String> equip,
                              java.util.function.Predicate<ServerPlayer> equipped,
                              java.util.function.Consumer<ServerPlayer> release) {
        return crown(p,minHunters,equip,equipped,release,null);
    }
    public static String crown(ServerPlayer p,int minHunters,java.util.function.BiFunction<UUID,Integer,String> equip,
                              java.util.function.Predicate<ServerPlayer> equipped,
                              java.util.function.Consumer<ServerPlayer> release,
                              java.util.function.BiConsumer<MinecraftServer,Integer> verdict) {
        String error=crownError(p,minHunters);
        if(error!=null) return error;
        MinecraftServer server=p.server;
        Map<UUID,String> roster=new LinkedHashMap<>();
        for(ServerPlayer q:server.getPlayerList().getPlayers())
            if(q.serverLevel()==server.overworld() && scrollView(q).actor())
                roster.put(q.getUUID(),teamKeyOf(q));
        for(UUID id:DISCONNECTED_AT.keySet())
            if(!ELIMINATED.contains(id) && SCROLL_ROSTER.containsKey(id) && !expired(id,server))
                roster.putIfAbsent(id,SCROLL_ROSTER.get(id));
        if(!roster.containsKey(p.getUUID())) return "未登记参赛者";
        RaidRound next=new RaidRound(UUID.randomUUID(),p.getUUID(),roster);
        crowning=true;
        try {
            error=equip.apply(next.token(),roster.size()-1);
            if(error!=null) return error;
            onVerdict=verdict;
            releaseKing=release;
            equippedKing=equipped;
            raid=next;
            MatchStats.transformation(p,"eclipseking:king");
            Cupid.disable(server);
            AirDrops.stop(server);
            Judgment.startClock(next,server);
            CHECK_LATE.clear();
            SCROLL_DEATHS.clear();
            server.getPlayerList().getPlayers().forEach(BattleManager::clearReturnStamps);
            ELIMINATED.addAll(PENDING_SAFE_RESPAWN);
            PENDING_SAFE_RESPAWN.clear(); RETRY_LANDING.clear();
            SCROLL_ROSTER.clear();
            BattleScrolls.reset();
            for(UUID id:roster.keySet()) {
                int side=next.side(id);
                SCROLL_ROSTER.put(id,"t"+side);
                KNOWN_TEAM_IDX.put(id,side);
                if(DISCONNECTED_AT.containsKey(id)) {
                    DISCONNECTED_TEAM.put(id,"t"+side);
                    String name=INITIAL_MATCH_NAMES.get(id);
                    if(name!=null) LobbyTeamManager.setScoreboardTeamOffline(server,name,side);
                }
            }
            for(ServerPlayer q:server.getPlayerList().getPlayers()) {
                enforceRaid(q);
                if(judgmentAudience(q.getUUID(),next))sendTitle(q,"§4终局降临 · 复活已禁用","§6蚀日君王 · "+p.getScoreboardName()+" §f全场永久淘汰 · 60秒无受伤触发王权裁决");
                if(judgmentAudience(q.getUUID(),next))q.sendSystemMessage(Component.literal("§6[蚀日讨伐] §c赤焰席为君王 §f"+p.getScoreboardName()
                    +" §b苍蓝席为讨伐军。禁止友伤、换队与复活，缩圈继续。"));
            }
            syncAll(server);
            return null;
        } finally { crowning=false; }
    }

    private static boolean expired(UUID id,MinecraftServer s) {
        Long since=DISCONNECTED_AT.get(id);
        return since!=null && RaidRound.expired(s.overworld().getGameTime(),since,PvpBattleConfig.DISCONNECT_GRACE_SECONDS.get());
    }

    private static void enforceRaid(ServerPlayer p) {
        UUID id=p.getUUID();
        int side=raid.side(id);
        if(side==0 && p.serverLevel()!=p.server.overworld() && !START_PRESENT.contains(id) && !ELIMINATED.contains(id))return;
        if(side==0 || ELIMINATED.contains(id)) {
            if(!p.isCreative() && p.isAlive() && !p.isSpectator()) {
                p.setGameMode(GameType.SPECTATOR);
                SpectateManager.onEliminatedEnterSpectator(p);
            }
            return;
        }
        var team=p.server.getScoreboard().getPlayersTeam(p.getScoreboardName());
        String tag="al_t"+side;
        boolean conflict=false;
        for(int i=1;i<=4;i++) if(i!=side && p.getTags().contains("al_t"+i)) conflict=true;
        if(conflict || !p.getTags().contains(tag) || team==null || !team.getName().equals(tag))
            LobbyTeamManager.setTeamTagAndScoreboard(p.server,p,side);
    }

    private static void finishRaid(MinecraftServer s) {
        Judgment.abort(s);
        if(raid==null) return;
        ServerPlayer king=s.getPlayerList().getPlayer(raid.king());
        if(king!=null && releaseKing!=null) releaseKing.accept(king);
        onVerdict=null;
        raid=null;
        releaseKing=null;
        equippedKing=null;
        crowning=false;
    }

    private static void tickRaid(MinecraftServer s) {
        if(raid==null || mode==MODE_VICTORY || mode==MODE_IDLE) return;
        checkDisconnectTimeouts(s);
        Set<UUID> alive=new HashSet<>(DISCONNECTED_AT.keySet());
        for(ServerPlayer q:s.getPlayerList().getPlayers()) {
            UUID id=q.getUUID();
            if(raid.side(id)!=0 && (!q.isAlive() || q.isSpectator() || q.isCreative() ||
                q.serverLevel()!=s.overworld() || (id.equals(raid.king()) && !equippedKing.test(q))))
                ELIMINATED.add(id);
            enforceRaid(q);
            if(raid.side(id)!=0 && !q.isRemoved()) alive.add(id);
        }
        Judgment.tick(s,raid);
        alive.removeAll(ELIMINATED);
        RaidRound.Result result=raid.result(alive::contains);
        if(result==RaidRound.Result.LIVE) return;
        String winner=switch(result) {
            case KING -> "§6蚀日君王 · "+KNOWN_NAMES.getOrDefault(raid.king(),"君王");
            case HUNTERS -> "§b讨伐军";
            default -> "§7君王与讨伐军同归于尽（平局）";
        };
        Judgment.abort(s);
        if(result==RaidRound.Result.KING)MatchStats.victory(s,MatchMetrics.Outcome.KING,Set.of(raid.king()));
        else if(result==RaidRound.Result.HUNTERS){var winners=new HashSet<>(raid.original().keySet());winners.remove(raid.king());MatchStats.victory(s,MatchMetrics.Outcome.HUNTERS,winners);}
        else MatchStats.victory(s,MatchMetrics.Outcome.DRAW,Set.of());
        declareWinner(s,winner);
        if(onVerdict!=null) onVerdict.accept(s,result==RaidRound.Result.KING?1:result==RaidRound.Result.HUNTERS?2:0);
        onVerdict=null;
        ServerPlayer king=s.getPlayerList().getPlayer(raid.king());
        if(king!=null) releaseKing.accept(king);
        releaseKing=null;
    }

    private static int mode = MODE_IDLE;
    private static int phase = 0; // 0 = 发育期, 1..5 = 第 1~5 圈
    private static int maxPhases = 5;
    private static int ticksRemaining = 0;
    private static int phaseTotalTicks = 1;

    private static double curX = ArenaBounds.INITIAL_CENTER_X;
    private static double curZ = ArenaBounds.INITIAL_CENTER_Z;
    private static double curR = ArenaBounds.INITIAL_RADIUS;

    private static double startX = ArenaBounds.INITIAL_CENTER_X;
    private static double startZ = ArenaBounds.INITIAL_CENTER_Z;
    private static double startR = ArenaBounds.INITIAL_RADIUS;

    private static double nextX = ArenaBounds.INITIAL_CENTER_X;
    private static double nextZ = ArenaBounds.INITIAL_CENTER_Z;
    private static double nextR = ArenaBounds.INITIAL_RADIUS;

    private static double currentDps = 0.0D;
    private static boolean multiTeamMatch = false;
    private static boolean respawnCutoffAnnounced = false;
    private static Boolean savedKeepInventory = null;
    private static String winnerDisplay = "";
    private static Set<UUID> cupidWinners=Set.of();
    private static ArenaBounds.MatchAnchor matchAnchor = null;

    private static final Set<UUID> ELIMINATED = new HashSet<>();
    private static final Set<UUID> PENDING_SAFE_RESPAWN = new HashSet<>();
    private static final Set<UUID> RETRY_LANDING = new HashSet<>();
    private static final Map<UUID, Vec3> DEATH_POS = new HashMap<>();
    private static final Map<UUID, Integer> KILLS = new HashMap<>();
    private static final Map<UUID, String> KNOWN_NAMES = new HashMap<>();
    private static final Map<UUID, Integer> KNOWN_TEAM_IDX = new HashMap<>();
    private static final Map<UUID, Integer> INITIAL_MATCH_TEAMS = new HashMap<>();
    private static final Map<UUID, String> INITIAL_MATCH_NAMES = new HashMap<>();
    private static final Map<UUID, Integer> PENDING_TEAM_RESTORE = new HashMap<>();
    // Final closure charges its normal pulses against disconnected, registered ordinary participants.
    private static final Map<UUID,Float> AWAY_HP=new HashMap<>(), AWAY_STORM=new HashMap<>();
    private static boolean stormBatch;
    private static final Map<UUID, Long> DISCONNECTED_AT = new HashMap<>();
    private static final Map<UUID, String> DISCONNECTED_TEAM = new HashMap<>();
    private static boolean dirtySync = false;
    private static int tickCounter = 0;

    private static final Map<UUID,String> SCROLL_ROSTER = new HashMap<>();
    // A reconnect keeps the match slot. A true late join is admitted only after Alba stamps its
    // player score for the active round; an ordinary spectator or manual mode switch is not a slot.
    private static final Set<UUID> START_PRESENT = new HashSet<>();
    private static final Set<UUID> CHECK_LATE = new HashSet<>();
    private static Integer albaRoundAtStart;
    private static final Map<UUID,ScrollDeath> SCROLL_DEATHS = new HashMap<>();
    private record ScrollDeath(long number, GameType mode) {}
    private static long scrollRound, scrollDeathNumber;
    private BattleManager() {}

    // Narrow API for the optional gauntlet. 0 = unrestricted ordinary world, negative = protected
    // roster state, positive = this live round epoch. Never infer participation from spectator alone.
    private static long snappedRound = Long.MIN_VALUE;
    private static boolean snapBatch;
    private static final Set<UUID> SNAP_FORCED = new HashSet<>();
    private static final Set<UUID> SNAP_WORLD_RESPAWN = new HashSet<>();
    static long gauntletScope(ServerPlayer p) {
        if (!isRunning() || !SCROLL_ROSTER.containsKey(p.getUUID())) return 0L;
        if (mode==MODE_VICTORY || Judgment.participant(p.getUUID()) || !scrollView(p).actor()) return -1L;
        return scrollRound;
    }
    static boolean claimGauntlet(ServerPlayer p) {
        long epoch=gauntletScope(p);
        if (!p.server.isSameThread() || epoch<=0 || snappedRound==epoch) return false;
        snappedRound=epoch;
        return true;
    }
    static void resolveGauntlet(boolean match,java.util.List<ServerPlayer> victims) {
        if (victims.isEmpty())return;
        MinecraftServer s=victims.get(0).server;
        if(!s.isSameThread())throw new IllegalStateException("snap must run on the server thread");
        snapBatch=match;
        var origin=victims.get(0).serverLevel();
        long scope=match?scrollRound:0;
        GameRules.BooleanValue keepRule = s.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        boolean prevKeep = keepRule.get();
        if (match && prevKeep) {
            keepRule.set(false, s);
        }
        try {
            for(var v:victims) {
                // A third-party death listener may move another player during this synchronous batch.
                if(v.serverLevel()!=origin || !v.isAlive() || v.isSpectator() || v.isRemoved() || v.hasDisconnected()
                        || v.connection==null || !v.connection.isAcceptingMessages() || gauntletScope(v)!=scope)continue;
                if(match)SNAP_FORCED.add(v.getUUID());
                else if(isRunning())SNAP_WORLD_RESPAWN.add(v.getUUID());
                v.kill(); // Vanilla generic_kill: normal death/drop screen; consumes no totem.
                if(v.isAlive())SNAP_WORLD_RESPAWN.remove(v.getUUID()); // another integration vetoed the death
            }
        } finally {
            if (match && prevKeep) {
                keepRule.set(isRunning() ? isKeepInventoryActive() : prevKeep, s);
            }
            snapBatch=false;
            SNAP_FORCED.clear();
            if(match){checkVictory(s);syncAll(s);}
        }
    }

    static UUID judgmentRound(){return raid==null||mode==MODE_IDLE||mode==MODE_VICTORY?null:raid.token();}
    static long scrollRound() { return scrollRound; }
    private static boolean livePhase() {
        return mode==MODE_GRACE || mode==MODE_WAITING || mode==MODE_SHRINKING;
    }
    static ScrollRules.View scrollView(ServerPlayer p) {
        UUID id=p.getUUID();
        String team=teamKeyOf(p);
        GameType gm=p.gameMode.getGameModeForPlayer();
        ScrollDeath death=SCROLL_DEATHS.get(id);
        return new ScrollRules.View(id,team,team.equals(SCROLL_ROSTER.get(id)),p.isAlive() && !p.isRemoved(),
            p.isSpectator(),gm==GameType.SURVIVAL || gm==GameType.ADVENTURE,ELIMINATED.contains(id),
            PENDING_SAFE_RESPAWN.contains(id),death==null ? 0 : death.number);
    }
    private static Integer albaScore(MinecraftServer server,String holder) {
        var board=server.getScoreboard();
        var objective=board.getObjective("alba");
        if (objective==null || !board.hasPlayerScore(holder,objective)) return null;
        return board.getOrCreatePlayerScore(holder,objective).getScore();
    }
    static void noteScrollLogin(ServerPlayer p) {
        UUID id = p.getUUID();
        if (!PENDING_SAFE_RESPAWN.contains(id)) clearReturnStamps(p);
        if (raid!=null && expired(id,p.server)) ELIMINATED.add(id);
        Judgment.recoverLogin(p);
        Integer pendingRestore = PENDING_TEAM_RESTORE.remove(id);
        if (pendingRestore != null && !START_PRESENT.contains(id) && p.server != null) {
            LobbyTeamManager.setTeamTagAndScoreboard(p.server, p, pendingRestore);
        }
        if(raid!=null) {
            if(expired(id,p.server)) ELIMINATED.add(id);
            DISCONNECTED_AT.remove(id);
            String saved=DISCONNECTED_TEAM.remove(id);
            if(saved!=null && !ELIMINATED.contains(id)) syncAlbaRoundAndTeamOnReconnect(p,saved);
            enforceRaid(p);
            if (saved != null && raid.side(id) != 0 && !ELIMINATED.contains(id)) ensureCompasses(p);
            rememberPlayer(p);
            return;
        }
        if(expired(id,p.server)&&!isRespawnAllowed()&&ELIMINATED.add(id)){
            MatchStats.forfeit(p.server,id);FollowerCleanup.onPlayerEliminated(p.server,id);Cupid.died(id,true);
        }
        Float owed=AWAY_STORM.remove(id);AWAY_HP.remove(id);
        boolean wasDisconnected = DISCONNECTED_AT.remove(id) != null;
        String savedTeamKey = DISCONNECTED_TEAM.remove(id);
        if (mode != MODE_IDLE) {
            if (wasDisconnected && savedTeamKey != null && !ELIMINATED.contains(id)) {
                // 防止 AlbaHall tick 误将断线重连玩家识别为迟到者并清空其小队
                syncAlbaRoundAndTeamOnReconnect(p, savedTeamKey);
                if(mode==MODE_FINAL_CLOSED&&owed!=null&&owed>0){
                    p.hurt(p.damageSources().fellOutOfWorld(),owed);
                }
                if (isPlayerAliveInMatch(p)) ensureCompasses(p);
                if (p.server != null) {
                    for (ServerPlayer sp : p.server.getPlayerList().getPlayers()) {
                        sp.sendSystemMessage(Component.literal("§a[断线重连] §f" + p.getName().getString() + " §7已重连回到战局！"));
                    }
                }
            } else if (ELIMINATED.contains(id)) {
                if (!p.isSpectator()) {
                    p.setGameMode(GameType.SPECTATOR);
                    p.sendSystemMessage(Component.literal("§7你已在本局中被淘汰，当前已进入旁观模式。"));
                }
                SpectateManager.onEliminatedEnterSpectator(p);
            }
            rememberPlayer(p);
            if (p.server != null) {
                FtbTeamSync.clearOpposingRelations(p.server, buildRosterTeamMap(p.server));
            }
        }
        if (livePhase() && albaRoundAtStart!=null && !START_PRESENT.contains(id)
            && !SCROLL_ROSTER.containsKey(id) && !p.isSpectator()) CHECK_LATE.add(id);
    }

    static void onPlayerLogout(ServerPlayer sp) {
        if (sp == null || sp.server == null) return;
        SpectateManager.onPlayerLogout(sp);
        UUID id = sp.getUUID();
        int graceSec = PvpBattleConfig.DISCONNECT_GRACE_SECONDS.get();
        if(raid!=null && raid.side(id)!=0 && graceSec<=0) ELIMINATED.add(id);
        if(bossKillActive()&&SCROLL_ROSTER.containsKey(id)&&graceSec<=0&&!isRespawnAllowed()&&ELIMINATED.add(id)){
            MatchStats.forfeit(sp.server,id);FollowerCleanup.onPlayerEliminated(sp.server,id);Cupid.died(id,true);
        }
        if ((livePhase() || mode==MODE_FINAL_CLOSED) && graceSec > 0 && !sp.isSpectator() && !ELIMINATED.contains(id)
                && SCROLL_ROSTER.containsKey(id)) {
            rememberPlayer(sp);
            if(raid==null){AWAY_HP.put(id,sp.getHealth()+sp.getAbsorptionAmount());AWAY_STORM.remove(id);}
            DISCONNECTED_AT.put(id, sp.server.overworld().getGameTime());
            DISCONNECTED_TEAM.put(id, teamKeyOf(sp));
            for (ServerPlayer other : sp.server.getPlayerList().getPlayers()) {
                if (other != sp) {
                    other.sendSystemMessage(Component.literal(
                        "§e[断线保护] §f" + sp.getName().getString() + " §7已断线，保留小队席位 §e" + graceSec + "s§7（超时将自动淘汰）。"
                    ));
                }
            }
        }
        if (isRunning()) {
            scheduleSyncNextTick();
        }
    }

    private static void syncAlbaRoundAndTeamOnReconnect(ServerPlayer p, String savedTeamKey) {
        MinecraftServer server = p.server;
        if (server == null) return;
        if (albaRoundAtStart != null) {
            var board = server.getScoreboard();
            var obj = board.getObjective("alba");
            if (obj != null) {
                board.getOrCreatePlayerScore(p.getScoreboardName(), obj).setScore(albaRoundAtStart);
            }
        }
        if (savedTeamKey != null && savedTeamKey.startsWith("t") && savedTeamKey.length() == 2) {
            String tag = "al_" + savedTeamKey;
            if (!p.getTags().contains(tag)) {
                p.addTag(tag);
            }
            runSilent(server, "team join " + tag + " " + p.getScoreboardName());
        }
    }

    private static Map<UUID, String> buildRosterTeamMap(MinecraftServer server) {
        Map<UUID, String> map = new HashMap<>(SCROLL_ROSTER);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.isSpectator()) {
                map.put(sp.getUUID(), teamKeyOf(sp));
            }
        }
        return map;
    }

    private static void checkDisconnectTimeouts(MinecraftServer server) {
        if (DISCONNECTED_AT.isEmpty()) return;
        long now = server.overworld().getGameTime();
        long graceTicks = PvpBattleConfig.DISCONNECT_GRACE_SECONDS.get() * 20L;
        Iterator<Map.Entry<UUID, Long>> it = DISCONNECTED_AT.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> en = it.next();
            UUID uid = en.getKey();
            if (server.getPlayerList().getPlayer(uid) != null) {
                it.remove();
                DISCONNECTED_TEAM.remove(uid);AWAY_HP.remove(uid);AWAY_STORM.remove(uid);
                continue;
            }
            if (now - en.getValue() >= graceTicks) {
                if(!isRespawnAllowed())MatchStats.forfeit(server,uid);
                it.remove();
                DISCONNECTED_TEAM.remove(uid);AWAY_HP.remove(uid);AWAY_STORM.remove(uid);
                String name = KNOWN_NAMES.getOrDefault(uid, uid.toString().substring(0, 6));
                if (!isRespawnAllowed()) {
                    ELIMINATED.add(uid);
                    Cupid.died(uid,true);
                    PENDING_SAFE_RESPAWN.remove(uid);
                    FollowerCleanup.onPlayerEliminated(server, uid);
                    for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                        sp.sendSystemMessage(Component.literal("§c[淘汰] §f" + name + " §7因断线超时已被淘汰！"));
                    }
                } else {
                    for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                        sp.sendSystemMessage(Component.literal("§7[断线超时] §f" + name + " §7断线保护已结束（前 " + (PvpBattleConfig.RESPAWN_CUTOFF_PHASE.get() - 1) + " 圈重连仍可继续参赛）。"));
                    }
                }
            }
        }
    }

    static void scheduleSyncNextTick() {
        dirtySync = true;
    }

    private static void rememberPlayer(ServerPlayer sp) {
        KNOWN_NAMES.put(sp.getUUID(), sp.getName().getString());
        KNOWN_TEAM_IDX.put(sp.getUUID(), teamIndexOf(sp));
    }

    static int teamIndexOf(ServerPlayer p) {
        if (p.getTags().contains("al_t1")) return 1;
        if (p.getTags().contains("al_t2")) return 2;
        if (p.getTags().contains("al_t3")) return 3;
        if (p.getTags().contains("al_t4")) return 4;
        if (p.server != null) {
            var pt = p.server.getScoreboard().getPlayersTeam(p.getScoreboardName());
            if (pt != null) {
                switch (pt.getName()) {
                    case "al_t1" -> { return 1; }
                    case "al_t2" -> { return 2; }
                    case "al_t3" -> { return 3; }
                    case "al_t4" -> { return 4; }
                }
            }
        }
        return 0;
    }

    static boolean canCastSwap(ServerPlayer p) {
        if(raid!=null) return false;
        if (p == null || !p.isAlive() || p.isRemoved() || p.isSpectator() || p.isSleeping() || p.isPassenger()) {
            return false;
        }
        if (!isRunning()) {
            if (p.server != null) {
                Integer albaState = albaScore(p.server, "#state");
                if (albaState != null && (albaState == 1 || albaState == 2)) {
                    return false;
                }
            }
            return true;
        }
        return (livePhase() || mode == MODE_FINAL_CLOSED) && inCombatArea(p) && scrollView(p).actor();
    }

    static boolean isValidSwapTarget(ServerPlayer caster, ServerPlayer target) {
        if (caster == null || target == null || target == caster) return false;
        if (caster.level() != target.level()) return false;
        if (!target.isAlive() || target.isRemoved() || target.isSpectator() || target.isSleeping()) return false;
        if (!isRunning()) {
            return true;
        }
        return inCombatArea(target) && scrollView(target).actor();
    }

    private static int parseTeamIdxKey(String key) {
        if (key == null) return 0;
        return switch (key) {
            case "t1" -> 1;
            case "t2" -> 2;
            case "t3" -> 3;
            case "t4" -> 4;
            default -> 0;
        };
    }

    static boolean canJoinTeamBySwap(MinecraftServer server, int targetTeamIdx, ServerPlayer incoming) {
        if (server == null || targetTeamIdx < 1 || targetTeamIdx > 4) return true;
        int cap = Math.max(1, PvpBattleConfig.MAX_PLAYERS_PER_TEAM.get());
        if (!isRunning()) {
            Set<String> roster = LobbyTeamManager.collectRosterNames(server, targetTeamIdx);
            if (incoming != null) {
                roster.remove(incoming.getScoreboardName());
            }
            return roster.size() < cap;
        }
        Set<UUID> members = new HashSet<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isSpectator() || ELIMINATED.contains(sp.getUUID())) continue;
            if (teamIndexOf(sp) == targetTeamIdx) {
                members.add(sp.getUUID());
            }
        }
        for (Map.Entry<UUID, String> en : DISCONNECTED_TEAM.entrySet()) {
            if (!ELIMINATED.contains(en.getKey()) && parseTeamIdxKey(en.getValue()) == targetTeamIdx) {
                members.add(en.getKey());
            }
        }
        if (incoming != null) {
            members.remove(incoming.getUUID());
        }
        return members.size() < cap;
    }

    static int pickBestTeamForNewPair(MinecraftServer server, int excludeTeamIdx) {
        int[] counts = new int[5];
        if (!isRunning()) {
            for (int i = 1; i <= 4; i++) {
                counts[i] = LobbyTeamManager.collectRosterNames(server, i).size();
            }
        } else {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (sp.isSpectator() || ELIMINATED.contains(sp.getUUID())) continue;
                int idx = teamIndexOf(sp);
                if (idx >= 1 && idx <= 4) counts[idx]++;
            }
            for (Map.Entry<UUID, String> en : DISCONNECTED_TEAM.entrySet()) {
                if (!ELIMINATED.contains(en.getKey())) {
                    int idx = parseTeamIdxKey(en.getValue());
                    if (idx >= 1 && idx <= 4) counts[idx]++;
                }
            }
            for (Map.Entry<UUID, String> en : SCROLL_ROSTER.entrySet()) {
                if (ELIMINATED.contains(en.getKey()) && SCROLL_DEATHS.containsKey(en.getKey())) {
                    int idx = parseTeamIdxKey(en.getValue());
                    if (idx >= 1 && idx <= 4) counts[idx]++;
                }
            }
        }
        for (int i = 1; i <= 4; i++) {
            if (counts[i] == 0 && i != excludeTeamIdx) return i;
        }
        for (int i = 1; i <= 4; i++) {
            if (counts[i] == 0) return i;
        }
        // All 4 teams are occupied; do not force a new pair into an existing hostile team.
        return 0;
    }

    static void applySwapTeamChanges(MinecraftServer server, Map<ServerPlayer, Integer> changes) {
        if (raid!=null || server == null || changes == null || changes.isEmpty()) return;
        for (Map.Entry<ServerPlayer, Integer> entry : changes.entrySet()) {
            ServerPlayer sp = entry.getKey();
            int newIdx = Math.max(0, Math.min(4, entry.getValue()));
            LobbyTeamManager.setTeamTagAndScoreboard(server, sp, newIdx);
            if (!isRunning()) {
                sp.removeTag("al_ready");
            }
            if (isRunning()) {
                UUID uid = sp.getUUID();
                if (SCROLL_ROSTER.containsKey(uid) || !sp.isSpectator()) {
                    SCROLL_ROSTER.put(uid, teamKeyOf(sp));
                }
                KNOWN_TEAM_IDX.put(uid, newIdx);
                BattleScrolls.invalidate(uid);
            }
        }
        if (isRunning()) {
            FtbTeamSync.clearOpposingRelations(server, buildRosterTeamMap(server));
            SpectateManager.revalidatePermissions(server);
            if (!multiTeamMatch) {
                Set<String> distinct = new HashSet<>();
                for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                    if (SCROLL_ROSTER.containsKey(sp.getUUID())&&!sp.isCreative()&&!sp.isSpectator() && !ELIMINATED.contains(sp.getUUID()) && sp.isAlive()) {
                        distinct.add(teamKeyOf(sp));
                    }
                }
                if (distinct.size() >= 2) {
                    multiTeamMatch = true;
                }
            }
            if (mode != MODE_VICTORY) {
                checkVictory(server);
            }
            syncAll(server);
        } else {
            for (ServerPlayer sp : changes.keySet()) {
                LobbyTeamManager.refreshAlbaHud(server, sp);
            }
        }
    }

    static String detectClassShort(ServerPlayer p) {
        Set<String> tags = p.getTags();
        if (tags.contains("pvp_class_warrior")) return "战";
        if (tags.contains("pvp_class_mage")) return "法";
        if (tags.contains("pvp_class_archer")) return "弓";
        if (tags.contains("pvp_class_support")) return "辅";
        return "";
    }

    static boolean isPlayerAliveInMatch(ServerPlayer sp) {
        return !sp.isSpectator() && !ELIMINATED.contains(sp.getUUID())
            && (sp.isAlive() || PENDING_SAFE_RESPAWN.contains(sp.getUUID()));
    }

    static boolean isEliminated(UUID id) {
        return ELIMINATED.contains(id);
    }

    static int killsOf(UUID id) {
        return KILLS.getOrDefault(id, 0);
    }
    private static void admitVerifiedLate(MinecraftServer server) {
        if (raid!=null || CHECK_LATE.isEmpty() || !livePhase() || albaRoundAtStart==null
            || !Objects.equals(2,albaScore(server,"#state")) || !albaRoundAtStart.equals(albaScore(server,"#round"))) return;
        boolean admitted = CHECK_LATE.removeIf(id -> {
            var p=server.getPlayerList().getPlayer(id);
            if (p==null || p.isSpectator()) return true;
            var gm=p.gameMode.getGameModeForPlayer();
            if (p.serverLevel()!=server.overworld() || !p.isAlive() || (gm!=GameType.ADVENTURE && gm!=GameType.SURVIVAL)
                || !albaRoundAtStart.equals(albaScore(server,p.getScoreboardName()))) return false;
            SCROLL_ROSTER.putIfAbsent(id,teamKeyOf(p));
            ensureMovementGear(p,false);
            MatchStats.admit(server,id);
            INITIAL_MATCH_TEAMS.putIfAbsent(id, teamIndexOf(p));
            INITIAL_MATCH_NAMES.putIfAbsent(id, p.getScoreboardName());
            return true;
        });
        if (admitted) {
            FtbTeamSync.clearOpposingRelations(server, buildRosterTeamMap(server));
        }
    }
    static boolean isRoundLive() { return livePhase(); }
    static boolean inCombatArea(ServerPlayer p) {
        return p.serverLevel()==p.server.overworld() && ArenaBounds.insideXZ(p.getBlockX(),p.getBlockZ())
            && !ArenaBounds.insideCathedral(p.getX(),p.getZ());
    }
    static boolean canCast(ServerPlayer p) {
        return livePhase() && inCombatArea(p) && scrollView(p).actor() && !p.isSleeping() && !p.isPassenger();
    }
    static boolean scrollCircleSafe(double x,double z,double clearance) {
        if (!livePhase() || !ScrollRules.inCircle(x,z,curX,curZ,curR,clearance)) return false;
        // Waiting is safe up to the current circle. While shrinking, prefer only land that remains
        // safe at the end; when the final target radius is zero, only today's live circle exists.
        return mode!=MODE_SHRINKING || nextR<=0 || ScrollRules.inCircle(x,z,nextX,nextZ,nextR,clearance);
    }
    static boolean reviveByScroll(ServerPlayer p,ScrollRules.Cell to) {
        UUID id=p.getUUID();
        ScrollDeath death=SCROLL_DEATHS.get(id);
        if (raid!=null || Cupid.lockedRevival(id)|| death==null || !livePhase() || isRespawnAllowed() || !ELIMINATED.contains(id)
            || PENDING_SAFE_RESPAWN.contains(id) || !p.isSpectator() || !p.isAlive()) return false;
        // setGameMode can be vetoed by another Forge mod. Keep elimination and the scroll on veto.
        if (!p.setGameMode(death.mode)) return false;
        if (p.gameMode.getGameModeForPlayer()!=death.mode) {
            // Another mode-changing integration redirected the request; never clear elimination.
            p.setGameMode(GameType.SPECTATOR);
            return false;
        }
        SpectateManager.clearSpectator(p);
        ScrollLanding.move(p,to);
        p.setHealth(p.getMaxHealth());
        ELIMINATED.remove(id);
        FollowerCleanup.onPlayerRevived(id);
        MatchStats.revive(p.server,id);
        PENDING_SAFE_RESPAWN.remove(id);
        DEATH_POS.remove(id);
        SCROLL_DEATHS.remove(id);
        // Never issue inventory, kit, class, XP, or ordinary-respawn protection here.
        return true;
    }

    public static boolean isRunning() {
        return mode != MODE_IDLE;
    }

    public static boolean isRespawnAllowed() {
        return raid==null && mode != MODE_IDLE && mode != MODE_VICTORY && mode != MODE_FINAL_CLOSED
            && phase < PvpBattleConfig.RESPAWN_CUTOFF_PHASE.get();
    }

    public static boolean isKeepInventoryActive() {
        return isRespawnAllowed() && PvpBattleConfig.KEEP_INVENTORY_DURING_RESPAWN.get();
    }

    private static void syncKeepInventoryRule(MinecraftServer server) {
        if (server == null || mode == MODE_IDLE) return;
        boolean desired = isKeepInventoryActive();
        GameRules.BooleanValue rule = server.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        if (rule.get() != desired) {
            rule.set(desired, server);
        }
    }

    private static void restoreKeepInventoryRule(MinecraftServer server) {
        if (server == null || savedKeepInventory == null) return;
        boolean target = savedKeepInventory;
        savedKeepInventory = null;
        GameRules.BooleanValue rule = server.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        if (rule.get() != target) {
            rule.set(target, server);
        }
    }

    private static int phaseCount() {
        int n = Math.min(
            Math.min(PvpBattleConfig.WAIT_SECONDS.get().size(), PvpBattleConfig.SHRINK_SECONDS.get().size()),
            Math.min(PvpBattleConfig.TARGET_RADII.get().size(), PvpBattleConfig.STORM_DPS.get().size())
        );
        return Math.max(1, n);
    }

    private static int waitSec(int p) {
        return PvpBattleConfig.WAIT_SECONDS.get().get(Math.min(p - 1, phaseCount() - 1));
    }

    private static int shrinkSec(int p) {
        return PvpBattleConfig.SHRINK_SECONDS.get().get(Math.min(p - 1, phaseCount() - 1));
    }

    private static double targetRadius(int p) {
        return PvpBattleConfig.TARGET_RADII.get().get(Math.min(p - 1, phaseCount() - 1)).doubleValue();
    }

    private static double stormDps(int p) {
        if (p <= 0) return 0.0D;
        return PvpBattleConfig.STORM_DPS.get().get(Math.min(p - 1, phaseCount() - 1)).doubleValue();
    }

    static void sendTitle(ServerPlayer p, String title, String subtitle) {
        BossAnnounce.systemTitle(p.server);
        p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 12));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
    }

    private static void runSilent(MinecraftServer server, String cmd) {
        try {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withPermission(4), cmd);
        } catch (Exception ignored) {}
    }

    private static String teamKeyOf(ServerPlayer p) {
        if (p.getTags().contains("al_t1")) return "t1";
        if (p.getTags().contains("al_t2")) return "t2";
        if (p.getTags().contains("al_t3")) return "t3";
        if (p.getTags().contains("al_t4")) return "t4";
        return "solo:" + p.getUUID();
    }

    private static String teamLabel(String key, MinecraftServer server) {
        return switch (key) {
            case "t1" -> "§c赤焰小队";
            case "t2" -> "§b苍蓝小队";
            case "t3" -> "§2翠影小队";
            case "t4" -> "§d星辉小队";
            default -> {
                if (key.startsWith("solo:")) {
                    try {
                        ServerPlayer sp = server.getPlayerList().getPlayer(UUID.fromString(key.substring(5)));
                        if (sp != null) yield "§e" + sp.getName().getString();
                    } catch (Exception ignored) {}
                }
                yield "§e自由冒险者";
            }
        };
    }

    // Optional companion mod. Keep the battle playable if it is not installed.
    private static void bossRound(MinecraftServer server, boolean start) {
        transitionArena(server, start, "zulan_titan", "pvp.zulantitan.entity.TitanArena");
        transitionArena(server, start, "white_night", "pvp.whitenight.entity.KnightArena");
        try { DukeCourtRound.transition(server, scrollRound, start); }
        catch (RuntimeException ex) { com.mojang.logging.LogUtils.getLogger().error("Malga court transition failed, start={}", start, ex); }
    }

    private static void transitionArena(MinecraftServer server, boolean start, String modId, String arena) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded(modId)) return;
        try {
            Class.forName(arena)
                .getMethod("transition", MinecraftServer.class, long.class, boolean.class)
                .invoke(null, server, scrollRound, start);
        } catch (ReflectiveOperationException | LinkageError ex) {
            com.mojang.logging.LogUtils.getLogger().error("{} arena transition failed, start={}", modId, start, ex);
        }
    }

    public static void startMatch(MinecraftServer server) {
        if (raid!=null) return;
        for(ServerPlayer p:server.getPlayerList().getPlayers()){
            if(p.isCreative()||p.isSpectator()||RoundHeroReset.training(p))continue;
            if(!RoundHeroReset.settle(p)){
                server.getPlayerList().broadcastSystemMessage(Component.literal("§c对局未开始："+p.getScoreboardName()+" 的变身装备尚未归还，背包未清空。"),false);
                return;
            }
        }
        MatchStats.end(server);
        ArenaBounds.reloadSafeSpotsFromPvpLoot();
        AirDrops.stop(server);
        Cupid.reset(server);cupidWinners=Set.of();BossAnnounce.reset();
        JudgmentJournal.invalidateAll(server);
        scrollRound++; Recap.reset();
        HolyBell.reset(server,scrollRound);
        SNAP_WORLD_RESPAWN.clear(); SNAP_FORCED.clear(); snapBatch=false;
        START_PRESENT.clear(); CHECK_LATE.clear();
        albaRoundAtStart=Objects.equals(2,albaScore(server,"#state")) ? albaScore(server,"#round") : null;
        SCROLL_ROSTER.clear();
        SCROLL_DEATHS.clear();
        BattleScrolls.reset();
        SpectateManager.resetForNewMatch(server);
        ELIMINATED.clear();
        PENDING_SAFE_RESPAWN.clear(); RETRY_LANDING.clear();
        DEATH_POS.clear();
        KILLS.clear();
        KNOWN_NAMES.clear();
        KNOWN_TEAM_IDX.clear();
        INITIAL_MATCH_TEAMS.clear();
        INITIAL_MATCH_NAMES.clear();
        PENDING_TEAM_RESTORE.clear();
        DISCONNECTED_AT.clear(); AWAY_HP.clear(); AWAY_STORM.clear();
        DISCONNECTED_TEAM.clear();
        dirtySync = false;

        maxPhases = phaseCount();
        phase = 0;
        mode = MODE_GRACE;
        server.getPlayerList().getPlayers().forEach(BattleManager::clearReturnStamps);
        RoundDrops.start(server);
        FollowerCleanup.onMatchStarted(server);
        bossRound(server, true);
        phaseTotalTicks = PvpBattleConfig.GRACE_SECONDS.get() * 20;
        ticksRemaining = phaseTotalTicks;
        respawnCutoffAnnounced = false;
        winnerDisplay = "";
        if (savedKeepInventory == null) {
            savedKeepInventory = server.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        }
        syncKeepInventoryRule(server);

        curX = startX = nextX = ArenaBounds.INITIAL_CENTER_X;
        curZ = startZ = nextZ = ArenaBounds.INITIAL_CENTER_Z;
        curR = startR = nextR = ArenaBounds.INITIAL_RADIUS;
        currentDps = 0.0D;
        matchAnchor = ArenaBounds.pickMatchLandmarkAnchor(server.overworld().random);

        // 统计开局参赛队伍数（>=2 队时启用吃鸡自动结算，单人测试时不提前结束）
        Set<String> teams = new HashSet<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            START_PRESENT.add(sp.getUUID());
            INITIAL_MATCH_TEAMS.put(sp.getUUID(), teamIndexOf(sp));
            INITIAL_MATCH_NAMES.put(sp.getUUID(), sp.getScoreboardName());
            rememberPlayer(sp);
            if (!sp.isSpectator()) {
                teams.add(teamKeyOf(sp));
                GameType gm=sp.gameMode.getGameModeForPlayer();
                if (sp.serverLevel()==server.overworld() && (gm==GameType.SURVIVAL || gm==GameType.ADVENTURE))
                    SCROLL_ROSTER.put(sp.getUUID(),teamKeyOf(sp));
            }
        }
        multiTeamMatch = new HashSet<>(SCROLL_ROSTER.values()).size()>=2;
        MatchStats.start(server,SCROLL_ROSTER.keySet());

        // 开局自动清理跨 AlbaHall 小队的 FTB Teams 同队/结盟冲突
        FtbTeamSync.clearOpposingRelations(server, buildRosterTeamMap(server));

        // 若开启同队集结落点：将各支小队其余成员集结至队长/首位队友所抽中的地标周边安全点
        if (PvpBattleConfig.TEAM_SPAWN_TOGETHER.get()) {
            regroupTeamsAtLaunch(server);
        }

        // 新局清空旧背包和饰品后，将双钩装入机动专槽；侦察罗盘仍由 PvPLoot 发放。
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            resetStartingInventory(server, sp);
        }

        // 隐藏原版右侧 al_hud 侧边栏，交由 pvpbattle 自绘精致战况侧边栏接管
        runSilent(server, "scoreboard objectives setdisplay sidebar");

        // 自动联动 pvploot start 刷新随机宝箱并发放侦察罗盘
        if (PvpBattleConfig.AUTO_START_PVPLOOT.get()) {
            runSilent(server, "pvploot start");
        } else {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (!sp.isCreative() && !sp.isSpectator()) {
                    ensureCompasses(sp);
                }
            }
        }

        int graceSec = PvpBattleConfig.GRACE_SECONDS.get();
        int cutoff = PvpBattleConfig.RESPAWN_CUTOFF_PHASE.get();
        String startMsg = PvpBattleConfig.KEEP_INVENTORY_DURING_RESPAWN.get()
            ? "§6[奥瑞利亚大逃杀] §a对局已开启！发育期 §e" + graceSec + "s§a，第 0~" + (cutoff - 1) + " 圈允许死亡复活（§b保留物品栏§a），第 §c" + cutoff + "§a 圈起禁复活决战（§c不保留物品栏§a）！"
            : "§6[奥瑞利亚大逃杀] §a对局已开启！发育期 §e" + graceSec + "s§a，第 0~" + (cutoff - 1) + " 圈允许死亡复活，第 §c" + cutoff + "§a 圈起禁复活决战！";
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sp.sendSystemMessage(Component.literal(startMsg));
        }

        syncAll(server);
    }

    private static boolean stopping = false;

    public static void stopMatch(MinecraftServer server, boolean returnToHall) {
        stopMatch(server, returnToHall, true);
    }

    public static void stopMatch(MinecraftServer server, boolean returnToHall, boolean resetSkills) {
        AirDrops.stop(server);
        Cupid.reset(server);cupidWinners=Set.of();BossAnnounce.reset();
        if (stopping) return;
        stopping = true;
        try {
            MatchStats.end(server);
            HolyBell.stop(server);
            finishRaid(server);
            mode = MODE_IDLE;
            bossRound(server, false);
            FollowerCleanup.onMatchEnded(server);
            phase = 0;
            ticksRemaining = 0;
            currentDps = 0.0D;
            winnerDisplay = "";
            matchAnchor = null;
            JudgmentJournal.invalidateAll(server);
        scrollRound++; Recap.reset();
            START_PRESENT.clear(); CHECK_LATE.clear(); albaRoundAtStart=null;
            SNAP_WORLD_RESPAWN.clear(); SNAP_FORCED.clear(); snapBatch=false;
            if(resetSkills){
                RoundHeroReset debt=RoundHeroReset.get(server);
                for(UUID id:SCROLL_ROSTER.keySet())if(server.getPlayerList().getPlayer(id)==null)debt.defer(id,returnToHall);
                if(debt.isDirty())server.overworld().getDataStorage().save();
            }
            SCROLL_ROSTER.clear();
            SCROLL_DEATHS.clear();
            BattleScrolls.reset();
            SpectateManager.clearAll(server);
            ELIMINATED.clear();
            PENDING_SAFE_RESPAWN.clear(); RETRY_LANDING.clear();
            DEATH_POS.clear();
            KILLS.clear();
            KNOWN_NAMES.clear();
            KNOWN_TEAM_IDX.clear();
            DISCONNECTED_AT.clear(); AWAY_HP.clear(); AWAY_STORM.clear();
            DISCONNECTED_TEAM.clear();
            dirtySync = false;
            restoreKeepInventoryRule(server);

            // 恢复原版 AlbaHall 集结侧边栏
            runSilent(server, "scoreboard objectives setdisplay sidebar al_hud");

            // 单局结束先重置全员技能树与属性上限，再统一传送回圣殿并回满生命值
            // Preserve the KubeJS global reset epoch in the normal case. Do not discard another
            // player's override snapshot via /resetskillsall if their escrow cannot yet be closed.
            Set<UUID> held=new HashSet<>();boolean globalReset=resetSkills;
            if(resetSkills){
                for(ServerPlayer sp:server.getPlayerList().getPlayers()){
                    if(RoundHeroReset.training(sp)){globalReset=false; continue;}
                    if(!sp.isCreative()&&!RoundHeroReset.settle(sp)){
                        globalReset=false;held.add(sp.getUUID());RoundHeroReset.get(server).defer(sp.getUUID(),returnToHall);
                    }
                }
                if(globalReset)runSilent(server,"resetskillsall");
            }

            ServerLevel overworld = server.overworld();
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if(RoundHeroReset.training(sp))continue; // the training loan owns its own inventory transaction
                if(held.contains(sp.getUUID()))continue;
                if(resetSkills&&!globalReset)resetOneSkillTree(sp);
                if (sp.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
                    sp.setGameMode(GameType.SURVIVAL);
                }
                if (resetSkills) {
                    clearMatchInventory(server, sp);
                }
                if (returnToHall) {
                    sp.stopRiding();
                    sp.teleportTo(overworld, ArenaBounds.HALL_SPAWN_X, ArenaBounds.HALL_SPAWN_Y, ArenaBounds.HALL_SPAWN_Z, 0.0F, 0.0F);
                    sp.setHealth(sp.getMaxHealth());
                    sp.getFoodData().setFoodLevel(20);
                    sp.removeAllEffects();
                    sp.fallDistance = 0.0F;
                }
            }

            if (!INITIAL_MATCH_TEAMS.isEmpty()) {
                for (Map.Entry<UUID, Integer> en : INITIAL_MATCH_TEAMS.entrySet()) {
                    UUID uid = en.getKey();
                    int origTeam = en.getValue();
                    ServerPlayer sp = server.getPlayerList().getPlayer(uid);
                    if (sp != null) {
                        if (origTeam != teamIndexOf(sp)) {
                            LobbyTeamManager.setTeamTagAndScoreboard(server, sp, origTeam);
                        }
                    } else {
                        String sbName = INITIAL_MATCH_NAMES.get(uid);
                        if (sbName != null) {
                            LobbyTeamManager.setScoreboardTeamOffline(server, sbName, origTeam);
                        }
                        PENDING_TEAM_RESTORE.put(uid, origTeam);
                    }
                }
            }
            if (returnToHall) {
                runSilent(server, "function alba:reset");
            }
            server.getPlayerList().getPlayers().forEach(BattleManager::clearReturnStamps);
            RoundDrops.end(server);
            INITIAL_MATCH_TEAMS.clear();
            INITIAL_MATCH_NAMES.clear();

            syncAll(server);
        } finally {
            stopping = false;
        }
    }

    public static String endMatchEarly(MinecraftServer server, boolean force) {
        if (mode == MODE_IDLE && !force) {
            return "§7当前没有进行中的大逃杀对局；如需强制重置大厅并传回全员，请执行 §e/pvpbattle end force§7。";
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sendTitle(sp, "§6✦ 对局已由房主提前结束 ✦", "§f全员已传回白昼圣殿，准备下一局！");
            sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.9f, 1.0f);
            sp.sendSystemMessage(Component.literal("§6[奥瑞利亚大逃杀] §e房主已提前结束本局游戏，全员返回白昼圣殿并重置大厅。"));
        }
        stopMatch(server, true);
        return "§a已提前结束本局游戏，全员传回白昼圣殿并恢复集结大厅。";
    }

    public static String skipStage(MinecraftServer server) {
        if (mode == MODE_IDLE) return "当前没有进行中的大逃杀对局。";
        if (mode == MODE_FINAL_CLOSED) {
            return "§e当前已处于第 " + maxPhases + " 圈终局闭合态（全域毒圈持续结算中）。如需提前结束游戏请使用房主专属指令 §6/pvpbattle end§e。";
        }
        if (mode == MODE_VICTORY) {
            stopMatch(server, true);
            return "已跳过结算倒计时并返回白昼圣殿。";
        }
        ticksRemaining = 1;
        advanceIfNeeded(server);
        SpectateManager.tick(server);
        syncAll(server);
        return getStatusLine(server);
    }

    private static void enterWaitPhase(MinecraftServer server, int newPhase) {
        phase = newPhase;
        mode = MODE_WAITING;
        phaseTotalTicks = waitSec(phase) * 20;
        ticksRemaining = phaseTotalTicks;
        currentDps = stormDps(phase);
        syncKeepInventoryRule(server);

        startX = curX;
        startZ = curZ;
        startR = curR;
        nextR = targetRadius(phase);

        ServerLevel overworld = server.overworld();
        double[] nextCenter = ArenaBounds.pickNextCenter(curX, curZ, curR, nextR, phase, matchAnchor, overworld.random);
        nextX = nextCenter[0];
        nextZ = nextCenter[1];

        int cutoff = PvpBattleConfig.RESPAWN_CUTOFF_PHASE.get();
        if (phase >= cutoff && !respawnCutoffAnnounced) {
            respawnCutoffAnnounced = true;
            boolean dropNow = PvpBattleConfig.KEEP_INVENTORY_DURING_RESPAWN.get();
            String sub = dropNow
                ? "§e第 " + phase + " 圈开启，此后阵亡不保留物品栏并将被永久淘汰！"
                : "§e第 " + phase + " 圈开启，此后阵亡将被永久淘汰！";
            String warn = dropNow
                ? "§c[大逃杀警告] 复活窗口已关闭！死亡不再保留物品栏，此后死亡将掉落物品并转为旁观者，直至决出胜者！"
                : "§c[大逃杀警告] 复活窗口已关闭！此后死亡将转为旁观者，直至决出胜者！";
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                sendTitle(sp, "§c⚠ 复活已关闭 ⚠", sub);
                sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.55f, 1.15f);
                sp.sendSystemMessage(Component.literal(warn));
            }
        } else {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.9f, 1.1f);
                sp.sendSystemMessage(Component.literal(
                    String.format("§e[第 %d 圈预告] §f安全区将在 §e%ds §f后开始收缩至半径 §b%.0f§f 格（圈外真伤 §c%.1f/s§f）",
                        phase, waitSec(phase), nextR, currentDps)
                ));
            }
        }
    }

    private static void enterShrinkPhase(MinecraftServer server) {
        mode = MODE_SHRINKING;
        phaseTotalTicks = shrinkSec(phase) * 20;
        ticksRemaining = phaseTotalTicks;
        startX = curX;
        startZ = curZ;
        startR = curR;
        syncKeepInventoryRule(server);

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.35f, 1.3f);
            sp.sendSystemMessage(Component.literal(
                String.format("§c[第 %d 圈缩圈开始] §f毒圈正在平滑收缩（耗时 %ds），请向顶部方向标示进圈！", phase, shrinkSec(phase))
            ));
        }
    }

    private static void advanceIfNeeded(MinecraftServer server) {
        if (mode == MODE_FINAL_CLOSED) return;
        if (ticksRemaining > 0) ticksRemaining--;
        if (ticksRemaining > 0) return;

        switch (mode) {
            case MODE_GRACE -> enterWaitPhase(server, 1);
            case MODE_WAITING -> enterShrinkPhase(server);
            case MODE_SHRINKING -> {
                curX = startX = nextX;
                curZ = startZ = nextZ;
                curR = startR = nextR;
                if (phase < maxPhases) {
                    enterWaitPhase(server, phase + 1);
                } else {
                    // 第 5 圈彻底闭合：切入独立终局状态，锁定半径为 0，不再循环缩圈
                    mode = MODE_FINAL_CLOSED;
                    ticksRemaining = 0;
                    phaseTotalTicks = 1;
                    syncKeepInventoryRule(server);
                    for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                        sendTitle(sp, "§4☠ 终局闭合 · 全域毒圈 ☠", "§c安全区已彻底消失，持续扣血直至决出胜者！");
                        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.55f, 0.95f);
                        sp.sendSystemMessage(Component.literal(
                            String.format("§4[终局绝杀] §c第 %d 圈已彻底闭合！全场进入毒圈覆盖（真伤 %.1f/s），直至决出最终胜者！", phase, currentDps)
                        ));
                    }
                    syncAll(server);
                }
            }
            case MODE_VICTORY -> stopMatch(server, true);
        }
    }

    public static void onServerTick(MinecraftServer server) {
        if (mode == MODE_IDLE) return;
        tickCounter++;
        admitVerifiedLate(server);

        // 缩圈平滑插值（每 tick 更新圆心与半径）
        if (mode == MODE_SHRINKING && phaseTotalTicks > 0) {
            double progress = 1.0D - ((double) ticksRemaining / (double) phaseTotalTicks);
            progress = Math.max(0.0D, Math.min(1.0D, progress));
            curX = startX + (nextX - startX) * progress;
            curZ = startZ + (nextZ - startZ) * progress;
            curR = startR + (nextR - startR) * progress;
        }

        advanceIfNeeded(server);
        SpectateManager.tick(server);

        // 每 20 tick（1 秒）结算毒圈真伤 + 断线超时检测 + 胜负检测 + 全员 HUD 同步
        if (tickCounter % 20 == 0) {
            dirtySync = false;
            syncKeepInventoryRule(server);
            stormBatch=true;try { applyStormDamage(server); } finally {stormBatch=false;}
            checkDisconnectTimeouts(server);
            if(tickCounter%100==0 && !RETRY_LANDING.isEmpty()){
                for(UUID id:List.copyOf(RETRY_LANDING)) {
                    if(!PENDING_SAFE_RESPAWN.contains(id) || ELIMINATED.contains(id) || raid!=null || !livePhase()) {
                        RETRY_LANDING.remove(id);
                        ServerPlayer pending=server.getPlayerList().getPlayer(id);
                        if(pending!=null) clearReturnStamps(pending);
                        continue;
                    }
                    ServerPlayer p=server.getPlayerList().getPlayer(id);
                    if(p!=null && p.isAlive()) tryReturnToArena(p,server,id);
                }
            }
            FollowerCleanup.onMatchTick(server);
            if (raid==null && tickCounter % 100 == 0 && livePhase()) {
                FtbTeamSync.clearOpposingRelations(server, buildRosterTeamMap(server));
            }
            if (mode != MODE_VICTORY && mode != MODE_IDLE) {
                checkVictory(server);
            } else if (mode == MODE_VICTORY) {
                spawnVictoryFireworks(server);
            }
            syncAll(server);
        } else if (dirtySync) {
            // 存在待刷新变更（如玩家离线/状态切换）时立即同步；缩圈平滑交由客户端帧间插值
            dirtySync = false;
            syncAll(server);
        }
    }

    static void endRaidTick(MinecraftServer server) { tickRaid(server); }

    private static void applyStormDamage(MinecraftServer server) {
        if (mode == MODE_GRACE || mode == MODE_VICTORY || currentDps <= 0.0D) return;
        ServerLevel overworld = server.overworld();
        double r2 = curR * curR;
        if(mode==MODE_FINAL_CLOSED&&raid==null)for(UUID id:new HashSet<>(DISCONNECTED_AT.keySet())){
            if(server.getPlayerList().getPlayer(id)!=null||ELIMINATED.contains(id)||!AWAY_HP.containsKey(id))continue;
            float damage=AWAY_STORM.merge(id,(float)currentDps,Float::sum);
            if(damage>=AWAY_HP.get(id)){MatchStats.forfeit(server,id);cupidOfflineLoss(server,id);Cupid.died(id,true);AWAY_HP.remove(id);AWAY_STORM.remove(id);}
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!SCROLL_ROSTER.containsKey(sp.getUUID())||ELIMINATED.contains(sp.getUUID())||Judgment.participant(sp.getUUID())) continue;
            if (!sp.isAlive() || sp.isCreative() || sp.isSpectator()) continue;
            double dx = sp.getX() - curX;
            double dz = sp.getZ() - curZ;
            if (sp.serverLevel()!=overworld || mode == MODE_FINAL_CLOSED || dx * dx + dz * dz > r2) {
                sp.hurt(sp.damageSources().fellOutOfWorld(), (float) currentDps);
            }
        }
    }

    public static void onPlayerDeath(ServerPlayer victim, ServerPlayer killer) {
        clearReturnStamps(victim);
        if(SNAP_WORLD_RESPAWN.contains(victim.getUUID()))return;
        boolean snapped=SNAP_FORCED.contains(victim.getUUID());
        boolean loveForced=Cupid.forcedFinal(victim.getUUID());
        if(snapped||victim.getUUID().equals(Cupid.resolving))killer=null; // random elimination is not an old combatant\u0027s kill credit
        if (mode == MODE_IDLE || mode == MODE_VICTORY) return;
        if(raid==null&&!SCROLL_ROSTER.containsKey(victim.getUUID()))return;
        if(raid!=null && (ELIMINATED.contains(victim.getUUID()) || (raid.side(victim.getUUID())==0 && victim.serverLevel()!=victim.server.overworld() && !START_PRESENT.contains(victim.getUUID()))))return;
        rememberPlayer(victim);
        if (killer != null && killer != victim) {
            rememberPlayer(killer);
            KILLS.merge(killer.getUUID(), 1, Integer::sum);
        }
        BattleScrolls.invalidate(victim.getUUID());
        SCROLL_DEATHS.remove(victim.getUUID());
        if(victim.serverLevel()==victim.server.overworld())DEATH_POS.put(victim.getUUID(),victim.position());
        else DEATH_POS.remove(victim.getUUID()); // Never reinterpret Nether/End death coordinates as Overworld.

        if (Cupid.member(victim.getUUID()) && SCROLL_ROSTER.containsKey(victim.getUUID()) ) Cupid.deathEvent(victim,snapped||loveForced||!isRespawnAllowed());
        boolean delayed=!snapped&&!Cupid.finalLoss&&!isRespawnAllowed()&&Cupid.revivableEcho(victim.getUUID());
        if(delayed)Cupid.delayedRespawn.add(victim.getUUID());
        if (!snapped && !loveForced && (isRespawnAllowed()||delayed)) {
            PENDING_SAFE_RESPAWN.add(victim.getUUID());
            victim.getPersistentData().putLong("pvpbattle_taotie_death_round",scrollRound);
            String keepTip = isKeepInventoryActive() ? "物品栏、职业与已加技能点已保留" : "职业与已加技能点已保留";
            victim.sendSystemMessage(Component.literal("§e你已阵亡（" + keepTip + "），当前处于前 " + (PvpBattleConfig.RESPAWN_CUTOFF_PHASE.get() - 1) + " 圈复活期内，点击重生即可安全返场！"));
            if (victim.server != null) {
                syncAll(victim.server);
            }
        } else {
            PENDING_SAFE_RESPAWN.remove(victim.getUUID());
            GameType prior=victim.gameMode.getGameModeForPlayer();
            if (raid==null && livePhase() && victim.serverLevel()==victim.server.overworld()
                && (prior==GameType.SURVIVAL || prior==GameType.ADVENTURE)
                && teamKeyOf(victim).equals(SCROLL_ROSTER.get(victim.getUUID()))) {
                SCROLL_DEATHS.put(victim.getUUID(),new ScrollDeath(++scrollDeathNumber,prior));
            }
            ELIMINATED.add(victim.getUUID());
            FollowerCleanup.onPlayerEliminated(victim.server, victim.getUUID());
            SpectateManager.noteDeath(victim.getUUID(), killer != null ? killer.getUUID() : null);
            MinecraftServer server = victim.server;
            if (server != null) {
                SpectateManager.onTargetInvalidated(server, victim.getUUID(), victim.getName().getString());
                int alive = countAlivePlayers(server);
                String killerStr = (killer != null && killer != victim) ? (" 被 §e" + killer.getName().getString() + " §c淘汰") : " 已阵亡淘汰";
                for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                    sp.sendSystemMessage(Component.literal("§c[淘汰] §f" + victim.getName().getString() + killerStr + "§7（剩余存活 §e" + alive + "§7 人）"));
                }
                if(!snapBatch&&!stormBatch){checkVictory(server);syncAll(server);}
            }
        }
    }

    private static void clearReturnStamps(ServerPlayer p) {
        var data=p.getPersistentData();
        data.remove("pvpbattle_taotie_death_round");
        data.remove("pvpbattle_taotie_wait_round");
        data.remove("pvpbattle_taotie_return_round");
    }

    public static void onPlayerRespawn(ServerPlayer player, boolean endConquered) {
        boolean royalReturn=Judgment.recoverRespawn(player);
        if(SNAP_WORLD_RESPAWN.remove(player.getUUID()))return;
        if (endConquered || mode == MODE_IDLE) return;
        UUID id = player.getUUID();
        MinecraftServer server = player.server;
        if (server == null) return;
        if(raid==null&&!SCROLL_ROSTER.containsKey(id))return;
        if(raid!=null && raid.side(id)==0 && player.serverLevel()!=server.overworld() && !START_PRESENT.contains(id)&&!ELIMINATED.contains(id))return;
        Cupid.confirmedRespawn(id);
        boolean earned=Cupid.delayedRespawn.remove(id)&&!Cupid.finalLoss&&PENDING_SAFE_RESPAWN.contains(id);
        if (ELIMINATED.contains(id) || (!isRespawnAllowed()&&!earned)) {
            clearReturnStamps(player);RETRY_LANDING.remove(id);
            if(ELIMINATED.add(id)&&PENDING_SAFE_RESPAWN.contains(id))Cupid.died(id,true);
            PENDING_SAFE_RESPAWN.remove(id);
            FollowerCleanup.onPlayerEliminated(server, id);
            player.setGameMode(GameType.SPECTATOR);
            Vec3 dp = DEATH_POS.get(id);
            if (dp != null && !royalReturn) {
                player.teleportTo(server.overworld(), dp.x, Math.max(70.0D, dp.y + 4.0D), dp.z, player.getYRot(), player.getXRot());
            }
            SpectateManager.onEliminatedEnterSpectator(player);
            player.sendSystemMessage(Component.literal("§7复活已关闭，你已进入观战模式（§e左/右键§7切换存活玩家，§eV§7切换环视/过肩视角，§e滚轮§7调距，§eShift§7自由飞行）。"));
            syncAll(server);
            return;
        }

        if (PENDING_SAFE_RESPAWN.contains(id)) {
            player.getPersistentData().putLong("pvpbattle_taotie_wait_round",scrollRound);
            tryReturnToArena(player,server,id);
        }
    }

    private static void tryReturnToArena(ServerPlayer player,MinecraftServer server,UUID id) {
            ServerLevel overworld = server.overworld();
            RoundLanding landing = new RoundLanding(overworld,player,curX,curZ,curR);
            Vec3 spot = null;
            ServerPlayer anchorAlly = null;
            if (PvpBattleConfig.RESPAWN_NEAR_TEAMMATE.get()) {
                int myIdx = teamIndexOf(player);
                if (myIdx >= 1 && myIdx <= 4) {
                    List<ServerPlayer> allies = new ArrayList<>();
                    double safeR2 = curR * curR;
                    for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                        if (other == player || other.serverLevel() != overworld) continue;
                        if (teamIndexOf(other) != myIdx || !isPlayerAliveInMatch(other) || !other.isAlive()) continue;
                        double dx = other.getX() - curX;
                        double dz = other.getZ() - curZ;
                        if (dx * dx + dz * dz <= safeR2 && !ArenaBounds.insideCathedral(other.getX(), other.getZ())) {
                            allies.add(other);
                        }
                    }
                    if (!allies.isEmpty()) {
                        anchorAlly = allies.get(overworld.random.nextInt(allies.size()));
                        for(int k=0;k<4 && spot==null;k++) spot=landing.marker(ArenaBounds.pickSafeSpotNear(
                            anchorAlly.getX(), anchorAlly.getZ(), curX, curZ, curR, 10.0D, 55.0D, overworld.random));
                    }
                }
            }
            if (spot == null) {
                anchorAlly = null;
                for(int k=0;k<5 && spot==null;k++) spot=landing.marker(ArenaBounds.pickSafeRespawnSpot(curX,curZ,curR,overworld.random));
            }
            if(spot==null) spot=landing.fallback(mode==MODE_SHRINKING&&nextR>0?nextX:curX,mode==MODE_SHRINKING&&nextR>0?nextZ:curZ);
            if(spot==null) {
                if(RETRY_LANDING.add(id)) player.sendSystemMessage(Component.literal("§e暂无可行走的安全落点，保留本次返场资格，稍后自动重试。"));
                player.setGameMode(GameType.SPECTATOR);
                return;
            }
            RETRY_LANDING.remove(id);
            PENDING_SAFE_RESPAWN.remove(id);
            MatchStats.revive(server,id);
            player.stopRiding();
            if(player.isFallFlying()) player.stopFallFlying();
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(overworld,spot.x,spot.y,spot.z,player.getYRot(),player.getXRot());
            player.getPersistentData().remove("pvpbattle_taotie_wait_round");
            player.getPersistentData().putLong("pvpbattle_taotie_return_round",scrollRound);
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked=true;
            player.fallDistance = 0.0F;
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, false, true));
            ensureCompasses(player);
            String keepTip = isKeepInventoryActive() ? "物品栏、职业与已加技能点已保留" : "职业与已加技能点已保留";
            String respawnTip = anchorAlly != null
                ? "§a复活返场成功！已空投至队友 §e" + anchorAlly.getName().getString() + " §a附近安全区，附带 3 秒保护（" + keepTip + "）。"
                : "§a复活返场成功！已安全空投返场，附带 3 秒保护（" + keepTip + "）。";
            player.sendSystemMessage(Component.literal(respawnTip));
            syncAll(server);
    }

    private static void resetOneSkillTree(ServerPlayer p){
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(),"resetskills");
    }
    static void settleDeferredInventory(ServerPlayer p){
        RoundHeroReset d=RoundHeroReset.get(p.server);Boolean hall=d.pending(p.getUUID());
        if(hall==null||p.isCreative()||RoundHeroReset.training(p)||!p.isAlive()||!RoundHeroReset.settle(p))return;
        resetOneSkillTree(p);
        clearMatchInventory(p.server,p);
        if(hall&&!isRunning()){
            p.setGameMode(GameType.SURVIVAL);p.stopRiding();p.teleportTo(p.server.overworld(),ArenaBounds.HALL_SPAWN_X,ArenaBounds.HALL_SPAWN_Y,ArenaBounds.HALL_SPAWN_Z,p.getYRot(),p.getXRot());
        }
        if(isRunning()&&SCROLL_ROSTER.containsKey(p.getUUID())&&!ELIMINATED.contains(p.getUUID()))ensureCompasses(p);
        d.complete(p.getUUID());p.server.overworld().getDataStorage().save();
    }
    private static void clearMatchInventory(MinecraftServer server, ServerPlayer p) {
        if (p.isCreative()) return;
        p.containerMenu.setCarried(ItemStack.EMPTY);
        p.getInventory().clearContent();
        p.inventoryMenu.getCraftSlots().clearContent();
        p.closeContainer();
        p.getInventory().clearContent();
        // 同步清空 Curios 饰品栏，防止本局佩戴的戒指/饰品残留到大厅
        runSilent(server, "curios clear " + p.getGameProfile().getName());
        p.inventoryMenu.broadcastChanges();
    }

    private static void resetStartingInventory(MinecraftServer server, ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || RoundHeroReset.training(p)) return;
        p.containerMenu.setCarried(ItemStack.EMPTY);
        p.getInventory().clearContent();
        p.inventoryMenu.getCraftSlots().clearContent();
        p.closeContainer();
        p.getInventory().clearContent();
        // 同步清空 Curios 饰品栏，防止上一局佩戴的戒指/饰品带入新对局
        runSilent(server, "curios clear " + p.getGameProfile().getName());
        ensureMovementGear(p,true);
        p.inventoryMenu.broadcastChanges();
    }

    static boolean odmWaiting(ServerPlayer p){
        return isRunning() && (mode==MODE_VICTORY || ELIMINATED.contains(p.getUUID()) || PENDING_SAFE_RESPAWN.contains(p.getUUID()));
    }

    private static void ensureMovementGear(ServerPlayer p,boolean opening) {
        if (!p.isAlive() || p.isCreative() || p.isSpectator() || !isRunning()
            || mode == MODE_VICTORY || ELIMINATED.contains(p.getUUID()) || PENDING_SAFE_RESPAWN.contains(p.getUUID())
            || (!SCROLL_ROSTER.containsKey(p.getUUID()) && (raid == null || raid.side(p.getUUID()) == 0))
            || !net.minecraftforge.fml.ModList.get().isLoaded("arcanegrapple")) return;
        var root=p.server.getCommands().getDispatcher().getRoot().getChild("arcanegrapple");
        if(root==null || root.getChild("equip")==null) {
            // Mixed-version rollback only: the installed pre-ODM mod had no accessory slot.
            var old=net.minecraftforge.fml.ModList.get().getModContainerById("arcanegrapple");
            if(opening && old.map(c->c.getModInfo().getVersion().getMajorVersion()==1).orElse(false)){
                var item=ForgeRegistries.ITEMS.getValue(new ResourceLocation("arcanegrapple","grapple"));
                if(item!=null&&item!=Items.AIR&&p.getInventory().getItem(0).isEmpty()&&!p.getInventory().contains(new ItemStack(item)))
                    p.getInventory().setItem(0,new ItemStack(item));
            }
            return;
        }
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withSuppressedOutput().withPermission(2), "arcanegrapple equip");
    }

    private static void ensureCompasses(ServerPlayer p) {
        ensureMovementGear(p,false);
        if (p.server == null || p.isCreative() || p.isSpectator() || !p.isAlive()
                || !net.minecraftforge.fml.ModList.get().isLoaded("pvploot")) return;
        // PvPLoot owns the same idempotent migration/full-bag retry used by AlbaHall late join.
        p.server.getCommands().performPrefixedCommand(
                p.createCommandSourceStack().withPermission(2).withSuppressedOutput(), "pvploot starterkit");
    }

    private static int countAlivePlayers(MinecraftServer server) {
        Set<UUID> seen = new HashSet<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.isSpectator() && !ELIMINATED.contains(sp.getUUID()) && (sp.isAlive() || PENDING_SAFE_RESPAWN.contains(sp.getUUID()))) {
                seen.add(sp.getUUID());
            }
        }
        for (UUID uid : DISCONNECTED_AT.keySet()) {
            if (!ELIMINATED.contains(uid)) {
                seen.add(uid);
            }
        }
        return seen.size();
    }

    private static void checkVictory(MinecraftServer server) {if(!Cupid.wantsPause()) checkVictoryNow(server);}
    static boolean cupidNaturallyPending(UUID id){return PENDING_SAFE_RESPAWN.contains(id);}
    static boolean cupidReserved(UUID id){return DISCONNECTED_AT.containsKey(id)&&!ELIMINATED.contains(id);}
    static void cupidOfflineLoss(MinecraftServer s,UUID id){
        if(!ELIMINATED.add(id))return;
        PENDING_SAFE_RESPAWN.remove(id);SCROLL_DEATHS.remove(id);DISCONNECTED_AT.remove(id);DISCONNECTED_TEAM.remove(id);BattleScrolls.invalidate(id);
        FollowerCleanup.onPlayerEliminated(s,id);SpectateManager.noteDeath(id,null);
        ServerPlayer p=s.getPlayerList().getPlayer(id);
        if(p!=null){p.setGameMode(GameType.SPECTATOR);SpectateManager.onEliminatedEnterSpectator(p);}
        scheduleSyncNextTick();
    }
    static void cupidEndTick(MinecraftServer server) {
        if(mode==MODE_IDLE||mode==MODE_VICTORY||raid!=null||isRespawnAllowed())return;
        if(!Cupid.debt.isEmpty()||!Cupid.delayedRespawn.isEmpty())return;
        Map<UUID,String> living=new HashMap<>();
        for(ServerPlayer sp:server.getPlayerList().getPlayers())if(scrollView(sp).actor())living.put(sp.getUUID(),teamKeyOf(sp));
        for(UUID id:DISCONNECTED_AT.keySet())if(!ELIMINATED.contains(id)&&DISCONNECTED_TEAM.get(id)!=null)living.putIfAbsent(id,DISCONNECTED_TEAM.get(id));
        ServerPlayer a=server.getPlayerList().getPlayer(Cupid.first),b=server.getPlayerList().getPlayer(Cupid.second);
        if(!Cupid.finalLoss&&a!=null&&b!=null&&scrollView(a).actor()&&scrollView(b).actor()&&inCombatArea(a)&&inCombatArea(b)&&!a.hasDisconnected()&&!b.hasDisconnected()&&Cupid.win(living,Cupid.first,Cupid.second)){
            cupidWinners=Set.of(a.getUUID(),b.getUUID());
            MatchStats.victory(server,MatchMetrics.Outcome.LOVERS,cupidWinners);
            declareWinner(server,"§d♥ 恋人胜利 · "+a.getName().getString()+" & "+b.getName().getString());
        }else checkVictoryNow(server);
    }
    private static void checkVictoryNow(MinecraftServer server) {
        if (raid!=null || crowning || !multiTeamMatch || isRespawnAllowed()) return;
        Set<String> aliveTeams = new LinkedHashSet<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (SCROLL_ROSTER.containsKey(sp.getUUID())&&!sp.isCreative()&&!sp.isSpectator() && !ELIMINATED.contains(sp.getUUID()) && sp.isAlive()) {
                aliveTeams.add(teamKeyOf(sp));
            }
        }
        for(UUID id:RETRY_LANDING){
            if(PENDING_SAFE_RESPAWN.contains(id) && !ELIMINATED.contains(id) && server.getPlayerList().getPlayer(id)!=null){
                String tk=SCROLL_ROSTER.get(id); if(tk!=null) aliveTeams.add(tk);
            }
        }
        for (UUID uid : DISCONNECTED_AT.keySet()) {
            if (!ELIMINATED.contains(uid)) {
                String tk = DISCONNECTED_TEAM.get(uid);
                if (tk != null) aliveTeams.add(tk);
            }
        }
        if(aliveTeams.size()==1&&!DISCONNECTED_TEAM.isEmpty()&&server.getPlayerList().getPlayers().stream().noneMatch(p->SCROLL_ROSTER.containsKey(p.getUUID())&&!p.hasDisconnected()&&!p.isSpectator()&&!p.isCreative()&&!ELIMINATED.contains(p.getUUID())&&p.isAlive()))return;
        if (aliveTeams.size() <= 1){
            if(aliveTeams.isEmpty()) MatchStats.victory(server,MatchMetrics.Outcome.DRAW,Set.of());
            else MatchStats.victory(server,MatchMetrics.Outcome.NORMAL,statsTeamWinners(aliveTeams.iterator().next()));
        }
        if (aliveTeams.size() <= 1)
            declareWinner(server,aliveTeams.isEmpty() ? "§7无人生还（平局）" : teamLabel(aliveTeams.iterator().next(), server));
    }

    private static void declareWinner(MinecraftServer server,String winner) {
            if(mode==MODE_VICTORY || mode==MODE_IDLE) return;
            mode = MODE_VICTORY;
            HolyBell.stop(server);
            Cupid.finished(server);
            syncKeepInventoryRule(server);
            BattleScrolls.reset();
            phaseTotalTicks = PvpBattleConfig.VICTORY_RESET_SECONDS.get() * 20;
            ticksRemaining = phaseTotalTicks;
            winnerDisplay = winner;

            int sec = PvpBattleConfig.VICTORY_RESET_SECONDS.get();
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                String title=cupidWinners.isEmpty()?"§6✦ 大吉大利 · 胜利决出 ✦":cupidWinners.contains(sp.getUUID())?"§d♥ 你与你的恋人共同获胜 ♥":"§6✦ 本局已结束 ✦";
                sendTitle(sp,title,"§f本局胜者："+winnerDisplay);
                sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 1.0f);
                sp.sendSystemMessage(Component.literal("§6[大逃杀结算] §f本局胜者：" + winnerDisplay + "§7，" + sec + " 秒后全员自动返回白昼圣殿！"));
            }
            syncAll(server);
    }

    private static void spawnVictoryFireworks(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.serverLevel() == overworld && sp.isAlive() && !sp.isSpectator() && (cupidWinners.isEmpty()||cupidWinners.contains(sp.getUUID()))) {
                FireworkRocketEntity fw = new FireworkRocketEntity(overworld, sp.getX(), sp.getY() + 1.5D, sp.getZ(), new ItemStack(Items.FIREWORK_ROCKET));
                overworld.addFreshEntity(fw);
            }
        }
    }

    private record RawKill(UUID uuid, String name, int kills, int teamIdx, boolean alive) {}
    private record RawMember(UUID uuid, String name, String classShort) {}
    private record RawTeam(int teamIdx, List<RawMember> members) {}
    private record MatchSnapshot(int aliveTotal, int t1, int t2, int t3, int t4, List<RawKill> kills, List<RawTeam> teams) {}

    private static MatchSnapshot buildSnapshot(MinecraftServer server) {
        if (mode == MODE_IDLE) {
            return new MatchSnapshot(0, 0, 0, 0, 0, List.of(), List.of());
        }

        if (raid != null) {
            // Same membership and disconnect grace as the verdict; don't construct generic scoreboards.
            int kings=0, hunters=0;
            for (UUID id : raid.original().keySet()) {
                if (ELIMINATED.contains(id)) continue;
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if ((p == null || !p.isAlive() || p.isRemoved() || p.isSpectator() || p.isCreative())
                        && !DISCONNECTED_AT.containsKey(id)) continue;
                if (raid.king().equals(id)) kings++; else hunters++;
            }
            return new MatchSnapshot(kings+hunters,kings,hunters,0,0,List.of(),List.of());
        }
        int aliveTotal = 0, t1 = 0, t2 = 0, t3 = 0, t4 = 0;
        Map<Integer, List<RawMember>> teamBuckets = new HashMap<>();

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            rememberPlayer(sp);
            if (!isPlayerAliveInMatch(sp)) continue;
            aliveTotal++;
            int tIdx = teamIndexOf(sp);
            switch (tIdx) {
                case 1 -> t1++;
                case 2 -> t2++;
                case 3 -> t3++;
                case 4 -> t4++;
            }
            teamBuckets.computeIfAbsent(tIdx, k -> new ArrayList<>())
                .add(new RawMember(sp.getUUID(), sp.getName().getString(), detectClassShort(sp)));
        }

        int[] teamOrder = {1, 2, 3, 4, 0};
        List<RawTeam> rawTeams = new ArrayList<>();
        for (int tIdx : teamOrder) {
            List<RawMember> members = teamBuckets.get(tIdx);
            if (members == null || members.isEmpty()) continue;
            members.sort(Comparator.comparing(RawMember::name, String.CASE_INSENSITIVE_ORDER));
            if (members.size() > 32) {
                members = members.subList(0, 32);
            }
            rawTeams.add(new RawTeam(tIdx, List.copyOf(members)));
        }

        List<RawKill> rawKills = new ArrayList<>();
        for (Map.Entry<UUID, Integer> entry : KILLS.entrySet()) {
            int kills = entry.getValue() == null ? 0 : entry.getValue();
            if (kills <= 0) continue;
            UUID uid = entry.getKey();
            ServerPlayer online = server.getPlayerList().getPlayer(uid);
            String name = online != null
                ? online.getName().getString()
                : KNOWN_NAMES.getOrDefault(uid, uid.toString().substring(0, 6));
            int tIdx = online != null
                ? teamIndexOf(online)
                : KNOWN_TEAM_IDX.getOrDefault(uid, 0);
            boolean alive = online != null && isPlayerAliveInMatch(online);
            rawKills.add(new RawKill(uid, name, kills, tIdx, alive));
        }
        rawKills.sort(
            Comparator.comparingInt(RawKill::kills).reversed()
                .thenComparing(Comparator.comparing(RawKill::alive).reversed())
                .thenComparing(RawKill::name, String.CASE_INSENSITIVE_ORDER)
        );
        if (rawKills.size() > 10) {
            rawKills = rawKills.subList(0, 10);
        }

        return new MatchSnapshot(aliveTotal, t1, t2, t3, t4, List.copyOf(rawKills), List.copyOf(rawTeams));
    }

    private static void regroupTeamsAtLaunch(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        Map<Integer, List<ServerPlayer>> groups = new HashMap<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isSpectator() || sp.isCreative() || sp.serverLevel() != overworld) continue;
            if (ArenaBounds.insideCathedral(sp.getX(), sp.getZ())) continue;
            int idx = teamIndexOf(sp);
            if (idx >= 1 && idx <= 4) {
                groups.computeIfAbsent(idx, k -> new ArrayList<>()).add(sp);
            }
        }
        for (List<ServerPlayer> members : groups.values()) {
            if (members.size() < 2) continue;
            ServerPlayer anchor = members.get(overworld.random.nextInt(members.size()));
            for (ServerPlayer mate : members) {
                if (mate == anchor) continue;
                BlockPos spot = ArenaBounds.pickSafeSpotNear(
                    anchor.getX(), anchor.getZ(), curX, curZ, curR, 8.0D, 42.0D, overworld.random
                );
                if (spot != null) {
                    mate.teleportTo(overworld, spot.getX() + 0.5D, spot.getY() + 1.0D, spot.getZ() + 0.5D, mate.getYRot(), mate.getXRot());
                } else {
                    ScrollRules.Cell cell = ScrollLanding.find(anchor, mate);
                    if (cell != null) {
                        ScrollLanding.move(mate, cell);
                    } else {
                        mate.teleportTo(overworld, anchor.getX(), anchor.getY() + 0.5D, anchor.getZ(), mate.getYRot(), mate.getXRot());
                    }
                }
                mate.fallDistance = 0.0F;
                mate.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, true));
                mate.sendSystemMessage(Component.literal("§a[小队集结] §f已与队友 §e" + anchor.getName().getString() + " §f空投至同一区域！"));
            }
        }
    }

    private static List<PvpBattleMod.SquadMateEntry> buildSquadMatesFor(ServerPlayer target) {
        if (mode == MODE_IDLE || target == null || target.server == null) return List.of();
        int myIdx = teamIndexOf(target);
        if (myIdx < 1 || myIdx > 4 || (raid!=null && raid.side(target.getUUID())==0)) return List.of();

        MinecraftServer server = target.server;
        UUID selfId = target.getUUID();
        String myKey = "t" + myIdx;

        // 收集己方小队所有成员（在线 + 断线保护 + 已淘汰可复活）
        Set<UUID> mateIds = new LinkedHashSet<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if ((raid==null || raid.side(sp.getUUID())==myIdx) && !sp.getUUID().equals(selfId) && teamIndexOf(sp) == myIdx) {
                mateIds.add(sp.getUUID());
            }
        }
        for (Map.Entry<UUID, String> en : SCROLL_ROSTER.entrySet()) {
            if (!en.getKey().equals(selfId) && myKey.equals(en.getValue())) {
                mateIds.add(en.getKey());
            }
        }
        for (Map.Entry<UUID, String> en : DISCONNECTED_TEAM.entrySet()) {
            if (!en.getKey().equals(selfId) && myKey.equals(en.getValue())) {
                mateIds.add(en.getKey());
            }
        }

        List<PvpBattleMod.SquadMateEntry> out = new ArrayList<>();
        for (UUID uid : mateIds) {
            ServerPlayer sp = server.getPlayerList().getPlayer(uid);
            if (sp != null) {
                int status;
                if (ELIMINATED.contains(uid) || sp.isSpectator()) {
                    status = 2;
                } else if (PENDING_SAFE_RESPAWN.contains(uid) || !sp.isAlive()) {
                    status = 1;
                } else {
                    status = 0;
                }
                boolean sameDim = sp.level().dimension() == target.level().dimension() && status == 0 && !Judgment.split(selfId,uid);
                out.add(new PvpBattleMod.SquadMateEntry(
                    sp.getName().getString(),
                    detectClassShort(sp),
                    status == 0 ? sp.getHealth() : 0.0f,
                    sp.getMaxHealth(),
                    status == 0 ? sp.getAbsorptionAmount() : 0.0f,
                    sameDim,
                    sameDim ? sp.getX() : 0.0D,
                    sameDim ? sp.getZ() : 0.0D,
                    status
                ));
            } else if (DISCONNECTED_AT.containsKey(uid)) {
                out.add(new PvpBattleMod.SquadMateEntry(
                    KNOWN_NAMES.getOrDefault(uid, uid.toString().substring(0, 6)),
                    "",
                    0.0f, 20.0f, 0.0f, false, 0.0D, 0.0D, 3
                ));
            } else if (ELIMINATED.contains(uid)) {
                out.add(new PvpBattleMod.SquadMateEntry(
                    KNOWN_NAMES.getOrDefault(uid, uid.toString().substring(0, 6)),
                    "",
                    0.0f, 20.0f, 0.0f, false, 0.0D, 0.0D, 2
                ));
            }
        }
        out.sort(Comparator.comparingInt(PvpBattleMod.SquadMateEntry::status)
            .thenComparing(PvpBattleMod.SquadMateEntry::name, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(out);
    }

    // 0: ordinary match; 1: king; 2: active hunter; 3: public spectator; 4: outside the match.
    static int huntRole(ServerPlayer viewer) {
        if (raid == null) return 0;
        UUID id=viewer.getUUID();
        if (!judgmentAudience(id,raid)) return 4;
        if (raid.side(id)==0 || ELIMINATED.contains(id) || viewer.isSpectator() || viewer.isCreative() || !viewer.isAlive()) return 3;
        return raid.side(id);
    }

    private static List<PvpBattleMod.SquadMateEntry> huntMates(ServerPlayer viewer) {
        List<PvpBattleMod.SquadMateEntry> rows=new ArrayList<>();
        UUID self=viewer.getUUID();
        for(UUID id:raid.original().keySet()) {
            if(id.equals(self)||raid.side(id)!=2) continue;
            ServerPlayer mate=viewer.server.getPlayerList().getPlayer(id);
            int status=ELIMINATED.contains(id)?2:
                    mate==null?(DISCONNECTED_AT.containsKey(id)?3:2):
                    (!mate.isAlive()||mate.isSpectator()||mate.isCreative())?2:
                    Judgment.participant(id)?4:Judgment.split(self,id)?5:0;
            boolean vitals=status==0 && mate!=null && mate.level()==viewer.level();
            String name=mate!=null?mate.getScoreboardName():KNOWN_NAMES.getOrDefault(id,"队友");
            rows.add(new PvpBattleMod.SquadMateEntry(name,"",vitals?mate.getHealth():0,
                    vitals?mate.getMaxHealth():0,vitals?mate.getAbsorptionAmount():0,false,0,0,status));
        }
        rows.sort(Comparator.comparingInt((PvpBattleMod.SquadMateEntry m)->switch(m.status()){case 4->0;case 0,5->1;case 3->2;default->3;})
                .thenComparing(PvpBattleMod.SquadMateEntry::name,String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(rows.subList(0,Math.min(rows.size(),16)));
    }

    private static void sendSnapshotTo(ServerPlayer target, MatchSnapshot snap) {
        if (target == null || target.connection == null) return;
        UUID selfId = target.getUUID();
        int myKills = KILLS.getOrDefault(selfId, 0);

        List<PvpBattleMod.KillEntry> killBoard = new ArrayList<>(snap.kills.size());
        for (RawKill rk : snap.kills) {
            killBoard.add(new PvpBattleMod.KillEntry(rk.name, rk.kills, rk.teamIdx, rk.alive, rk.uuid.equals(selfId)));
        }

        List<PvpBattleMod.TeamRoster> teamRosters = new ArrayList<>(snap.teams.size());
        for (RawTeam rt : snap.teams) {
            List<PvpBattleMod.MemberEntry> entries = new ArrayList<>(rt.members.size());
            for (RawMember rm : rt.members) {
                entries.add(new PvpBattleMod.MemberEntry(rm.name, rm.classShort, rm.uuid.equals(selfId)));
            }
            teamRosters.add(new PvpBattleMod.TeamRoster(rt.teamIdx, List.copyOf(entries)));
        }

        int role = huntRole(target);
        if (role==4) {
            PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(()->target),
                    new PvpBattleMod.S2CSyncBattlePacket(MODE_IDLE,0,0,0,false,0,0,0,0,0,0,0,
                            0,0,0,0,0,0,"",List.of(),List.of(),0,List.of(),4,0,false));
            return;
        }
        int myTeamIdx = role==0 ? teamIndexOf(target) : (role<=2?role:0);
        List<PvpBattleMod.SquadMateEntry> squadMates = role==0 ? buildSquadMatesFor(target)
                : role==2 ? huntMates(target) : List.of();

        PvpBattleMod.NET.send(
            PacketDistributor.PLAYER.with(() -> target),
            new PvpBattleMod.S2CSyncBattlePacket(
                mode, phase, maxPhases, ticksRemaining, role==0 && isRespawnAllowed(),
                curX, curZ, curR, nextX, nextZ, nextR, currentDps,
                snap.aliveTotal, snap.t1, snap.t2, snap.t3, snap.t4, myKills, winnerDisplay,
                List.copyOf(killBoard), List.copyOf(teamRosters),
                myTeamIdx, squadMates, role, role>0 ? raid.original().size()-1 : 0,
                (role==1 || role==2) && Judgment.participant(selfId)
            )
        );
    }

    public static void syncAll(MinecraftServer server) {
        MatchSnapshot snap = buildSnapshot(server);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sendSnapshotTo(sp, snap);
        }
    }

    public static void syncPlayer(MinecraftServer server, ServerPlayer target) {
        if (target == null || target.connection == null) return;
        sendSnapshotTo(target, buildSnapshot(server));
        AirDrops.sync(target);
    }

    public static String getStatusLine(MinecraftServer server) {
        if (mode == MODE_IDLE) return "§7[大逃杀] 当前未开启（处于白昼圣殿集结态）";
        String mStr = switch (mode) {
            case MODE_GRACE -> "阶段0·发育期";
            case MODE_WAITING -> "第" + phase + "圈·预告等待";
            case MODE_SHRINKING -> "第" + phase + "圈·平滑缩圈";
            case MODE_FINAL_CLOSED -> "终局闭合·全域毒圈";
            case MODE_VICTORY -> "胜利结算中";
            default -> "空闲";
        };
        return String.format(
            "§6[大逃杀] §e%s §7| 剩余 §f%ds §7| 复活: %s §7| 当前(%.0f,%.0f R=%.0f) → 下圈(%.0f,%.0f R=%.0f) | 存活 §e%d",
            mStr, ticksRemaining / 20, isRespawnAllowed() ? (isKeepInventoryActive() ? "§a开启(保物)" : "§a开启") : "§c关闭(掉落)",
            curX, curZ, curR, nextX, nextZ, nextR, countAlivePlayers(server)
        );
    }
}
