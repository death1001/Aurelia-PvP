package pvp.guandao;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;

public final class Magic {
    static final int[] CD={100,180,480};
    static final Map<ServerPlayer,State> states=new WeakHashMap<>();
    static final class State {
        int stacks,action,t,follow,lock;
        long decay,lastMelee=-1;
        boolean empowered,earned,hurting;
        Motions.Clip clip;
        ItemStack weapon;
        Vec3 origin,dir;
        double range;
        final Set<UUID> hits=new HashSet<>();
        Net.Hud sent;
        int shared;
        long lastImpact=Long.MIN_VALUE;
        void gain(long now){
            stacks=Math.min(3,stacks+1);
            decay=now+160;
        }
        void cancel(){
            action=follow=lock=0;
            weapon=null;
            hits.clear();
        }
    }
    static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
    static int left(ServerPlayer p,int key){
        return (int)Math.max(0,Math.min(CD[key-1],p.getPersistentData().getLong("guandao_cd"+key)-now(p)));
    }
    static void sync(ServerPlayer p,State s){
        if(s.shared!=s.stacks){
            Net.nearby(p,new Net.Power(p.getId(),s.stacks,s.stacks==3));
            s.shared=s.stacks;
        }
        var h=new Net.Hud(left(p,1),left(p,2),left(p,3),s.stacks,s.follow,s.action==3?Math.max(0,24-s.t):0);
        var last=s.sent;
        if(last==null||last.stacks()!=h.stacks()||h.follow()>last.follow()||h.charge()>last.charge()
            ||h.z()>last.z()||h.x()>last.x()||h.c()>last.c()
            ||(last.follow()>0&&h.follow()==0)||(last.charge()>0&&h.charge()==0)
            ||(!h.equals(last)&&now(p)%10==0)){
            Net.to(p,h);
            s.sent=h;
        }
    }
    static Vec3 aim(ServerPlayer p){return Vec3.directionFromRotation(0,p.getYRot());}
    static boolean cast(ServerPlayer p,int key){
        if(key<1||key>3||!BattleAccess.canCast(p)||!Saber.holding(p)||p.isPassenger()||p.isSleeping())return false;
        State s=states.computeIfAbsent(p,k->new State());
        if(s.action!=0||s.lock>0)return false;
        boolean again=key==2&&s.follow>0&&s.weapon==p.getMainHandItem();
        if(!again && s.stacks!=3 && left(p,key)>0)return false; // Full Dragon Might buys one chosen cast, never three timer resets.
        if(!again){
            p.getPersistentData().putLong("guandao_cd"+key,now(p)+CD[key-1]);
            s.empowered=s.stacks==3;
            if(s.empowered)s.stacks=0;
            s.earned=false;
        }
        s.weapon=p.getMainHandItem();
        s.action=again?4:key;
        s.t=s.follow=0;
        s.hits.clear();
        s.origin=p.position();
        s.dir=aim(p);
        s.range=s.empowered?17:12;
        Motions.start(p,s,switch(s.action){
            case 1 -> s.empowered?Motions.Clip.REVERSAL:Motions.Clip.SWEEP;
            case 2 -> Motions.Clip.DRAG;
            case 3 -> Motions.Clip.CLEAVE;
            default -> Motions.Clip.BACKCUT;
        });
        Net.flight(p,s.action,s,s.origin,0);

        sync(p,s);
        return true;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void melee(LivingDamageEvent e){
        if(e.getAmount()<=0||!(e.getSource().getEntity() instanceof ServerPlayer p)
            ||e.getSource().getDirectEntity()!=p||!Saber.holding(p)
            ||!e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
            ||!BattleAccess.target(p,e.getEntity()))return;
        var s=states.computeIfAbsent(p,k->new State());
        if(s.hurting)return;
        if(s.lastMelee!=now(p)){
            s.lastMelee=now(p);
            s.gain(now(p));
            sync(p,s);
        }
        var foe=e.getEntity();
        Vec3 center=foe.getBoundingBox().getCenter();
        Net.nearby(p,new Net.Strike(p.getId(),center,p.getYRot(),e.getAmount()>=8));
        s.lastImpact=now(p);
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking e){
        if(e.getEntity() instanceof ServerPlayer viewer&&e.getTarget() instanceof ServerPlayer p){
            var s=states.get(p);
            Net.to(viewer,new Net.Power(p.getId(),s==null?0:s.stacks,false));
        }
    }
    static boolean active(ServerPlayer p,State s){
        return s!=null&&Saber.holding(p)&&s.weapon==p.getMainHandItem()&&s.empowered;
    }
    @SubscribeEvent public static void guard(LivingHurtEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var s=states.get(p);
            if(active(p,s)&&s.action==3&&s.t<24&&e.getSource().getEntity() instanceof LivingEntity)e.setAmount(.6f*e.getAmount());
        }
    }
    @SubscribeEvent public static void brace(LivingKnockBackEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var s=states.get(p);
            if(active(p,s)&&(s.action==2||s.action==3&&s.t<24))e.setStrength(e.getStrength()*.15f);
        }
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){states.remove(e.getEntity());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){states.remove(e.getEntity());}
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        step(p);
    }
    static void step(ServerPlayer p){
        if(!p.isAlive()){states.remove(p);return;}
        var s=states.get(p);
        if(s==null&&!Saber.holding(p))return;
        if(s==null){s=new State();states.put(p,s);}
        if(s.stacks>0&&now(p)>=s.decay){s.stacks--;s.decay=now(p)+40;}
        if(s.shared!=s.stacks)sync(p,s);
        if(!Saber.holding(p)||p.isPassenger()||p.isSleeping()||s.weapon!=null&&s.weapon!=p.getMainHandItem()){
            Motions.stop(p,s);s.cancel();s.sent=null;
            if(!Saber.holding(p))return;
        }
        if(s.follow>0)s.follow--;
        if(s.lock>0)s.lock--;
        s.t++;
        switch(s.action){
            case 1 -> sweep(p,s);
            case 2 -> rush(p,s);
            case 3 -> cleave(p,s);
            case 4 -> backcut(p,s);
        }
        if(s.clip!=null&&!Motions.playing(p,s.clip))s.clip=null;
        if(s.action==0&&s.follow==0&&s.clip==null)s.weapon=null;
        sync(p,s);
    }
    static Vec3 clip(ServerPlayer p,Vec3 a,Vec3 b){
        return p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
    }
    static List<LivingEntity> targets(ServerPlayer p,Vec3 center,double r){
        var box=new AABB(center,center).inflate(r,3,r);
        return p.level().getEntitiesOfClass(LivingEntity.class,box,e->{
            if(!BattleAccess.target(p,e))return false;
            Vec3 v=e.getBoundingBox().getCenter();
            return Math.abs(v.y-center.y)<=2.6&&v.subtract(center).horizontalDistance()<=r
                &&clip(p,center,v).distanceToSqr(v)<1e-6;
        });
    }
    static boolean hit(ServerPlayer p,State s,LivingEntity e,float amount,Vec3 push){
        if(!BattleAccess.target(p,e))return false;
        // Only this strike ignores the previous hit timer. Preserve any longer timer.
        int old=e.invulnerableTime;
        s.hurting=true;
        boolean ok;
        try{
            e.invulnerableTime=0;
            ok=e.hurt(p.damageSources().playerAttack(p),amount*1.4f); // All skill-hit segments share one multiplier; vanilla melee never uses this path.
        }finally{
            e.invulnerableTime=Math.max(old,e.invulnerableTime);
            s.hurting=false;
        }
        if(!ok)return false;
        if(s.action!=3&&!s.earned){s.gain(now(p));s.earned=true;}
        e.push(push.x,push.y,push.z);
        e.hurtMarked=true;
        spark(p,e.getBoundingBox().getCenter(),true);
        return true;
    }
    static void spark(ServerPlayer p,Vec3 v,boolean gold){
        p.serverLevel().sendParticles(gold?ParticleTypes.CRIT:ParticleTypes.GLOW,v.x,v.y,v.z,3,.1,.1,.1,.01);
    }
    static void swing(ServerPlayer p){
        if(states.get(p).clip==null)p.swing(InteractionHand.MAIN_HAND,true);

    }
    static Vec3 flat(Vec3 v){return new Vec3(v.x,0,v.z);}
    static void sweep(ServerPlayer p,State s){
        if(s.t!=5&&s.t!=13)return;
        swing(p);
        Vec3 o=p.position().add(0,1,0);
        Net.nearby(p,new Net.Flight(p.getId(),s.t==5?8:9,p.position(),(float)Math.atan2(s.dir.x,s.dir.z),5.5f,s.empowered));
        for(var e:targets(p,o,5.5)){
            Vec3 d=flat(e.position().subtract(o));
            Vec3 pull=d.normalize().scale(s.t==5?-.32:-.55).add(0,.1,0);
            if(s.t==5)pull=pull.add(d.normalize().yRot(1.57f).scale(.25));
            if(hit(p,s,e,s.t==5?(d.length()>=3.5?9.1f:7):5,pull))
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,7,1));
        }
        if(!s.empowered||s.t==13)s.action=0;
    }
    static void rush(ServerPlayer p,State s){
        double dist=Math.min(1.5,s.range);
        Vec3 before=p.position();
        p.move(MoverType.SELF,s.dir.scale(dist));
        if(p.connection!=null)p.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot());
        s.range-=dist;
        spark(p,before.add(0,.15,0),true);
        Vec3 o=p.position().add(0,1,0);
        var close=targets(p,o,1.75);
        if(close.isEmpty()&&s.range>.01&&flat(p.position().subtract(before)).length()>=dist-.01)return;
        Motions.start(p,s,Motions.Clip.LIFT);
        Net.flight(p,5,s,p.position(),0);
        swing(p);
        for(var e:targets(p,o,3.3)){
            if(flat(e.position().subtract(o)).dot(s.dir)<-1.8)continue;
            if(s.empowered&&close.contains(e))hit(p,s,e,3,s.dir.scale(.08));
            hit(p,s,e,5,s.dir.scale(.12).add(0,.52,0));
        }
        s.action=0;
        if(s.earned)s.follow=40;
    }
    static void backcut(ServerPlayer p,State s){
        if(s.t<3)return;
        swing(p);
        Net.flight(p,10,s,p.position(),s.empowered?8:5);
        Vec3 o=p.position().add(0,1,0);
        for(var e:targets(p,o,s.empowered?8:5)){
            Vec3 d=flat(e.position().subtract(o));
            double along=d.dot(s.dir);
            boolean blade=d.length()<=5&&along>=-.26*d.length();
            boolean wave=s.empowered&&along>=0&&d.subtract(s.dir.scale(along)).length()<=1.6;
            if((blade||wave)&&hit(p,s,e,(blade?7:0)+(wave?4:0),s.dir.scale(.43).add(0,.16,0)))
                Net.flight(p,11,s,e.getBoundingBox().getCenter(),0);
        }
        if(s.empowered)for(int i=1;i<=8;i++)spark(p,o.add(s.dir.scale(i)),false);
        s.action=0;
    }
    static void cleave(ServerPlayer p,State s){
        Vec3 o=s.origin.add(0,1,0);
        if(s.t<=24){
            if(p.position().distanceToSqr(s.origin)>9){Motions.stop(p,s);s.cancel();return;}
            spark(p,o.add(s.dir.yRot(s.t*.52f).scale(1.6)),s.empowered);
            if(s.t%4==0)for(int i=2;i<=24;i+=2)spark(p,o.add(s.dir.scale(i)).add(0,-.85,0),false);
            if(s.t<24)return;
            swing(p);

            s.lock=9;
            for(var e:targets(p,o,6))if(flat(e.position().subtract(o)).dot(s.dir)>=0)
                hit(p,s,e,8,s.dir.scale(.15).add(0,.24,0));
            s.range=o.distanceTo(clip(p,o,o.add(s.dir.scale(24))));
            Net.flight(p,6,s,s.origin,s.range);
        }
        int segments=Math.max(1,(int)Math.ceil(s.range/2));
        int index=s.t-24;
        boolean back=index>=segments;
        if(index==segments)s.hits.clear();
        int part=back?2*segments-1-index:index;
        double lo=part*2,hi=Math.min(s.range,lo+2);
        Vec3 center=o.add(s.dir.scale((lo+hi)/2));
        Vec3 side=s.dir.yRot(1.570796f);
        for(int i=-4;i<=4;i++)spark(p,center.add(side.scale(i*.6)),back);
        for(var e:targets(p,center,3)){
            Vec3 d=flat(e.position().subtract(o));
            double along=d.dot(s.dir);
            if(along<lo||along>hi||Math.abs(d.dot(side))>2.5||s.hits.contains(e.getUUID()))continue;
            Vec3 v=e.getBoundingBox().getCenter();
            if(clip(p,o,v).distanceToSqr(v)>1e-6)continue;
            float dmg=back?(e.getHealth()<.3f*e.getMaxHealth()?9:6):12;
            if(hit(p,s,e,dmg,s.dir.scale(back?-.2:.2).add(0,.38,0)))s.hits.add(e.getUUID());
        }
        if(index+1==segments*(s.empowered?2:1))s.action=0;
    }
}
