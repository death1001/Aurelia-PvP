package pvp.pvpbattle;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** A single server-authoritative adjudication per live raid. No independent hit-point ledger. */
@Mod.EventBusSubscriber(modid="pvpbattle")
public final class Judgment {
    public static final UUID HP_TOKEN=UUID.fromString("1f7d09cd-f108-49af-bd74-37d82c6e98f4");
    private static final int QUIET=1200, DURATION=1200;
    private static final TicketType<ChunkPos> TICKET=TicketType.create("aurelia_judgment",Comparator.comparingLong(ChunkPos::toLong));
    private static UUID round;
    private static long due;private static boolean waitingForCandidate;
    private static Duel duel;
    private static boolean transferring;
    private static UUID executing;
    private static final Map<UUID,JudgmentJournal.Return> lastOutside=new HashMap<>();
    private Judgment(){}
    record Room(AABB shell,AABB inside,Vec3 king,Vec3 hunter) {
        static Room current(){
            var b=PvpBattleConfig.JUDGMENT_BOUNDS.get();var s=PvpBattleConfig.JUDGMENT_SPAWNS.get();
            if(b.size()!=12||s.size()!=6)throw new IllegalArgumentException("royal judgment coordinate list lengths");
            for(double v:b)if(!Double.isFinite(v))throw new IllegalArgumentException("nonfinite judgment bounds");
            for(double v:s)if(!Double.isFinite(v))throw new IllegalArgumentException("nonfinite judgment spawn");
            AABB shell=new AABB(b.get(0),b.get(1),b.get(2),b.get(3),b.get(4),b.get(5));
            AABB inside=new AABB(b.get(6),b.get(7),b.get(8),b.get(9),b.get(10),b.get(11));
            Vec3 k=new Vec3(s.get(0),s.get(1),s.get(2)),h=new Vec3(s.get(3),s.get(4),s.get(5));
            if(!shell.contains(inside.getCenter())||inside.getXsize()<8||inside.getZsize()<8||inside.getYsize()<3||!inside.contains(k.add(0,1,0))||!inside.contains(h.add(0,1,0))||k.distanceTo(h)<4)throw new IllegalArgumentException("invalid royal judgment room");
            return new Room(shell,inside,k,h);
        }
        boolean contains(Entity e){return e.level().dimension()==Level.OVERWORLD&&shell.intersects(e.getBoundingBox());}
        boolean usable(ServerPlayer p){return p.serverLevel().dimension()==Level.OVERWORLD&&shell.deflate(.05).contains(p.position().add(0,.5,0))&&p.serverLevel().noCollision(p,p.getBoundingBox());}
        ChunkPos chunk(){return new ChunkPos(BlockPos.containing(inside.getCenter()));}
    }
    static final class Duel {
        final UUID king,hunter;final String hunterName;final Room room;final long end;final ChunkPos ticket;
        boolean kingDefeated, executingTimeout, settling;
        Duel(ServerPlayer k, ServerPlayer h,Room room,long now){king=k.getUUID();hunter=h.getUUID();hunterName=h.getScoreboardName();this.room=room;end=now+DURATION;ticket=room.chunk();}
        boolean member(UUID id){return king.equals(id)||hunter.equals(id);}
    }
    private static Room room(){return duel==null?Room.current():duel.room;}
    static boolean protectedArea(ServerLevel w,Vec3 p){try{return w.dimension()==Level.OVERWORLD&&room().shell.contains(p);}catch(RuntimeException e){return false;}}
    static boolean participant(UUID id){return duel!=null&&duel.member(id);}
    static boolean odmLocked(ServerPlayer p){
        return participant(p.getUUID()) && (transferring||duel.settling||duel.kingDefeated||duel.executingTimeout);
    }
    public static boolean kingInDuel(UUID id){return duel!=null&&duel.king.equals(id);}
    static float[] outsideVitals(ServerPlayer k,UUID viewer){if(!kingInDuel(k.getUUID())||participant(viewer))return null;var r=JudgmentJournal.get(k.server).get(k.getUUID());return r==null?null:new float[]{r.hp(),r.maxHp()};}
    static boolean split(UUID a,UUID b){return duel!=null&&duel.member(a)!=duel.member(b);}
    static boolean eligible(ServerPlayer p,RaidRound raid){return p!=null&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isCreative()&&!p.hasDisconnected()&&p.serverLevel()==p.server.overworld()&&raid.side(p.getUUID())!=0&&!BattleManager.isEliminated(p.getUUID());}
    static void startClock(RaidRound raid,MinecraftServer s){round=raid.token();waitingForCandidate=false;due=s.overworld().getGameTime()+QUIET;}
    static long warningEnd(ServerPlayer king,RaidRound raid){
        if(raid==null||duel!=null||waitingForCandidate||!raid.king().equals(king.getUUID())||!eligible(king,raid)||king.isPassenger()||king.isSleeping())return 0;
        long now=king.server.overworld().getGameTime(),left=due-now;if(left<0||left>200||due==0)return 0;
        return king.server.getPlayerList().getPlayers().stream().anyMatch(h->h!=king&&eligible(h,raid)&&raid.side(h.getUUID())==2&&!h.isPassenger()&&!h.isSleeping()&&!protectedArea(h.serverLevel(),h.position()))?due:0;
    }
    static boolean actualDamage(ServerPlayer victim,DamageSource source,float lost,RaidRound raid){
        if(raid==null||lost<=0||!Float.isFinite(lost)||!raid.king().equals(victim.getUUID()))return false;
        UUID a=RaidDamage.responsible(source);if(a==null||raid.relation(a,victim.getUUID())!=-1||BattleManager.isEliminated(a))return false;
        ServerPlayer p=victim.server.getPlayerList().getPlayer(a);if(!eligible(p,raid))return false;
        if(duel==null){boolean clear=warningEnd(victim,raid)!=0;due=victim.server.overworld().getGameTime()+QUIET;waitingForCandidate=false;return clear;}return false;
    }
    /** Damage has already passed invulnerability, mitigation & cancel checks. Prevent a duel-only loss from becoming a real death. */
    static float protectHealth(ServerPlayer victim,float requested){
        if(!kingInDuel(victim.getUUID()))return requested;
        if(duel.kingDefeated||duel.settling)return Math.max(1,victim.getHealth());
        if(requested<=0){duel.kingDefeated=true;return 1f;}
        return requested;
    }
    static ServerPlayer executionKing(ServerPlayer p){return executing!=null&&executing.equals(p.getUUID())&&duel!=null?p.server.getPlayerList().getPlayer(duel.king):null;}
    static void tick(MinecraftServer s,RaidRound raid){
        long now=s.overworld().getGameTime();if(!raid.token().equals(round))startClock(raid,s);
        var k=s.getPlayerList().getPlayer(raid.king());
        if(duel==null){
            if(now<due||!eligible(k,raid)||k.isPassenger()||k.isSleeping())return;
            var candidates=s.getPlayerList().getPlayers().stream().filter(p->p!=k&&eligible(p,raid)&&raid.side(p.getUUID())==2&&!p.isPassenger()&&!p.isSleeping()&&!protectedArea(p.serverLevel(),p.position())).toList();
            if(candidates.isEmpty()){waitingForCandidate=true;due=now+20;return;}
            if(waitingForCandidate){waitingForCandidate=false;due=now+200;return;}
            var h=candidates.get(s.overworld().random.nextInt(candidates.size()));
            try{begin(s,k,h,raid,now);}catch(RuntimeException|LinkageError e){LogUtils.getLogger().error("Royal judgment could not start; returning both players",e);abort(s);due=now+QUIET;}
            return;
        }
        Duel x=duel;var h=s.getPlayerList().getPlayer(x.hunter);
        boolean kingOut=BattleManager.isEliminated(x.king),hunterOut=BattleManager.isEliminated(x.hunter);
        // If both sides become invalid in the same authoritative tick, settle only once.
        if(kingOut||hunterOut||x.kingDefeated){
            if(x.kingDefeated&&!kingOut)finish(s,raid,"§a"+x.hunterName+" 击败君王","§f裁决胜利 · 双方归位，君王恢复外部生命");
            else if(kingOut&&hunterOut)finish(s,raid,"§7王权裁决 · 双方退场","§f本局按既有淘汰规则结算");
            else if(kingOut)finish(s,raid,"§a"+x.hunterName+" 结束裁决","§f君王已退出本局");
            else if(h==null)finish(s,raid,"§c"+x.hunterName+" 离线淘汰","§f超出本局断线保护期限 · 永久淘汰");
            else if(h.isAlive())finish(s,raid,"§c"+x.hunterName+" 退出裁决","§f正式对局永久淘汰");
            else finish(s,raid,"§c"+x.hunterName+" 被君王击败","§f正式对局永久淘汰");
            return;
        }
        if(now>=x.end){
            // Offline monarch cannot win by refusing a fight; normal disconnect timeout also ends the trial.
            if(k==null){BattleManager.judgmentForfeit(s,x.king);if(h==null)BattleManager.judgmentForfeit(s,x.hunter);finish(s,raid,"§7王权裁决 · 君王离线超时","§f按对局断线淘汰规则结算");return;}
            x.executingTimeout=true;
            if(h!=null&&h.isAlive()){
                executing=x.hunter;try{h.kill();}finally{executing=null;}
                // A third-party death veto must not create an immortal live contestant or rerun execution.
                if(!BattleManager.isEliminated(x.hunter))BattleManager.judgmentForfeit(s,x.hunter);
            }else BattleManager.judgmentForfeit(s,x.hunter);
            finish(s,raid,"§4"+x.hunterName+" 被处决","§c王权裁决超时 · 正式对局永久淘汰");return;
        }
        if(now%20==0){int seconds=(int)((x.end-now+19)/20);if(k!=null)k.displayClientMessage(Component.literal("§6王权裁决 §f剩余 "+seconds+" 秒 §8| §c君王伤害 ×2"),true);if(h!=null)h.displayClientMessage(Component.literal("§6王权裁决 §f剩余 "+seconds+" 秒 §8| §c超时处决"),true);}
    }
    private static void begin(MinecraftServer s,ServerPlayer k,ServerPlayer h,RaidRound raid,long now){
        Room r=Room.current();Duel x=new Duel(k,h,r,now);ServerLevel w=s.overworld();
        w.getChunkSource().addRegionTicket(TICKET,x.ticket,2,x.ticket);duel=x;
        // Validate physical floor, clearance and two spawn points before saving or teleporting.
        for(Vec3 p:List.of(r.king,r.hunter)){BlockPos b=BlockPos.containing(p);w.getChunk(b);if(!w.getBlockState(b.below()).isFaceSturdy(w,b.below(),net.minecraft.core.Direction.UP)||!w.noCollision(k,k.getDimensions(Pose.STANDING).makeBoundingBox(p)))throw new IllegalStateException("royal judgment room floor missing or obstructed: "+p);}
        JudgmentJournal.get(s).begin(s,k,h);
        k.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(HP_TOKEN,"aurelia.judgment.max_health",100,AttributeModifier.Operation.ADDITION));
        if(Math.abs(k.getMaxHealth()-100)>.01f)throw new IllegalStateException("royal judgment health override unavailable");
        k.setHealth(100);k.setAbsorptionAmount(0);
        teleport(k,w,r.king,-90,0);teleport(h,w,r.hunter,90,0);
        fullStamina(h);h.setHealth(h.getMaxHealth());h.getFoodData().setFoodLevel(20);h.getFoodData().setSaturation(20);h.getFoodData().setExhaustion(0);
        announce(s,raid,"§6王权裁决 · "+x.hunterName+" 被征召","§f双方入殿 · 60秒 · 君王100生命 · 君王伤害×2");
        BattleManager.scheduleSyncNextTick();
    }
    private static void fullStamina(ServerPlayer p){
        if(!ModList.get().isLoaded("epicfight"))return;
        try{Class<?> pc=Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch"),cc=Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
            Object patch=cc.getMethod("getEntityPatch",Entity.class,Class.class).invoke(null,p,pc);
            if(patch==null)throw new IllegalStateException("no Epic Fight player patch");
            float max=((Number)pc.getMethod("getMaxStamina").invoke(patch)).floatValue();pc.getMethod("setStamina",float.class).invoke(patch,max);pc.getMethod("setStaminaRegenAwaitTicks",int.class).invoke(patch,0);
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Epic Fight stamina restore failed",e);}
    }
    static void teleport(ServerPlayer p,ServerLevel w,Vec3 v,float yaw,float pitch){
        transferring=true;try{p.stopRiding();if(p.isSleeping())p.stopSleepInBed(true,true);p.setCamera(p);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.teleportTo(w,v.x,v.y,v.z,yaw,pitch);p.resetFallDistance();if(p.serverLevel()!=w||p.position().distanceToSqr(v)>.04)throw new IllegalStateException("judgment teleport vetoed or redirected");}finally{transferring=false;}
    }
    private static void finish(MinecraftServer s,RaidRound raid,String title,String subtitle){
        Duel x=duel;if(x==null||x.settling)return;x.settling=true;executing=null;due=s.overworld().getGameTime()+QUIET;waitingForCandidate=false;
        try{recoverAll(s,x);}
        finally{duel=null;s.overworld().getChunkSource().removeRegionTicket(TICKET,x.ticket,2,x.ticket);}
        announce(s,raid,title,subtitle);BattleManager.scheduleSyncNextTick();
    }
    static void abort(MinecraftServer s){Duel x=duel;if(x!=null){x.settling=true;executing=null;try{recoverAll(s,x);}finally{duel=null;s.overworld().getChunkSource().removeRegionTicket(TICKET,x.ticket,2,x.ticket);}}round=null;due=0;waitingForCandidate=false;lastOutside.clear();}
    private static void recoverAll(MinecraftServer s,Duel x){for(UUID id:List.of(x.king,x.hunter)){ServerPlayer p=s.getPlayerList().getPlayer(id);if(p!=null&&p.isAlive())try{JudgmentJournal.get(s).recover(p);}catch(RuntimeException e){LogUtils.getLogger().error("Judgment recovery deferred for {}",id,e);}}}
    static Vec3 hall(){return new Vec3(ArenaBounds.HALL_SPAWN_X,ArenaBounds.HALL_SPAWN_Y,ArenaBounds.HALL_SPAWN_Z);}
    static boolean recoverLogin(ServerPlayer p){
        if(participant(p.getUUID())&&!BattleManager.isEliminated(p.getUUID())){
            if(!duel.room.usable(p))teleport(p,p.server.overworld(),duel.king.equals(p.getUUID())?duel.room.king:duel.room.hunter,duel.king.equals(p.getUUID())?-90:90,0);
            if(kingInDuel(p.getUUID())&&p.getAttribute(Attributes.MAX_HEALTH).getModifier(HP_TOKEN)==null)p.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(HP_TOKEN,"aurelia.judgment.max_health",100,AttributeModifier.Operation.ADDITION));
            p.sendSystemMessage(Component.literal("§6王权裁决仍在进行 · 剩余 "+Math.max(0,(duel.end-p.server.overworld().getGameTime()+19)/20)+" 秒"));return false;
        }
        boolean restored=JudgmentJournal.get(p.server).recover(p);
        if(!restored){
            p.getAttribute(Attributes.MAX_HEALTH).removeModifier(HP_TOKEN);
            // A stale/eliminated return is never a resurrection. Move a body stranded in the cell to the hall, not world spawn.
            if(p.isAlive()&&protectedArea(p.serverLevel(),p.position()))teleport(p,p.server.overworld(),JudgmentJournal.safe(p.server.overworld(),p,hall()),p.getYRot(),p.getXRot());
        }
        return restored;
    }
    // Forge respawn fires while the newly constructed connection/player is still being positioned. Preserve the journal and let the live player tick recover safely.
    static boolean recoverRespawn(ServerPlayer p){
        var j=JudgmentJournal.get(p.server);
        if(!j.pending(p))return false;
        if(BattleManager.isEliminated(p.getUUID())||p.isSpectator()||BattleManager.judgmentRound()==null){j.recover(p);return false;}
        var r=j.get(p.getUUID());
        if(r!=null&&!java.util.Objects.equals(r.roundId(),BattleManager.judgmentRound())){j.recover(p);return false;}
        return true;
    }
    static void announce(MinecraftServer s,RaidRound raid,String title,String subtitle){for(var p:s.getPlayerList().getPlayers())if(BattleManager.judgmentAudience(p.getUUID(),raid)){
        BattleManager.sendTitle(p,title,subtitle);p.sendSystemMessage(Component.literal(title+" §7| "+subtitle));}}
    static boolean blocked(DamageSource cause,Entity victim){
        if(duel==null)return false;UUID b=RaidDamage.owner(victim),a=RaidDamage.responsible(cause);
        if(b!=null&&b.equals(executing))return false;
        if(b!=null&&duel.member(b))return duel.kingDefeated||duel.settling||a==null||!duel.member(a);
        return a!=null&&duel.member(a);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void damage(LivingDamageEvent e){
        if(duel==null||e.getAmount()<=0)return;
        if(blocked(e.getSource(),e.getEntity())){e.setCanceled(true);return;}
        if(e.getEntity() instanceof ServerPlayer p&&duel.hunter.equals(p.getUUID())&&duel.king.equals(RaidDamage.responsible(e.getSource())))e.setAmount(e.getAmount()*2f);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void death(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&kingInDuel(p.getUUID())&&!duel.settling&&!BattleManager.isEliminated(p.getUUID())){e.setCanceled(true);p.setHealth(1);duel.kingDefeated=true;}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void mode(PlayerEvent.PlayerChangeGameModeEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&BattleManager.raidActive()&&BattleManager.isEliminated(p.getUUID())&&e.getNewGameMode()!=GameType.SPECTATOR)e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void dimension(EntityTravelToDimensionEvent e){if(!transferring&&participant(e.getEntity().getUUID()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void teleportEvent(EntityTeleportEvent e){
        if(transferring||!(e.getEntity() instanceof ServerPlayer p))return;
        if(participant(p.getUUID())!=protectedArea(p.serverLevel(),e.getTarget()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void blocks(BlockEvent.BreakEvent e){if(e.getLevel() instanceof ServerLevel w&&(protectedArea(w,Vec3.atCenterOf(e.getPos()))||participant(e.getPlayer().getUUID())))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void place(BlockEvent.EntityPlaceEvent e){if(e.getLevel() instanceof ServerLevel w&&(protectedArea(w,Vec3.atCenterOf(e.getPos()))||(e.getEntity()!=null&&participant(e.getEntity().getUUID()))))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void explode(ExplosionEvent.Detonate e){if(e.getLevel() instanceof ServerLevel w)e.getAffectedBlocks().removeIf(b->protectedArea(w,Vec3.atCenterOf(b)));}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void containment(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||!p.isAlive()||transferring||p.server.getPlayerList().getPlayer(p.getUUID())!=p||p.connection==null)return;
        if(participant(p.getUUID())&&!duel.settling&&!BattleManager.isEliminated(p.getUUID())){
            if(!duel.room.usable(p))teleport(p,p.server.overworld(),duel.king.equals(p.getUUID())?duel.room.king:duel.room.hunter,duel.king.equals(p.getUUID())?-90:90,0);
            return;
        }
        if(p.tickCount%20==0&&JudgmentJournal.get(p.server).pending(p))try{if(JudgmentJournal.get(p.server).recover(p))return;}catch(RuntimeException ex){LogUtils.getLogger().error("Judgment return retry failed for {}",p.getUUID(),ex);return;}
        if(protectedArea(p.serverLevel(),p.position())){
            var saved=lastOutside.get(p.getUUID());ServerLevel w=saved==null?p.server.overworld():p.server.getLevel(saved.dimension());if(w==null)w=p.server.overworld();
            Vec3 pos=saved==null?hall():saved.pos();teleport(p,w,JudgmentJournal.safe(w,p,pos),p.getYRot(),p.getXRot());
        }else if(p.tickCount%5==0)lastOutside.put(p.getUUID(),JudgmentJournal.Return.from(p,false));
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){lastOutside.remove(e.getEntity().getUUID());}
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppingEvent e){abort(e.getServer());}
}
