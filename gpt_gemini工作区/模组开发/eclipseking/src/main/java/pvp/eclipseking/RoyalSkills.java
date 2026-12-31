package pvp.eclipseking;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

/** Cast clocks and hit detection are server-owned. All visual state is derived from compact snapshots. */
@Mod.EventBusSubscriber(modid="eclipseking")
public final class RoyalSkills {
    static final int Q=6,E=7,R=8,F=9,V=10,G=11,DOMAIN=12;
    static final Map<ServerPlayer,Cast> casts=new WeakHashMap<>(), domains=new WeakHashMap<>();
    static final Map<ServerPlayer,Map<UUID,Integer>> ranged=new WeakHashMap<>();
    static final class Cast {
        final int type,start,form;
        final long anchor;
        final UUID id=UUID.randomUUID();
        final ServerLevel level;
        final Vec3 origin,originEye;
        Vec3 pos;
        float yaw;
        int end=-1,regen;
        List<Vec3> points=List.of();
        final Set<UUID> hit=new HashSet<>(), audience=new HashSet<>();
        final Map<UUID,Integer> impacts=new HashMap<>();
        Cast(ServerPlayer p,int k,Regalia r){this(p,k,r,p.position(),0,r.phase(),p.getYRot());}
        Cast(ServerPlayer p,int k,Regalia r,Vec3 center,int offset,int phase,float angle){
            type=k;start=r.time()-offset;form=phase;level=p.serverLevel();anchor=level.getGameTime()-offset;
            origin=center;originEye=center.add(0,p.getEyeHeight(),0);pos=origin;yaw=angle;
        }
    }
    static Cast view(ServerPlayer p){return casts.get(p);}
    static int age(ServerPlayer p,Cast c){return Regalia.of(p).time()-c.start;}
    static boolean rooted(ServerPlayer p){Cast c=view(p);return c!=null && (c.type==F&&age(p,c)<=14||c.type==V&&age(p,c)<12||c.type==G&&age(p,c)<122);}
    static boolean inside(Vec3 a,Vec3 b,double radius,double height){return Math.abs(a.y-b.y)<=height && Math.hypot(a.x-b.x,a.z-b.z)<=radius;}
    static boolean bonus(ServerPlayer p){Cast d=domains.get(p);return d!=null && d.level==p.serverLevel() && age(p,d)>=40 && age(p,d)<280&&inside(d.origin,p.position(),24,12);}
    /** Own only the temporary opt-out tag we created; never clear a pre-existing opt-out. */
    // A paired dodge module calls back only after authoritative validation and resource payment.
    static volatile boolean afterstepHook;
    static boolean hardDodgeLock(ServerPlayer p){var r=Regalia.of(p);var c=view(p);return r.shifting()||c!=null&&c.type==G&&age(p,c)<=122;}
    static void afterstep(ServerPlayer p){
        if(!Transformation.active(p)||hardDodgeLock(p))return;
        var r=Regalia.of(p);var c=view(p);
        if(c!=null)stop(p,c); // stop only pending cast frames, not already released summons, projectiles or domain.
        var m=Halberd.view(p);
        if(m!=null){if(m.type==Halberd.WALL)Halberd.exitWall(r,m);m.type=0;m.last=0;m.nextUntil=-1;m.pending=0;m.pendingSession=null;m.buffered=false;m.landed=false;m.victims.clear();}
        r.interrupt(); // cooldown and sun spent on the original cast are intentionally not refunded.
        r.until("afterstepInput",3);KingSync.broadcast(p,true);
    }
    static void dodgeLock(ServerPlayer p,boolean locked){
        if(!net.minecraftforge.fml.ModList.get().isLoaded("aureliadodge"))return;
        ownedDodgeLock(p,afterstepHook?locked&&hardDodgeLock(p):locked);
    }
    static void ownedDodgeLock(ServerPlayer p,boolean locked){
        var d=Regalia.of(p).d;
        String tag="aureliadodge.disabled";
        if(locked){
            if(!p.getTags().contains(tag)&&p.addTag(tag))d.putBoolean("kingDodgeLock",true);
        }else if(d.getBoolean("kingDodgeLock")){
            p.removeTag(tag);d.remove("kingDodgeLock");
        }
    }
    static boolean canRecast(ServerPlayer p,int kind){
        Cast c=view(p);return c!=null&&kind==c.type&&((kind==E&&age(p,c)>=11&&c.end<0)||(kind==F&&age(p,c)>=14&&age(p,c)<64));
    }
    static boolean blocked(ServerPlayer p,int kind){
        Regalia r=Regalia.of(p);var m=Halberd.view(p);
        return view(p)!=null||r.shifting()||r.open()||r.down()||r.active("action")||r.active("commitEnd")
          ||(m!=null&&m.type!=0)||r.target()>r.phase()||kind==V&&(!Retainers.allowed(p)||Retainers.active(p))||kind==G&&domains.containsKey(p);
    }
    static void input(ServerPlayer p,int kind){
        Regalia r=Regalia.of(p);Cast c=view(p);
        if(c!=null){
            if(kind==E&&c.type==E&&age(p,c)>=11&&c.end<0)finishCharge(p,c,age(p,c));
            else if(kind==F&&c.type==F&&age(p,c)>=14&&age(p,c)<64){r.interrupt();stop(p,c);KingSounds.play(p,KingSounds.VORTEX_CANCEL,.55f,1f);}
            return;
        }
        var m=Halberd.view(p);if(m!=null && m.type!=0)return;
        if(kind==G&&domains.containsKey(p)||kind==V&&!Retainers.ready(p))return;
        if(blocked(p,kind))return;
        if(!r.begin(Regalia.Skill.valueOf("QERFVG".substring(kind-Q,kind-Q+1))))return;
        c=new Cast(p,kind,r);casts.put(p,c);dodgeLock(p,true);send(p,c,false);if(kind==G){Totality.start(c);return;}
        switch(kind){
            case Q -> KingSounds.play(p,KingSounds.STOMP_CHARGE,.84f,1f);
            case E -> KingSounds.play(p,KingSounds.CHARGE_WINDUP,.76f,1f);
            case R -> KingSounds.play(p,KingSounds.SPEAR_CHARGE,.70f,1f);
            case F -> KingSounds.play(p,KingSounds.VORTEX_CHARGE,.80f,1f);
            case V -> KingSounds.play(p,KingSounds.DOMAIN_DECLARE,.82f,1f);
        }
    }
    static final class Trail {
        final ServerLevel level; final List<Vec3> path=new ArrayList<>(); final Map<UUID,Integer> doses=new HashMap<>(),last=new HashMap<>(); final int start;int end;
        Cast residue;
        Trail(Cast c){level=c.level;start=c.start;end=start+51;path.add(c.origin);}
    }
    static final Map<ServerPlayer,Trail> trails=new WeakHashMap<>();
    static void trailTick(ServerPlayer p,Regalia r){
        Trail tr=trails.get(p);if(tr==null)return;
        if(!Halberd.valid(p)||tr.level!=p.serverLevel()||r.time()>=tr.end){trails.remove(p);if(tr.residue!=null)send(p,tr.residue,true);return;}
        if((r.time()-tr.start)%5!=0||tr.path.size()<2)return;
        for(int i=1;i<tr.path.size();i++){
            Vec3 a=tr.path.get(i-1),b=tr.path.get(i),ab=b.subtract(a);double ll=ab.lengthSqr();if(ll<.001)continue;
            var mid=a.add(b).scale(.5);
            if(i%2==1)tr.level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME,mid.x,mid.y+.13,mid.z,2,.45,.08,.45,.012);
            for(var v:candidates(p,mid,2.7,2)){
                Vec3 pos=v.position(),nearest=a.add(ab.scale(Mth.clamp(pos.subtract(a).dot(ab)/ll,0,1)));
                if(!inside(pos,nearest,1.3,1.8)||!visible(p,nearest.add(0,.35,0),pos.add(0,.5,0)))continue;
                UUID id=v.getUUID();int count=tr.doses.getOrDefault(id,0);
                if(count>=2 || tr.last.getOrDefault(id,-100)==r.time())continue;
                burn(p,v);tr.doses.put(id,count+1);tr.last.put(id,r.time());
            }
        }
    }
    static void clear(ServerPlayer p){
        Trail tr=trails.remove(p);if(tr!=null&&tr.residue!=null)send(p,tr.residue,true);Retainers.clear(p);
        Cast c=casts.remove(p),d=domains.remove(p);
        if(c!=null)send(p,c,true);
        if(d!=null)send(p,d,true);
        Regalia r=Regalia.of(p);
        if(c!=null)r.interrupt();
        r.d.remove("domain");ranged.remove(p);lastImpact.remove(p);dodgeLock(p,false);
    }
    static void stop(ServerPlayer p,Cast c){casts.remove(p,c);send(p,c,true);}
    static void send(ServerPlayer p,Cast c,boolean remove){KingSync.skill(p,c,remove);}
    static boolean visible(ServerPlayer p,Vec3 a,Vec3 b){return p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;}
    static List<LivingEntity> candidates(ServerPlayer p,Vec3 center,double rad,double dy){
        return p.level().getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(rad,dy,rad),v->Halberd.target(p,v));
    }
    static final Map<ServerPlayer,Long> lastImpact=new WeakHashMap<>();
    static final ThreadLocal<DamageSource> directSkill=new ThreadLocal<>();
    static void hurt(ServerPlayer p,LivingEntity t,float power){
        var src=p.damageSources().playerAttack(p);
        var old=directSkill.get();
        directSkill.set(src);
        try{t.hurt(src,power);}
        finally{if(old==null)directSkill.remove();else directSkill.set(old);}
    }
    // Solar energy is not a physical attack. Keep attribution and the same armor/iframe semantics.
    static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> SOLAR =
        net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,new net.minecraft.resources.ResourceLocation("eclipseking:solar_edict"));
    static void sunDamage(ServerPlayer p,LivingEntity t,float power){
        t.hurt(new net.minecraft.world.damagesource.DamageSource(p.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(SOLAR),p),power);
    }
    static boolean raised(ServerPlayer p,LivingEntity t){
        return p.level().clip(new ClipContext(t.position().add(0,.05,0),t.position().add(0,-.50,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    static int stompRing(double range){return range<=3?0:range<=6?1:range<=9?2:-1;}
    static void stomp(ServerPlayer p,Cast c,int ring){
        for(var t:candidates(p,c.origin,9,3)){
            Vec3 d=t.position().subtract(c.origin);
            if(stompRing(d.horizontalDistance())!=ring || Math.abs(d.y)>3 || (ring==2&&raised(p,t)) || !visible(p,c.origin.add(0,.6,0),t.position().add(0,.5,0)))continue;
            if(c.hit.add(t.getUUID()))hurt(p,t,ring==0?32:ring==1?24:16);
        }
        KingSounds.at(c.level,c.origin,ring==0?KingSounds.STOMP_RING_INNER:ring==1?KingSounds.STOMP_RING_MID:KingSounds.STOMP_RING_OUTER,ring==0?.91f:ring==1?.72f:.65f,1f);
    }
    static void charge(ServerPlayer p,Cast c,int elapsed){
        c.yaw+=Mth.clamp(Mth.wrapDegrees(p.getYRot()-c.yaw),-4,4);
        Vec3 f=Vec3.directionFromRotation(0,c.yaw),prev=p.position();
        boolean blocked=false;
        for(int i=0;i<8;i++){
            Vec3 delta=f.scale(.25);
            if(!p.level().hasChunkAt(BlockPos.containing(p.position().add(delta))) || !p.level().noCollision(p,p.getBoundingBox().move(delta))){blocked=true;break;}
            p.setPos(p.position().add(delta));
        }
        c.pos=p.position();
        if(c.form>=2){
            var tr=trails.computeIfAbsent(p,z->new Trail(c));
            if(tr.path.size()<13)tr.path.add(c.pos);
            tr.end=Regalia.of(p).time()+40;
            c.points=List.copyOf(tr.path);
        }else{
            var path=new ArrayList<Vec3>(c.points);
            if(path.isEmpty())path.add(c.origin);
            if(path.size()<13)path.add(c.pos);
            c.points=List.copyOf(path);
        }
        syncPosition(p);
        Vec3 mid=prev.add(c.pos).scale(.5);
        for(var t:candidates(p,mid,4,3)){
            Vec3 diff=t.position().subtract(prev);
            double len=c.pos.subtract(prev).horizontalDistance(),dot=diff.dot(f);
            if(dot < -1.5||dot>len+1.5||Math.abs(diff.dot(new Vec3(f.z,0,-f.x)))>1.5||Math.abs(diff.y)>2.5||!visible(p,p.getEyePosition(),t.getEyePosition()))continue;
            if((blocked||elapsed==22)&&inside(t.position(),c.pos,4,3))continue;
            if(c.hit.add(t.getUUID())){hurt(p,t,28);Halberd.push(p,t,.7);}
        }
        if(blocked)finishCharge(p,c,elapsed);else send(p,c,false); // Keep both trail edges on the latest authoritative step.
    }
    static void syncPosition(ServerPlayer p){
        if(!(p instanceof net.minecraftforge.common.util.FakePlayer)&&p.connection!=null)p.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot());
    }
    static void finishCharge(ServerPlayer p,Cast c,int elapsed){
        if(c.end>=0)return;c.end=elapsed;c.pos=p.position();
        Regalia r=Regalia.of(p);r.d.putInt("action",r.time()+3);
        for(var t:candidates(p,c.pos,4,3))if(inside(t.position(),c.pos,4,3)&&visible(p,p.getEyePosition(),t.getEyePosition())&&c.hit.add(t.getUUID()))hurt(p,t,36);
        KingSounds.at(c.level,c.pos,KingSounds.CHARGE_IMPACT,.98f,1f);send(p,c,false);
    }
    @SubscribeEvent public static void recordRanged(LivingDamageEvent e){
        if(e.getEntity() instanceof ServerPlayer p && Transformation.active(p) && e.getSource().getDirectEntity() instanceof Projectile && e.getSource().getEntity() instanceof LivingEntity v && Halberd.target(p,v)){
            var map=ranged.computeIfAbsent(p,k->new HashMap<>());int now=Regalia.of(p).time();map.entrySet().removeIf(a->a.getValue()+200<now);map.put(v.getUUID(),now);
        }
    }
    static List<Vec3> locks(ServerPlayer p){
        int now=Regalia.of(p).time();var map=ranged.getOrDefault(p,Map.of());
        var targets=candidates(p,p.position(),40,40);
        targets.removeIf(v->v.distanceToSqr(p)>1600||!visible(p,p.getEyePosition(),v.getEyePosition()));
        targets.sort(Comparator.<LivingEntity>comparingInt(v->map.getOrDefault(v.getUUID(),-99999)>=now-200?0:1).thenComparingDouble(p::distanceToSqr).thenComparing(Entity::getUUID));
        return targets.stream().limit(4).map(Entity::position).toList();
    }
    static void spear(ServerPlayer p,Cast c,int index){
        if(c.points.isEmpty())return;
        Vec3 point=c.points.get(index%c.points.size());
        double radius=index==7 && c.form>=2?3.5:2.8;
        for(var t:candidates(p,point,radius,3)){
            if(!inside(t.position(),point,radius,3)||!visible(p,point.add(0,.7,0),t.position().add(0,.7,0)))continue;
            int hits=c.impacts.getOrDefault(t.getUUID(),0);
            if(hits<2){
                c.impacts.put(t.getUUID(),hits+1);
                // Separate scheduled strikes cannot be swallowed by vanilla's prior damage window.
                int old=t.invulnerableTime;t.invulnerableTime=0;sunDamage(p,t,24);t.invulnerableTime=Math.max(old,t.invulnerableTime);
            }
        }
        KingSounds.at(c.level,point,KingSounds.SPEAR_IMPACT,index==7&&c.form>=2?.78f:.58f,index==7&&c.form>=2?.88f:.96f+index*.01f);
    }
    static void pull(ServerPlayer p,Cast c){
        double radius=c.form>=2?19:16;for(var t:candidates(p,c.origin,radius,5)){
            if(!inside(t.position(),c.origin,radius,5)||!visible(p,c.originEye,t.getEyePosition()))continue;
            Vec3 d=c.origin.subtract(t.position());d=new Vec3(d.x,0,d.z);
            if(d.lengthSqr()>.25){Vec3 v=d.normalize().scale(Math.min(.16,d.length()*.12));t.push(v.x,0,v.z);t.hurtMarked=true;}
        }
    }
    private static final java.lang.reflect.Field HURT_WINDOW=findWindow();
    private static java.lang.reflect.Field findWindow(){
        try{return net.minecraftforge.fml.util.ObfuscationReflectionHelper.findField(LivingEntity.class,"f_20898_");}
        catch(RuntimeException e){try{var f=LivingEntity.class.getDeclaredField("lastHurt");f.setAccessible(true);return f;}catch(ReflectiveOperationException ex){throw new IllegalStateException("damage window mapping",ex);}}
    }
    static void burn(ServerPlayer p,LivingEntity v){
        if(v.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE))return;
        try{
            int old=v.invulnerableTime;float prev=HURT_WINDOW.getFloat(v);

            try{v.invulnerableTime=0;v.hurt(new DamageSource(p.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,new net.minecraft.resources.ResourceLocation("eclipseking","domain_burn"))),p),4);}
            finally{v.invulnerableTime=old;HURT_WINDOW.setFloat(v,prev);}

        }catch(IllegalAccessException e){throw new IllegalStateException("damage window",e);}
    }
    static void pulse(ServerPlayer p,Cast c){
        // Retain the four-point packet limit. All affected players still receive flame particles.
        var embers=new java.util.ArrayList<ServerPlayer>();
        for(var v:c.level.players()){
            if(!Halberd.target(p,v)||!inside(v.position(),c.origin,24,12))continue;
            burn(p,v);
            if(!v.isInvisible())embers.add(v);
            c.level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,v.getX(),v.getY()+.6,v.getZ(),6,.3,.6,.3,.015);
        }
        KingSync.pulse(p,c,embers);
        KingSounds.at(c.level,c.origin,KingSounds.DOMAIN_PULSE,.45f,1f);
    }
    /** Open the original domain at the R impact. Start at previous V's post-cast frame (40),
     * retaining the exact 260-tick independent record and original pulse/bonus timing. */
    static void openDomain(ServerPlayer p,Cast ultimate){
        if(!Halberd.valid(p)||ultimate.level!=p.serverLevel()||domains.containsKey(p))return;
        Regalia r=Regalia.of(p);Cast domain=new Cast(p,DOMAIN,r,ultimate.origin,40,ultimate.form,ultimate.yaw);
        domains.put(p,domain);r.until("domain",260);KingSounds.at(domain.level,domain.origin,KingSounds.DOMAIN_OPEN,.48f,1f);send(p,domain,false);
    }
    static void update(ServerPlayer p,Regalia r){
        trailTick(p,r);Cast c=view(p);
        if(c!=null){
            if(!Halberd.valid(p)||c.level!=p.serverLevel()||r.down()){r.interrupt();stop(p,c);}
            else{
                int t=age(p,c);
                switch(c.type){
                    case G->Totality.update(p,c,t);
                    case Q->{if(t==9||t==12||t==15)stomp(p,c,(t-9)/3);if(c.form>=2&&(t==17||t==20||t==23))stomp(p,c,(t-17)/3);}
                    case E->{if(t==11&&c.end<0)KingSounds.play(p,KingSounds.CHARGE_LAUNCH,.82f,1f);if(t>=11&&t<=22&&c.end<0)charge(p,c,t);if(t==23&&c.end<0)finishCharge(p,c,t);}
                    case R->{if(t==24){c.points=locks(p);if(!c.points.isEmpty())KingSounds.play(p,KingSounds.SPEAR_LOCK,.64f,1f);send(p,c,false);}if(t>=40&&t<=68&&(t-40)%4==0)spear(p,c,(t-40)/4);}
                    case F->{if(t<14){if(p.position().distanceToSqr(c.origin)>.09){p.setPos(c.origin);syncPosition(p);}p.setDeltaMovement(Vec3.ZERO);}if(t==14)KingSounds.at(c.level,c.origin,KingSounds.VORTEX_PULL,.76f,1f);if(t>=14&&t<=63)pull(p,c);
                        if(t==64){for(var v:candidates(p,c.origin,6,4))if(inside(v.position(),c.origin,6,4)&&visible(p,c.originEye,v.getEyePosition()))sunDamage(p,v,32);KingSounds.at(c.level,c.origin,KingSounds.VORTEX_BURST,1.05f,1f);c.end=64;send(p,c,false);}}
                    case V->{if(t<12){if(p.position().distanceToSqr(c.origin)>.09){p.setPos(c.origin);syncPosition(p);}p.setDeltaMovement(Vec3.ZERO);}
                        if(t==12 && Retainers.spawn(p,c.origin)){
                            KingSounds.at(c.level,c.origin,KingSounds.WARD_RAISE,.77f,.84f);
                            c.points=Retainers.arrivals(p);send(p,c,false);
                        }else if(t==12){
                            // No terrain slot / group creation: transactional refund, no second summon or cooldown.
                            r.d.putInt("sun",Math.min(8,r.sun()+Regalia.Skill.V.cost));r.d.remove("cdV");r.d.remove("spanV");r.interrupt();stop(p,c);
                            p.displayClientMessage(net.minecraft.network.chat.Component.literal("§7王之近卫：此处没有足够的安全召唤空间。"),true);
                        }}
                }
                if(t%20==0&&c.type!=E&&casts.get(p)==c)send(p,c,false);
                if(casts.get(p)==c && (t>=Regalia.Skill.valueOf("QERFVG".substring(c.type-Q,c.type-Q+1)).length || c.type==E&&c.end>=0&&t>=c.end+9)){
                    if(r.active("action")||r.active("commitEnd"))r.interrupt();
                    if(c.type==E && c.form>=2){
                        Trail tr=trails.get(p);
                        if(tr!=null && tr.start==c.start){
                            // The damaging trail outlives the action and the nine-tick finish.
                            Cast ash=new Cast(p,13,r,c.origin,t,c.form,c.yaw);
                            ash.end=tr.end-c.start;ash.points=List.copyOf(tr.path);
                            tr.residue=ash;send(p,ash,false);
                        }
                    }
                    stop(p,c);
                }
            }
        }
        Cast d=domains.get(p);
        if(d!=null){
            int t=age(p,d);
            if(!Halberd.valid(p)||d.level!=p.serverLevel()||t>=300){if(t>=300&&Halberd.valid(p)&&d.level==p.serverLevel())KingSounds.at(d.level,d.origin,KingSounds.DOMAIN_CLOSE,.60f,1f);domains.remove(p);r.d.remove("domain");send(p,d,true);return;}
            if(t>=60&&t<=280&&t%20==0)pulse(p,d);
            if(bonus(p)&&!r.open()&&!r.down()){if(++d.regen>=60){r.gain(1);d.regen=0;}}else d.regen=0;
            if(t%20==0)send(p,d,false);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
}