package pvp.lumenstaff;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

/** All combat runs on the logical server; visuals are not entities and cannot apply damage. */
public final class Spells {
    private static final Map<UUID,State> states=new HashMap<>();
    // Use monotonic server-overworld game time across dimensions, never player/world day time.
    private static final Map<UUID,Clock> clocks=new HashMap<>();
    private static final class Clock {
        final long[] readyAt=new long[4];
        long lastPulse=Long.MIN_VALUE/2;
        boolean expired(long now){return now-lastPulse>80 && Arrays.stream(readyAt).allMatch(x->x<now);}
    }
    private static int serial=1;
    private static int id(){return serial++;}
    private Spells(){}
    private static final class Orb {
        final int id=id(),slot;
        Vec3 pos,vel=Vec3.ZERO;
        LivingEntity lock; long nextScan;
        Orb(int slot,Vec3 pos){this.slot=slot;this.pos=pos;}
    }
    private static final class Dragon {
        final int id=id(); final long born;
        Vec3 head,vel; List<Vec3> spine;
        final Map<UUID,Long> nextHit=new HashMap<>();
        Dragon(long now,Vec3 head,Vec3 look){born=now;this.head=head;vel=look.scale(.38);spine=StaffRules.body(head,List.of(),look);}
    }
    private static final class State {
        final ResourceKey<Level> dim; long holdUntil=-1;
        final Clock clock;
        final long[] lastKey={-1,-1,-1,-1};
        long lastSeen,lastBeamTick=-1000,orbBirth,sealBirth;
        long fxTick=Long.MIN_VALUE; int fxCount;
        int beamId,sealId; Vec3 seal; double sealRadius;
        final List<Orb> orbs=new ArrayList<>(8); Dragon wyrm;
        State(ServerPlayer p,long now){this.dim=p.level().dimension();lastSeen=now;clock=clocks.computeIfAbsent(p.getUUID(),key->new Clock());}
    }
    private static boolean held(ServerPlayer p){
        return StaffHand.active(p);
    }
    private static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
    private static State state(ServerPlayer p,long tick){
        var existing=states.get(p.getUUID());
        if(existing!=null&&(!existing.dim.equals(p.level().dimension()))){
            clear(p.server,existing,p);states.remove(p.getUUID());existing=null;
        }
        if(existing==null){existing=new State(p,tick);states.put(p.getUUID(),existing);}
        existing.lastSeen=tick;return existing;
    }
    private static void sound(ServerLevel l,Vec3 at,SoundEvent s,float volume,float pitch){
        l.playSound(null,at.x,at.y,at.z,s,SoundSource.PLAYERS,volume,pitch);
    }
    private static void send(ServerLevel l,ServerPlayer owner,int kind,int id,int life,List<Vec3> points){
        var msg=new FxPacket(kind,id,points,life,owner.getId(),l.getGameTime());
        for(var viewer:l.players()){
            boolean visible=viewer==owner||kind==7;
            if(!visible&&!points.isEmpty()){
                Vec3 a=points.get(0),p=viewer.position();
                if(kind==4||kind==5) visible=Math.hypot(p.x-a.x,p.z-a.z)<=112;
                else if(kind==1&&points.size()==2){
                    Vec3 d=points.get(1).subtract(a);
                    double t=Math.max(0,Math.min(1,p.subtract(a).dot(d)/Math.max(d.lengthSqr(),1e-12)));
                    visible=p.distanceToSqr(a.add(d.scale(t)))<112*112;
                } else visible=p.distanceToSqr(a)<112*112;
            }
            if(visible)StaffNet.queue(viewer,msg);
        }
    }
    private static void remove(ServerLevel l,ServerPlayer p,int id){if(id!=0)send(l,p,7,id,0,List.of());}
    private static void clear(MinecraftServer server,State s,ServerPlayer owner){
        var level=server.getLevel(s.dim);
        if(level!=null){
            remove(level,owner,s.beamId);remove(level,owner,s.sealId);
            for(Orb o:s.orbs)remove(level,owner,o.id);
            if(s.wyrm!=null)remove(level,owner,s.wyrm.id);
        }
        s.beamId=0;s.sealId=0;s.seal=null;s.orbs.clear();s.wyrm=null;
    }
    public static void stopBeam(ServerPlayer p){
        var s=states.get(p.getUUID());
        if(s!=null&&s.beamId!=0){var l=p.server.getLevel(s.dim); if(l!=null)remove(l,p,s.beamId);s.beamId=0;}
    }
    /** Also callable by the common guard on its authoritative start tick. */
    public static void interruptForGuard(ServerPlayer p){var s=states.get(p.getUUID());if(s!=null){s.holdUntil=-1;stopBeam(p);}}
    public static void hold(ServerPlayer p,boolean down){
        if(!down||GuardAccess.blocksBeam(p)){interruptForGuard(p);return;}
        if(!held(p)||p.isUsingItem()||!BattleAccess.canCast(p))return;
        var s=state(p,now(p));s.holdUntil=now(p)+9;
        beam(p); // immediate first pulse; all repeats share the same server clock
    }
    public static void beam(ServerPlayer p){
        var l=p.serverLevel();long t=now(p);var s=states.get(p.getUUID());
        if(GuardAccess.blocksBeam(p)){interruptForGuard(p);return;}
        if(s==null||s.holdUntil<t||p.isUsingItem()||!held(p)||!BattleAccess.canCast(p)){stopBeam(p);return;}
        if(s.lastBeamTick==t)return;
        s.lastBeamTick=t;
        boolean start=s.beamId==0;
        if(start)s.beamId=id();
        boolean pulse=t-s.clock.lastPulse>=Tuning.BEAM_PERIOD.get();
        if(!start&&!pulse&&(t&1)!=0)return;
        Vec3 from=p.getEyePosition(), dir=p.getLookAngle();
        var hit=SpellGeometry.trace(l,p,from,dir,Tuning.BEAM_RANGE.get());
        if(start||(t&1)==0)send(l,p,1,s.beamId,8,List.of(from,hit.point()));
        if(!pulse)return;
        s.clock.lastPulse=t; // bound damage frequency across release/re-press, without an item cooldown
        for(var foe:l.getEntitiesOfClass(LivingEntity.class,new AABB(from,hit.point()).inflate(StaffRules.BEAM_RADIUS+.01))){
            if(foe==p||!SpellGeometry.beamHits(from,hit.point(),foe.getBoundingBox(),StaffRules.BEAM_RADIUS,hit.hit()))continue;
            if(!BattleAccess.target(p,foe))continue;
            // Prevent a radius-1 ray rolling around an adjacent full wall.
            if(!visible(l,p,from,foe.getBoundingBox().getCenter())&&!visible(l,p,from,foe.getEyePosition()))continue;
            float before=foe.getHealth()+foe.getAbsorptionAmount();
            if(BattleAccess.damage(p,foe,Tuning.BEAM_DMG.get().floatValue()) && foe.getHealth()+foe.getAbsorptionAmount()<before)
                hitFx(p,s,t,foe,from,hit.point());
        }
    }
    private static void hitFx(ServerPlayer p,State s,long t,LivingEntity foe,Vec3 from,Vec3 to){
        Vec3 direction=to.subtract(from);var box=foe.getBoundingBox();Vec3 mid=box.getCenter();
        double u=Math.min(1,Math.max(0,mid.subtract(from).dot(direction)/Math.max(1e-9,direction.lengthSqr())));
        Vec3 onRay=from.add(direction.scale(u));
        // Exact entry for direct hits; for radius-only grazes clamp the ray to the target's surface.
        Vec3 center=box.clip(from,to).orElseGet(()->new Vec3(
            Math.max(box.minX,Math.min(box.maxX,onRay.x)),Math.max(box.minY,Math.min(box.maxY,onRay.y)),
            Math.max(box.minZ,Math.min(box.maxZ,onRay.z)))).subtract(direction.normalize().scale(.055));
        if(s.fxTick!=t){s.fxTick=t;s.fxCount=0;}
        if(s.fxCount>=3)return;
        send(p.serverLevel(),p,12,id(),7,List.of(center,direction.normalize()));
        if(s.fxCount++==0)sound(p.serverLevel(),center,SoundEvents.AMETHYST_BLOCK_HIT,.53f,1.45f);
    }
    private static boolean visible(ServerLevel l,ServerPlayer p,Vec3 from,Vec3 to){
        double dist=from.distanceTo(to);
        if(dist<.01)return true;
        var h=SpellGeometry.trace(l,p,from,to.subtract(from),dist);
        return !h.hit()&&h.point().distanceToSqr(to)<1e-5;
    }
    public static void cast(ServerPlayer p,int k){
        if(k<1||k>3||!held(p)||p.isUsingItem()||!BattleAccess.canCast(p))return;
        var l=p.serverLevel();long t=now(p);var s=state(p,t);
        if(t==s.lastKey[k])return; // Different keys can arrive together after a slow tick.
        s.lastKey[k]=t;
        if(!StaffRules.ready(t,s.clock.readyAt[k])){
            sync(p);p.displayClientMessage(Component.translatable("message.lumenstaff.cooldown",(int)Math.ceil((s.clock.readyAt[k]-t)/20d)),true);return;
        }
        var look=StaffRules.flatForward(p.getLookAngle(),p.getYRot());
        if(k==1){
            if(GuardAccess.blocksBeam(p))GuardAccess.cancel(p);
            for(var o:s.orbs)remove(l,p,o.id);
            s.orbs.clear();s.orbBirth=t;
            for(int i=0;i<StaffRules.ORBS;i++){
                var o=new Orb(i,safeSocket(p,look,i));s.orbs.add(o);
                send(l,p,2,o.id,8,List.of(o.pos));
            }
            sound(l,p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.65f,1.18f);
        }else if(k==2){
            var ground=SpellGeometry.trace(l,p,p.getEyePosition(),p.getLookAngle(),Double.POSITIVE_INFINITY);
            if(!ground.ground()||!BattleAccess.area(l,ground.point())){
                p.displayClientMessage(Component.translatable("message.lumenstaff.ground"),true);return;
            }
            if(GuardAccess.blocksBeam(p))GuardAccess.cancel(p);
            remove(l,p,s.sealId);s.seal=ground.point();s.sealBirth=t;s.sealId=id();s.sealRadius=Tuning.SEAL_RADIUS.get();
            send(l,p,4,s.sealId,StaffRules.RUNE_DELAY,List.of(s.seal,new Vec3(s.sealRadius,0,0)));
            sound(l,s.seal,SoundEvents.AMETHYST_BLOCK_RESONATE,.55f,1.0f);
        }else{
            if(GuardAccess.blocksBeam(p))GuardAccess.cancel(p);
            if(s.wyrm!=null)remove(l,p,s.wyrm.id);
            s.wyrm=new Dragon(t,p.getEyePosition().add(look.scale(1.7)).add(0,.7,0),look);
            send(l,p,6,s.wyrm.id,8,s.wyrm.spine);
            sound(l,p.position(),SoundEvents.BEACON_ACTIVATE,.5f,1.35f);
        }
        send(l,p,7+k,id(),24,List.of(p.getEyePosition()));
        s.clock.readyAt[k]=t+Tuning.skillCooldown(k);sync(p);
    }
    static StaffNet.Hud snapshot(ServerPlayer p){
        var c=clocks.get(p.getUUID());int[] a=new int[3];
        if(c!=null)for(int i=0;i<3;i++)a[i]=(int)Math.max(0,Math.min(2400,c.readyAt[i+1]-now(p)));
        return new StaffNet.Hud(a[0],a[1],a[2],Tuning.skillCooldown(1),Tuning.skillCooldown(2),Tuning.skillCooldown(3));
    }
    static void sync(ServerPlayer p){
        if(p.connection!=null && p.server.getPlayerList().getPlayer(p.getUUID())==p)
            StaffNet.NET.send(PacketDistributor.PLAYER.with(()->p),snapshot(p));
    }
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)sync(p);}
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p)sync(p);}
    private static List<LivingEntity> enemies(ServerPlayer p,AABB box){
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,box,e->BattleAccess.target(p,e));
    }
    private static LivingEntity nearest(List<LivingEntity> pool,Vec3 pos,double r){
        double min=r*r;LivingEntity best=null;
        for(var e:pool){
            var d=e.getBoundingBox().getCenter().distanceToSqr(pos);
            if(d<min||(d==min&&(best==null||e.getUUID().compareTo(best.getUUID())<0))){min=d;best=e;}
        }
        return best;
    }
    private static boolean loaded(ServerLevel l,Vec3 v){
        return l.getChunkSource().getChunkNow(((int)Math.floor(v.x))>>4,((int)Math.floor(v.z))>>4)!=null;
    }
    private static Vec3 aim(ServerLevel l,ServerPlayer p,Vec3 origin,LivingEntity e){
        Vec3 mid=e.getBoundingBox().getCenter();
        if(visible(l,p,origin,mid))return mid;
        Vec3 eye=e.getEyePosition();
        return visible(l,p,origin,eye)?eye:null;
    }
    private static Vec3 safeSocket(ServerPlayer p,Vec3 flat,int slot){
        Vec3 eye=p.getEyePosition(), slotPos=StaffRules.socket(eye,flat,slot),v=slotPos.subtract(eye);
        var obstruction=SpellGeometry.trace(p.serverLevel(),p,eye,v,v.length());
        if(!obstruction.hit())return obstruction.point();
        return obstruction.point().subtract(v.normalize().scale(.08));
    }
    private static void orbs(ServerPlayer p,State s,long t){
        var l=p.serverLevel();int age=(int)(t-s.orbBirth);
        var flat=StaffRules.flatForward(p.getLookAngle(),p.getYRot());
        for(var it=s.orbs.iterator();it.hasNext();){
            var o=it.next();
            if(age>108||!loaded(l,o.pos)){remove(l,p,o.id);it.remove();continue;}
            if(age<StaffRules.launchAt(o.slot)){
                o.pos=safeSocket(p,flat,o.slot);
            }else{
                LivingEntity foe=o.lock; Vec3 dest=null;
                if(foe!=null && BattleAccess.target(p,foe) && foe.level()==l && foe.getBoundingBox().getCenter().distanceToSqr(o.pos)<=34*34)
                    dest=aim(l,p,o.pos,foe);
                if(dest==null && (foe!=null || t>=o.nextScan)){
                    foe=null;
                    var candidates=enemies(p,new AABB(o.pos,o.pos).inflate(34.1));
                    candidates.sort(Comparator.<LivingEntity>comparingDouble(e->e.getBoundingBox().getCenter().distanceToSqr(o.pos)).thenComparing(LivingEntity::getUUID));
                    for(var candidate:candidates){
                        if(candidate.getBoundingBox().getCenter().distanceToSqr(o.pos)>34*34)break;
                        Vec3 point=aim(l,p,o.pos,candidate);
                        if(point!=null){foe=candidate;dest=point;break;}
                    }
                    o.nextScan=t+3;
                }
                o.lock=foe;
                if(dest==null)dest=safeSocket(p,flat,o.slot);
                else {
                    Vec3 lead=foe.getDeltaMovement().scale(Math.min(3.5,o.pos.distanceTo(dest)/.83));
                    if(lead.lengthSqr()>1.44)lead=lead.normalize().scale(1.2);
                    if(lead.lengthSqr()>.001 && visible(l,p,o.pos,dest.add(lead)))dest=dest.add(lead);
                }
                Vec3 diff=dest.subtract(o.pos);
                boolean hover=foe==null&&diff.lengthSqr()<.18;
                o.vel=hover?Vec3.ZERO:StaffRules.steer(o.vel,diff,foe==null?.48:.76,Math.min(diff.length(),foe==null?.28:.83));
                var end=o.pos.add(o.vel);
                if(!loaded(l,end)||!BattleAccess.area(l,end)){remove(l,p,o.id);it.remove();continue;}
                var wall=SpellGeometry.trace(l,p,o.pos,o.vel,o.vel.length());
                boolean burst=wall.hit();
                Vec3 validEnd=burst?wall.point():end;
                var foes=enemies(p,new AABB(o.pos,validEnd).inflate(Math.max(.60,Tuning.ORB_RADIUS.get())+.01));
                for(var e:foes){
                    if(SpellGeometry.beamHits(o.pos,validEnd,e.getBoundingBox(),.58,burst)){burst=true;break;}
                }
                o.pos=validEnd;
                if(burst){
                    remove(l,p,o.id);send(l,p,3,id(),9,List.of(o.pos,new Vec3(Tuning.ORB_RADIUS.get(),0,0)));
                    // No vanilla explosion, fire, knockback, terrain damage or friendly fire.
                    for(var e:foes)if(SpellGeometry.capsule(o.pos,o.pos,e.getBoundingBox(),Tuning.ORB_RADIUS.get())
                        &&visible(l,p,o.pos.add(o.vel.normalize().scale(-.035)),e.getBoundingBox().getCenter()))
                        {
                        float before=e.getHealth()+e.getAbsorptionAmount();
                        if(BattleAccess.damage(p,e,Tuning.ORB_DMG.get().floatValue()) && e.getHealth()+e.getAbsorptionAmount()<before)
                            hitFx(p,s,t,e,o.pos,e.getBoundingBox().getCenter());
                    }
                    sound(l,o.pos,SoundEvents.AMETHYST_BLOCK_BREAK,.35f,1.4f);it.remove();continue;
                }
            }
            if((age&1)==0)send(l,p,2,o.id,8,List.of(o.pos));
        }
    }
    private static void seal(ServerPlayer p,State s,long t){
        if(s.seal==null)return;
        if(t-s.sealBirth==5)send(p.serverLevel(),p,4,s.sealId,6,List.of(s.seal,new Vec3(s.sealRadius,0,0)));
        if(!StaffRules.armed(t,s.sealBirth,StaffRules.RUNE_DELAY))return;
        Vec3 center=s.seal;var l=p.serverLevel();
        remove(l,p,s.sealId);s.seal=null;s.sealId=0;
        if(!loaded(l,center)||!BattleAccess.area(l,center))return;
        // Removing the actual ground during the warning dissipates the seal.
        var floor=SpellGeometry.trace(l,p,center.add(0,.12,0),new Vec3(0,-1,0),.25);
        if(!floor.ground()||Math.abs(floor.point().y-center.y)>.02)return;
        send(l,p,5,id(),10,List.of(center,new Vec3(s.sealRadius,0,0)));
        // Some modded entity indexes iterate every Y section, even empty ones.
        var box=new AABB(center.x-s.sealRadius,center.y,center.z-s.sealRadius,
                         center.x+s.sealRadius,center.y+SpellGeometry.SEAL_HEIGHT,center.z+s.sealRadius);
        for(var e:enemies(p,box))if(SpellGeometry.intersectsColumn(center,s.sealRadius,e.getBoundingBox()))
            BattleAccess.damage(p,e,Tuning.SEAL_DMG.get().floatValue());
        sound(l,center,SoundEvents.TRIDENT_THUNDER,.55f,1.35f);
    }
    private static void dragon(ServerPlayer p,State s,long t){
        var d=s.wyrm;if(d==null)return;
        var l=p.serverLevel();int age=(int)(t-d.born);
        if(age>=150){remove(l,p,d.id);s.wyrm=null;return;}
        var foes=enemies(p,new AABB(d.head,d.head).inflate(40.1));
        var foe=nearest(foes,d.head,40);
        double a=age*.085;
        Vec3 destination=foe!=null?foe.getBoundingBox().getCenter():p.position().add(4*Math.cos(a),3+.7*Math.sin(a*.6),4*Math.sin(a));
        d.vel=StaffRules.steer(d.vel,destination.subtract(d.head),foe==null?.22:.42,foe==null?.40:.65);
        Vec3 next=d.head.add(d.vel);
        if(!loaded(l,next)||!BattleAccess.area(l,next)){remove(l,p,d.id);s.wyrm=null;return;}
        var old=d.spine;d.head=next;d.spine=StaffRules.body(next,old,d.vel);
        // Fixed-length spine, sweep moving head, and one shared per-enemy clock across all 10 links.
        for(var e:foes){
            UUID uid=e.getUUID(); if(!StaffRules.ready(t,d.nextHit.getOrDefault(uid,0L)))continue;
            var box=e.getBoundingBox();
            boolean hit=SpellGeometry.capsule(old.get(0),next,box,.66);
            for(int i=1;!hit&&i<d.spine.size();i++)
                hit=SpellGeometry.capsule(d.spine.get(i-1),d.spine.get(i),box,.68-.036*i);
            if(hit){
                d.nextHit.put(uid,t+Tuning.DRAGON_PERIOD.get());
                if(BattleAccess.damage(p,e,Tuning.DRAGON_DMG.get().floatValue()))
                    send(l,p,3,id(),7,List.of(e.getBoundingBox().getCenter(),new Vec3(.95,0,0)));
            }
        }
        if((age&1)==0)send(l,p,6,d.id,8,d.spine);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        MinecraftServer server=event.getServer();
        long clockNow=server.overworld().getGameTime();
        if(clockNow%200==0)clocks.entrySet().removeIf(e->!states.containsKey(e.getKey())&&e.getValue().expired(clockNow));
        // Cooldowns outlive active spells, including after death and changing dimension.
        for(var entry:clocks.entrySet()){
            for(long end:entry.getValue().readyAt){
                if(end>0 && (end==clockNow || (end>clockNow && clockNow%20==0))){
                    var owner=server.getPlayerList().getPlayer(entry.getKey());
                    if(owner!=null)sync(owner);
                    break;
                }
            }
        }
        for(var entry:new ArrayList<>(states.entrySet())){
            var s=entry.getValue();var p=server.getPlayerList().getPlayer(entry.getKey());
            if(p==null||!s.dim.equals(p.level().dimension())||!BattleAccess.canCast(p)){
                clear(server,s,p);states.remove(entry.getKey(),s);continue;
            }
            tickOwner(p,s,now(p));
        }
    }
    private static void tickOwner(ServerPlayer p,State s,long t){
        if(!held(p)){s.holdUntil=-1;clear(p.server,s,p);}
        else{
            if(GuardAccess.blocksBeam(p))interruptForGuard(p);
            else if(s.holdUntil>=t && !p.isUsingItem())beam(p);else if(s.beamId!=0)stopBeam(p);
            if(!s.orbs.isEmpty()||s.seal!=null||s.wyrm!=null){
                if(!s.orbs.isEmpty())orbs(p,s,t);seal(p,s,t);dragon(p,s,t);s.lastSeen=t;
            }
        }
        if(s.beamId==0&&s.orbs.isEmpty()&&s.seal==null&&s.wyrm==null&&t-s.lastSeen>2420)
            states.remove(p.getUUID(),s);
    }
    @SubscribeEvent public static void noVanillaHit(net.minecraftforge.event.entity.player.AttackEntityEvent e){
        if(StaffHand.active(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent public static void noVanillaMining(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e){
        if(StaffHand.active(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST) public static void flush(TickEvent.ServerTickEvent e){if(e.phase==TickEvent.Phase.END)StaffNet.flush(e.getServer());}
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)end(p);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p){end(p);sync(p);}
    }
    @SubscribeEvent public static void die(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer p)end(p);
    }
    private static void end(ServerPlayer p){
        State state=states.remove(p.getUUID());if(state!=null)clear(p.server,state,p);
    }
    @SubscribeEvent public static void shutdown(ServerStoppedEvent e){states.clear();clocks.clear();StaffNet.reset();serial=1;}
}
