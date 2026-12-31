package pvp.eclipseking;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

/** All clocks, attack geometry, inventory and team decisions belong to the logical server. */
@Mod.EventBusSubscriber(modid="eclipseking")
public final class Halberd {
    static final int SWEEP=1, RISE=2, SLAM=3, WALL=4, COUNTER=5;
    static final int[] HIT={0,5,7,13,0,5}, END={0,12,15,24,60,13};
    static final Map<ServerPlayer,Move> states=new WeakHashMap<>();
    static final class Move {
        int form=1;
        int type,last,nextUntil=-1,start,firstUse=-1,lastClick=-1,sequence=-1;
        long anchor,shieldFade=-999,flash=-999;
        int lastWardSound=-999;
        boolean buffered,perfect,landed;
        int pending,deadline;
        UUID pendingSession;
        float yaw,blocked;
        final Set<UUID> victims=new HashSet<>();
    }
    static Move view(ServerPlayer p){return states.get(p);}
    static UUID session(ServerPlayer p){
        var data=p.getPersistentData().getCompound(Transformation.KEY);
        return data.hasUUID("tx")?data.getUUID("tx"):new UUID(0,0);
    }
    static boolean valid(ServerPlayer p){
        return p!=null && p.isAlive()&&!p.isSpectator()&&Transformation.active(p)
          && p.getMainHandItem().is(EclipseKing.WEAPON.get())&&Transformation.intact(p)
          && (!RaidLink.marked(p)||RaidLink.current(p));
    }
    static void clear(ServerPlayer p){
        Move m=states.remove(p);
        if(m!=null && m.type==WALL)Regalia.of(p).until("cdRIPOSTE",Regalia.of(p).cd(120));
    }
    static void start(ServerPlayer p,Regalia r,Move m,int kind){
        m.form=r.phase();m.type=kind;m.start=r.time();m.anchor=p.level().getGameTime();m.yaw=p.getYRot();
        m.buffered=false;m.perfect=false;m.blocked=0;m.landed=false;m.victims.clear();
        m.lastWardSound=-999;
        switch(kind){
            case SWEEP -> KingSounds.play(p,KingSounds.SWEEP_WINDUP,.64f,1f);
            case RISE -> KingSounds.play(p,KingSounds.RISE_WINDUP,.65f,1f);
            case SLAM -> KingSounds.play(p,KingSounds.SLAM_WINDUP,.72f,1f);
            case WALL -> KingSounds.play(p,KingSounds.WARD_RAISE,.75f,1f);
            case COUNTER -> KingSounds.play(p,KingSounds.COUNTER_WINDUP,.65f,1f);
        }
    }
    static int at(Move m,int tick){return m.form==3&&m.type>=SWEEP&&m.type<=SLAM?(tick*5+5)/6:tick;}
    static void exitWall(Regalia r,Move m){
        m.shieldFade=m.anchor+(r.time()-m.start);
        r.until("cdRIPOSTE",r.cd(120));m.type=0;m.last=0;m.buffered=false;
    }
    /** A mode switch must not leave the older three-form fallback queued behind the native loop. */
    static void relinquishLegacy(ServerPlayer p,Move m){
        if(m==null || !RoyalPolearm.battle(p))return;
        if(m.type>=SWEEP && m.type<=SLAM){m.type=0;m.buffered=false;m.landed=false;m.victims.clear();}
        m.last=0;m.nextUntil=-1;
    }
    static void input(ServerPlayer p,UUID session,int seq,int op){
        if(op<0||op>8||seq<0||!valid(p)||!session(p).equals(session)||Regalia.of(p).active("afterstepInput"))return;
        // EF's own click queue and attack collider are authoritative in battle mode.
        relinquishLegacy(p,states.get(p));
        if(op==0 && RoyalPolearm.battle(p) && !guarding(p))return;
        Regalia r=Regalia.of(p);Move m=states.computeIfAbsent(p,x->new Move());
        if(seq<=m.sequence)return;m.sequence=seq;
        m.pending=0;
        if(op>=3){cast(p,m,r,op,true);return;}
        if(r.shifting() || (r.target()>r.phase() && m.type==0 && RoyalSkills.view(p)==null))return;
        if(op==2){if(m.type==WALL){exitWall(r,m);KingSounds.play(p,KingSounds.WARD_RELEASE,.50f,1f);}return;}
        if(r.down() || r.active("weak"))return;
        if(op==1){
            if(m.firstUse==r.time())return;m.firstUse=r.time();
            if(m.type==0&&r.canDefend())start(p,r,m,WALL);return;
        }
        if(m.lastClick==r.time())return;m.lastClick=r.time();
        if(m.type==WALL){
            if(r.begin(Regalia.Skill.RIPOSTE)){r.until("cdRIPOSTE",r.cd(120));start(p,r,m,COUNTER);}
        }else if(m.type==0&&!r.active("action")){
            int next=r.time()<=m.nextUntil && m.last>0 && m.last<SLAM?m.last+1:SWEEP;
            start(p,r,m,next);
        }else if(m.type>=SWEEP&&m.type<=RISE&&r.time()-m.start>=at(m,HIT[m.type]+3))m.buffered=true;
    }
    static void cast(ServerPlayer p,Move m,Regalia r,int op,boolean allowBuffer){
        int kind=op+3;
        var prev=RoyalSkills.view(p);
        var skill=Regalia.Skill.valueOf("QERFVG".substring(op-3,op-2));
        KingSync.Result result;
        if(r.shifting()||r.target()>r.phase()&&m.type==0&&prev==null)result=KingSync.Result.LOCKED;
        else if(RoyalSkills.canRecast(p,kind)){
            RoyalSkills.input(p,kind);result=KingSync.Result.RECAST;
        }else if(r.active("cd"+skill))result=KingSync.Result.COOLING;
        else if(r.sun()<skill.cost)result=KingSync.Result.EMPTY;
        else if(allowBuffer&&prev!=null&&prev.type!=kind&&m.type==0&&!r.open()&&!r.down()
                &&r.active("commitEnd")&&r.d.getInt("commitEnd")-r.time()<=2
                &&(kind!=RoyalSkills.G||r.apex()&&!r.active("domain"))
                &&(kind!=RoyalSkills.V||Retainers.ready(p))){
            m.pending=op;m.deadline=r.d.getInt("commitEnd");m.pendingSession=session(p);
            result=KingSync.Result.QUEUED;
        }else{
            RoyalSkills.input(p,kind);
            result=prev==null&&RoyalSkills.view(p)!=null?KingSync.Result.ACCEPT:
                prev!=null||m.type!=0?KingSync.Result.BUSY:KingSync.Result.LOCKED;
        }
        KingSync.reply(p,m.sequence,op,result);
    }
    static void flush(ServerPlayer p,Regalia r){
        Move m=view(p);if(m==null||m.pending==0)return;
        if(r.time()<m.deadline&&RoyalSkills.view(p)!=null)return;
        int op=m.pending;m.pending=0;
        if(r.time()==m.deadline&&valid(p)&&session(p).equals(m.pendingSession)&&RoyalSkills.view(p)==null)
            cast(p,m,r,op,false);
        else KingSync.reply(p,m.sequence,op,KingSync.Result.BUSY);
    }
    static boolean guarding(ServerPlayer p){var m=view(p);return m!=null&&m.type==WALL;}
    static boolean heavyRecovery(ServerPlayer p){var m=view(p);return m!=null&&m.type==SLAM&&Regalia.of(p).time()-m.start>=at(m,HIT[SLAM]);}
    static void update(ServerPlayer p,Regalia r){
        Move m=view(p);relinquishLegacy(p,m);if(m==null||m.type==0)return;
        if(!valid(p)||r.down()||(m.type==WALL && r.open())){if(m.type==WALL)exitWall(r,m);m.type=0;m.last=0;m.nextUntil=-1;return;}
        int type=m.type,age=r.time()-m.start;
        if(type!=WALL&&age==at(m,HIT[type])){
            m.yaw=p.getYRot();strike(p,m,false);
        }
        if(type==SLAM&&age==at(m,16))strike(p,m,true);
        if(age>=at(m,END[type])){
            if(type==WALL){exitWall(r,m);KingSounds.play(p,KingSounds.WARD_RELEASE,.50f,1f);return;}
            m.last=type<=SLAM?type:0;m.nextUntil=r.time()+12;m.type=0;
            if(m.buffered && r.target()==r.phase() && type<=RISE)start(p,r,m,type+1);
        }
    }
    static boolean target(ServerPlayer p,LivingEntity v){
        if(v==p||v instanceof RoyalRetainer guard&&p.getUUID().equals(guard.getOwnerUUID())||!v.isAlive()||v.isSpectator()||v instanceof net.minecraft.world.entity.decoration.ArmorStand ||v instanceof Player q&&q.isCreative())return false;
        if(RaidLink.marked(p))return v instanceof ServerPlayer && RaidLink.combatRelation(p.getUUID(),v.getUUID())<0;
        return !p.isAlliedTo(v)&&!(v instanceof TamableAnimal pet && p.getUUID().equals(pet.getOwnerUUID()));
    }
    static boolean shape(int type,boolean outer,double front,double side,double dy){
        if(Math.abs(dy)>3)return false;
        if(type==SLAM)return front>=0&&front<=(outer?9:8)&&Math.abs(side)<=(outer?2.75:1.75);
        double range=type==SWEEP?5.5:type==RISE?5:9;
        double r=Math.hypot(front,side); double angle=type==SWEEP?70:type==RISE?55:60;
        return r<=range && front+1e-8>=r*Math.cos(Math.toRadians(angle));
    }
    static void strike(ServerPlayer p,Move m,boolean outer){
        Vec3 f=Vec3.directionFromRotation(0,m.yaw),right=new Vec3(f.z,0,-f.x);
        int k=m.type;float amount=k==SWEEP?20:k==RISE?24:k==COUNTER?28:outer?16:36;
        boolean contact=false;
        for(LivingEntity v:p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(10,4,10),v->target(p,v))){
            Vec3 delta=v.position().subtract(p.position());
            if(!shape(k,outer,delta.dot(f),delta.dot(right),delta.y)||m.victims.contains(v.getUUID()))continue;
            if(p.level().clip(new ClipContext(p.getEyePosition(),v.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            m.victims.add(v.getUUID());
            var src=p.damageSources().playerAttack(p);
            if(v.hurt(src,k<=SLAM&&RoyalSkills.bonus(p)?amount*1.15f:amount)){
                contact=true;if(k==SLAM && m.form>=2)RoyalSkills.burn(p,v);if(k==RISE){v.push(0,.62,0);v.hurtMarked=true;}
                if(k==COUNTER)push(p,v,1.35);
            }
        }
        if(contact && !m.landed && k<=SLAM){m.landed=true;Regalia.of(p).strike();}
        switch(k){
            case SWEEP -> KingSounds.play(p,KingSounds.SWEEP_RELEASE,.80f,1f);
            case RISE -> KingSounds.play(p,KingSounds.RISE_RELEASE,.82f,1f);
            case SLAM -> KingSounds.play(p,outer?KingSounds.SLAM_AFTERSHOCK:KingSounds.SLAM_IMPACT,outer?.63f:1f,1f);
            case COUNTER -> KingSounds.play(p,KingSounds.COUNTER_IMPACT,.88f,1f);
        }
    }
    static void push(ServerPlayer king,LivingEntity v,double force){
        Vec3 d=v.position().subtract(king.position());
        if(d.horizontalDistanceSqr()<.001)d=Vec3.directionFromRotation(0,king.getYRot());
        v.knockback(force,-d.x,-d.z);v.hurtMarked=true;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void vanilla(AttackEntityEvent e){
        if(e.getEntity() instanceof ServerPlayer p && Transformation.active(p)
            && (!RoyalPolearm.nativeStrike(p) || !RoyalPolearm.canSwing(p) || !(e.getTarget() instanceof LivingEntity target) || !target(p,target)))e.setCanceled(true);
    }
    static boolean face(ServerPlayer p, DamageSource src){
        if(!guarding(p)||!valid(p)||Regalia.of(p).open()||Regalia.of(p).down())return false;
        if(src.is(DamageTypeTags.BYPASSES_SHIELD)||src.is(DamageTypes.FELL_OUT_OF_WORLD)||src.is(DamageTypes.GENERIC_KILL)||src.getEntity()==p)return false;
        Vec3 origin=src.getSourcePosition();
        if(origin==null||src.getEntity()==null || (src.getEntity() instanceof LivingEntity attacker && !target(p,attacker)))return false;
        Vec3 d=origin.subtract(p.position()),f=Vec3.directionFromRotation(0,p.getYRot());
        double len=d.horizontalDistance();return len>.001 && d.dot(f)/len>=Math.cos(Math.toRadians(80));
    }
    static boolean parry(ServerPlayer p,DamageSource src){
        var m=view(p);var r=Regalia.of(p);
        if(m.perfect||r.time()-m.start>6)return false;
        m.perfect=true;m.flash=p.level().getGameTime();r.perfectGuard();KingSync.impact(p,KingSync.Contact.PARRY,false);
        KingSounds.play(p,KingSounds.WARD_PERFECT,.90f,1f);
        if(src.getEntity() instanceof LivingEntity v && v.distanceToSqr(p)<=36 && target(p,v))push(p,v,.85);
        return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void ward(LivingAttackEvent e){
        if(e.getAmount()>0 && e.getEntity() instanceof ServerPlayer p && !p.isInvulnerableTo(e.getSource()) && face(p,e.getSource()) && parry(p,e.getSource()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void guard(LivingHurtEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getAmount()<=0||!face(p,e.getSource()))return;
        var m=view(p);var r=Regalia.of(p);
        if(parry(p,e.getSource()))e.setCanceled(true);
        else{
            float blocked=Math.min(e.getAmount()*.8f,60-m.blocked);m.blocked+=blocked;e.setAmount(e.getAmount()-blocked);
            if(m.blocked>=60){exitWall(r,m);KingSounds.play(p,KingSounds.WARD_BREAK,.96f,1f);}
            else if(r.time()-m.lastWardSound>=4){m.lastWardSound=r.time();KingSounds.play(p,KingSounds.WARD_BLOCK,.66f,1f);}
        }
    }
    @SubscribeEvent public static void noJump(LivingEvent.LivingJumpEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&heavyRecovery(p)){
            var v=p.getDeltaMovement();p.setDeltaMovement(v.x,Math.min(0,v.y),v.z);p.hurtMarked=true;
        }
    }
    @SubscribeEvent public static void disconnected(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
}