package pvp.pvpbattle;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import java.util.function.Consumer;
import net.minecraft.world.damagesource.DamageSource;
import com.mojang.logging.LogUtils;

/**
 * Public server-side opt-in API, version 1. No gameplay changes. Mods can use an optional
 * dependency and call only if pvpbattle is loaded. Never expose it as a C2S command.
 */
public final class CombatReadability {
    public static final int API_VERSION=1;
    public static Set<String> capabilities(){return Set.of("danger-v1","damage-label-v1","hit-scope-v1","result-v1","settlement-v1");}
    public record Skill(ResourceLocation id,String label,int color){}
    private static final Map<ResourceLocation,Skill> skills=new HashMap<>();
    private static final Map<ResourceLocation,ResourceLocation> damageKinds=new HashMap<>();
    private static final ThreadLocal<Deque<Attribution>> hits=ThreadLocal.withInitial(ArrayDeque::new);
    private record Attribution(UUID attacker,UUID target,ResourceLocation skill){}
    private static final LinkedHashMap<Integer,Warning> live=new LinkedHashMap<>();
    private static int sequence;
    private static final Set<String> warned=new HashSet<>();
    static {
        for(String[] row:new String[][]{
            {"aureliadodge","directional_dodge","方向闪避"},{"epicfight","guard","格挡"},{"epicfight","dodge","闪身"},
            {"excalibur","instinct_guard","直感格挡"},{"captainamerica","shield_wall","盾墙"},
            {"saiyan","ascension_protection","进阶保护"},{"classskills","fall_protection","轻身护落"},
            {"eclipseking","royal_immunity","君王抗性"}})
            register(new Skill(new ResourceLocation(row[0],row[1]),row[2],0x95dbef));
    }
    private CombatReadability(){}
    public static synchronized boolean register(Skill skill){
        if(skill==null||skill.id()==null||skill.label()==null||skill.label().isBlank()||skill.label().length()>48||skill.label().contains("§")||skills.size()>=2048&&!skills.containsKey(skill.id()))return false;
        if(skill.label().codePoints().anyMatch(Character::isISOControl))return false;
        Skill prior=skills.putIfAbsent(skill.id(),skill);return prior==null||prior.equals(skill);
    }
    public static synchronized boolean bindDamage(ResourceLocation damageType,ResourceLocation skill){
        if(damageType==null||!skills.containsKey(skill)||damageKinds.size()>=2048&&!damageKinds.containsKey(damageType))return false;
        var old=damageKinds.putIfAbsent(damageType,skill);return old==null||old.equals(skill);
    }
    public static synchronized String label(ResourceLocation id){var skill=skills.get(id);return skill==null?null:skill.label();}
    static synchronized int color(ResourceLocation id){var skill=skills.get(id);return skill==null?0xffd668:skill.color();}
    /** Stable registered attribution; does not infer from held equipment or display text. */
    public static ResourceLocation damageSkillId(DamageSource src,LivingEntity victim){
        UUID attacker=src.getEntity()==null?null:src.getEntity().getUUID(),direct=src.getDirectEntity()==null?null:src.getDirectEntity().getUUID();
        for(Attribution a:hits.get())if(a.target.equals(victim.getUUID())&&(a.attacker.equals(attacker)||a.attacker.equals(direct)))return a.skill;
        var key=src.typeHolder().unwrapKey().map(k->k.location()).orElse(null);synchronized(CombatReadability.class){return damageKinds.get(key);}
    }
    public static String damageLabel(DamageSource src,LivingEntity victim){
        UUID attacker=src.getEntity()==null?null:src.getEntity().getUUID();UUID direct=src.getDirectEntity()==null?null:src.getDirectEntity().getUUID();
        for(Attribution a:hits.get()) if(a.target.equals(victim.getUUID())&&(a.attacker.equals(attacker)||a.attacker.equals(direct)))return label(a.skill);
        if(victim instanceof ServerPlayer p){String skill=MagicReadabilityAdapters.contextLabel(src,p);if(skill!=null)return skill;}
        var key=src.typeHolder().unwrapKey().map(k->k.location()).orElse(null);synchronized(CombatReadability.class){return label(damageKinds.get(key));}
    }
    public record Settlement(LivingEntity target,DamageSource source,float health,float absorption,String skill,ServerPlayer owner){}
    private static final Map<ResourceLocation,Consumer<Settlement>> settlementListeners=new LinkedHashMap<>();
    public static synchronized boolean subscribeSettled(ResourceLocation id,Consumer<Settlement> listener){if(id==null||listener==null||settlementListeners.size()>=32)return false;return settlementListeners.putIfAbsent(id,listener)==null;}
    public static synchronized boolean settlementActive(ResourceLocation id){return settlementListeners.containsKey(id);}
    public static void settled(LivingEntity target,DamageSource src,float hp,float absorption){
        if(!Float.isFinite(hp)||!Float.isFinite(absorption)||(hp<=0&&absorption<=0)||!(target.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        String skill=damageLabel(src,target);if(skill==null&&src.getEntity() instanceof CastIdentity c)skill=c.aurelia$knownHit();
        ServerPlayer owner=null;UUID ownerId=RaidDamage.responsible(src);if(ownerId!=null)owner=w.getServer().getPlayerList().getPlayer(ownerId);if(owner==null&&target instanceof ServerPlayer p)owner=MagicReadabilityAdapters.contextOwner(src,p);
        Settlement result=new Settlement(target,src,Math.max(0,hp),Math.max(0,absorption),skill,owner);
        if(MatchStats.collecting(w.getServer()))try{MatchStats.settled(result);}catch(RuntimeException|LinkageError ex){MatchStats.fail(ex);}
        if(target instanceof ServerPlayer p)Recap.settled(p,src,result.health(),result.absorption());
        for(var e:new LinkedHashMap<>(settlementListeners).entrySet())try{e.getValue().accept(result);}catch(RuntimeException|LinkageError ex){failure(e.getKey(),ex);settlementListeners.remove(e.getKey());}
    }
    public interface HitScope extends AutoCloseable { @Override void close(); }
    /** Open immediately around the actual synchronous hurt call, on the logical server, using try-with-resources. */
    public static HitScope hit(Entity attacker,Entity victim,ResourceLocation skill){
        if(attacker==null||victim==null||!(attacker.level() instanceof ServerLevel w)||victim.level()!=w||!w.getServer().isSameThread()||label(skill)==null)return ()->{};
        Attribution a=new Attribution(attacker.getUUID(),victim.getUUID(),skill);var d=hits.get();d.push(a);
        return ()->{d.removeFirstOccurrence(a);if(d.isEmpty())hits.remove();};
    }
    /**
     * Exact, static hit footprint and authoritative tick. The caster's module supplies the same
     * eligibility/visibility as the actual ability, plus explicitly closes on cancellation.
     * The caster and its visible allies may optionally receive attenuated friendly outlines.
     */
    public static Warning begin(Entity caster,ResourceLocation skill,DangerSpec area,long hitTick,
                                Predicate<ServerPlayer> eligible,Predicate<ServerPlayer> friendly){
        if(caster==null||!(caster.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||
                label(skill)==null||area==null||!area.valid()||eligible==null||hitTick<=w.getGameTime()||hitTick-w.getGameTime()>200||live.size()>=128)return null;
        var t=new Warning(w,caster,skill,area,w.getGameTime(),hitTick,--sequence,eligible,friendly);
        live.put(t.seq,t);t.refresh();return t;
    }
    private static boolean nearby(ServerPlayer p,DangerSpec a){if(a.shape()==DangerSpec.Shape.NOTICE)return true;double range=a.radius()+(a.shape()==DangerSpec.Shape.STRIP?a.width():0)+16;double dx=p.getX()-a.x(),dz=p.getZ()-a.z();return a.shape()==DangerSpec.Shape.COLUMN?dx*dx+dz*dz<=range*range:p.distanceToSqr(a.x(),a.y(),a.z())<=range*range;}
    public static Warning beginNotice(Entity caster,ResourceLocation skill,long hitTick,Predicate<ServerPlayer> eligible){return begin(caster,skill,new DangerSpec(DangerSpec.Shape.NOTICE,0,0,0,1,0,0),hitTick,eligible,null);}
    public static final class Warning implements AutoCloseable{
        final ServerLevel world;final Entity caster;final ResourceLocation skill;final DangerSpec area;final long start,hit;
        final int seq;final Predicate<ServerPlayer> eligible,friendly;final Map<UUID,Boolean> audience=new HashMap<>();
        boolean closed;
        private Warning(ServerLevel w,Entity c,ResourceLocation sk,DangerSpec a,long start,long hit,int seq,Predicate<ServerPlayer> eligible,Predicate<ServerPlayer> friendly){
            world=w;caster=c;skill=sk;area=a;this.start=start;this.hit=hit;this.seq=seq;this.eligible=eligible;this.friendly=friendly;
        }
        Danger.Cue cue(boolean ally){return Danger.Cue.skill(caster,seq,start,hit,area,ally,skill);}
        void refresh(){
            if(closed)return;
            if(caster.isRemoved()||!caster.isAlive()||caster.level()!=world||world.getGameTime()>=hit){close();return;}
            var keep=new HashSet<UUID>();
            for(ServerPlayer p:world.players()){
                if(!p.isAlive()||p.isSpectator()||p.isCreative()||!nearby(p,area))continue;
                try{
                    if(!eligible.test(p))continue;
                    boolean ally=friendly!=null&&friendly.test(p);keep.add(p.getUUID());Boolean old=audience.put(p.getUUID(),ally);
                    if(old==null||old!=ally)Danger.send(p,cue(ally));
                }catch(RuntimeException|LinkageError ex){failure(skill,ex);close();return;}
            }
            for(var it=audience.keySet().iterator();it.hasNext();){var id=it.next();if(keep.contains(id))continue;var p=world.getServer().getPlayerList().getPlayer(id);if(p!=null)Danger.send(p,cue(false).off());it.remove();}
        }
        public boolean active(){return !closed;}
        @Override public void close(){
            if(closed)return;closed=true;live.remove(seq);
            for(var id:audience.keySet()){var p=world.getServer().getPlayerList().getPlayer(id);if(p!=null)Danger.send(p,cue(false).off());}audience.clear();
        }
    }
    public static void failure(ResourceLocation id,Throwable e){
        String key=String.valueOf(id)+":"+e.getClass().getName();if(warned.size()<128&&warned.add(key))LogUtils.getLogger().warn("Aurelia readability adapter {} disabled/fallback for {}",id,e.toString());
    }
    static void tick(){for(var x:new ArrayList<>(live.values()))x.refresh();}
    static void reset(){MagicReadabilityAdapters.reset();for(var x:new ArrayList<>(live.values()))x.close();hits.remove();}
    /** Only for positively identified defensive results (not raw failed damage calls). */
    public enum Result { BLOCKED,DODGED,IMMUNE }
    public static void defensive(ServerPlayer target,ResourceLocation skill,Result result){
        if(target==null||result==null||!target.server.isSameThread())return;
        CombatFeedback.defensive(target,result,label(skill));
    }
}






