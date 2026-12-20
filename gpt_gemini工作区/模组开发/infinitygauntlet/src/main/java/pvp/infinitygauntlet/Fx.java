package pvp.infinitygauntlet;

import net.minecraft.core.particles.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import static java.lang.Math.*;
import static net.minecraft.core.particles.ParticleTypes.*;
import static net.minecraft.sounds.SoundEvents.*;

final class Fx {
    private static final double TAU=2*PI;
    private static final Vec3 UP=new Vec3(0,1,0), X=new Vec3(1,0,0);
    private static Vector3f rgb(int c){return new Vector3f((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f);}
    private static ParticleOptions fade(int from,int to,float size){
        return new DustColorTransitionOptions(rgb(from),rgb(to),size);
    }
    private static final ParticleOptions PURPLE=fade(0xfffaff,Stone.POWER.rgb,1.45f),
        WAVE=fade(Stone.POWER.rgb,0xff43ce,1.85f), BLUE=fade(0x86ffff,Stone.SPACE.rgb,1.3f),
        RED=fade(Stone.REALITY.rgb,0xffbadc,1.15f), GOLD=fade(0xfff9b0,Stone.SOUL.rgb,1.2f),
        GREEN=fade(Stone.TIME.rgb,0xcaffff,1.15f), YELLOW=fade(0xffffff,Stone.MIND.rgb,1.1f);

    private static void burst(ServerLevel w,Vec3 p,ParticleOptions type,int n,double spread,double speed){
        w.sendParticles(type,p.x,p.y,p.z,n,spread,spread,spread,speed);
    }
    private static void dot(ServerLevel w,Vec3 p,ParticleOptions type){burst(w,p,type,1,0,0);}
    private static void jet(ServerLevel w,Vec3 p,ParticleOptions type,Vec3 v){
        w.sendParticles(type,p.x,p.y,p.z,0,v.x,v.y,v.z,1);
    }
    private static Vec3 orbit(Vec3 p,double a,double r){return p.add(r*cos(a),0,r*sin(a));}
    private static void ring(ServerLevel w,Vec3 p,ParticleOptions type,double r,int n,double phase){
        for(int i=0;i<n;i++)dot(w,orbit(p,phase+i*TAU/n,r),type);
    }
    static void sound(ServerLevel w,Vec3 p,SoundEvent e,float pitch){
        w.playSound(null,p.x,p.y,p.z,e,SoundSource.PLAYERS,.7f,pitch);
    }
    private static void accent(ServerLevel w,Vec3 p,SoundEvent e,float pitch){
        w.playSound(null,p.x,p.y,p.z,e,SoundSource.PLAYERS,.33f,pitch);
    }
    static void snap(ServerPlayer t){
        var w=t.serverLevel();var at=t.position().add(0,1,0);
        w.sendParticles(END_ROD,at.x,at.y,at.z,18,.4,.7,.4,.065);
        sound(w,at,RESPAWN_ANCHOR_DEPLETE.value(),.8f);
    }

    // Sample a great-circle slice of the actual spherical cone, including steep casts.
    static void power(ServerLevel w,Vec3 origin,Vec3 aim,long left){
        Vec3 side=aim.cross(UP).normalize();
        if(side.lengthSqr()<.01)side=X;
        double range=Settings.POWER_RANGE.get(),angle=acos(Effects.CONE_COS);
        boolean impact=left==0;
        for(int i=-8;i<=8;i++){
            double a=i*angle/8;
            Vec3 ray=aim.scale(cos(a)).add(side.scale(sin(a)));
            if(impact){
                for(int k=1;k<=3;k++)dot(w,origin.add(ray.scale(range*k/3)),WAVE);
                if(i%3==0)jet(w,origin.add(ray),END_ROD,ray.scale(.28));
            }else if(abs(i)==8){
                for(int k=1;k<=6;k++)dot(w,origin.add(ray.scale(range*k/6)),PURPLE);
            }else if(i%2==0)dot(w,origin.add(ray.scale(range)),WAVE);
        }
        Vec3 core=origin.add(aim.scale(1.25));
        if(impact){
            dot(w,core,SONIC_BOOM);
            burst(w,core,DRAGON_BREATH,10,.25,.1);
        }else{
            double r=.1+.54*left/Settings.POWER_DELAY.get();
            ring(w,core,PURPLE,r,5,left*.4);
            for(int i=0;i<3;i++){
                Vec3 p=orbit(core,left+i*TAU/3,r);
                jet(w,p,DRAGON_BREATH,core.subtract(p).scale(.24));
            }
        }
    }
    static void hit(ServerLevel w,Vec3 p,boolean shield){
        burst(w,p,PURPLE,shield?9:4,.25,.03);
        burst(w,p,shield?CRIT:ENCHANTED_HIT,shield?12:5,.24,.13);
        burst(w,p,ELECTRIC_SPARK,shield?8:3,.19,.09);
        if(shield)sound(w,p,SHIELD_BREAK,1.25f);
    }
    static void gate(ServerLevel w,Vec3 p,Vec3 axis,long left,boolean opening){
        Vec3 side=axis.cross(UP).normalize();
        if(side.lengthSqr()<.01)side=X;
        double t=left*.22,scale=left>20?1:.55+.45*left/20;
        Vec3 center=p.add(0,1.1,0);
        for(int i=0;i<10;i++){
            double a=t+i*TAU/10;
            Vec3 offset=side.scale(.7*cos(a)).add(0,1.1*sin(a),0);
            dot(w,center.add(offset.scale(scale)),left<=20&&left%2==0?END_ROD:BLUE);
            if(opening)jet(w,center,END_ROD,offset.scale(.17));
            if(i%3==0){
                Vec3 v=side.scale(.43*cos(-a)).add(0,.78*sin(-a),0);
                jet(w,center.add(v),REVERSE_PORTAL,v.scale(-.25));
            }
        }
        ring(w,p.add(0,.07,0),BLUE,.95,6,-t);
        if(opening){sound(w,p,BEACON_ACTIVATE,1.45f);accent(w,p,ENDERMAN_TELEPORT,1.5f);}
        if(left<=3&&!opening)burst(w,center,PORTAL,8,.25,.15);
    }
    static void transit(ServerLevel w,Vec3 p){
        for(int i=0;i<10;i++)dot(w,p.add(0,.2*i,0),i%3==0?END_ROD:BLUE);
        burst(w,p.add(0,1,0),REVERSE_PORTAL,14,.36,.14);
        sound(w,p,ENDERMAN_TELEPORT,1.3f);accent(w,p,AMETHYST_BLOCK_CHIME,1.85f);
    }
    static void block(ServerLevel w,RealityWall wall,Vec3 p){
        Vec3 side=wall.alongX()?X:new Vec3(0,0,1);
        for(int i=0;i<14;i++){
            double a=i*TAU/14;
            Vec3 v=side.scale(cos(a)).add(0,sin(a),0);
            dot(w,p.add(v.scale(.4)),RED);
            if(i%2==0)jet(w,p,ELECTRIC_SPARK,v.scale(.13));
        }
        accent(w,p,AMETHYST_BLOCK_HIT,1.7f);accent(w,p,SHIELD_BLOCK,1.25f);
    }
    private static void trail(ServerLevel w,Vec3 a,Vec3 b,boolean soul){
        int steps=min(26,4+(int)(a.distanceTo(b)*2));
        for(int i=0;i<=steps;i++){
            double f=(double)i/steps;
            Vec3 p=a.lerp(b,f).add(0,soul?sin(PI*f):0,0);
            dot(w,p,soul?GOLD:GREEN);
            if(i%4==0)jet(w,p,soul||i%8==0?END_ROD:SCRAPE,b.subtract(a).normalize().scale(.1));
        }
    }
    static void bind(ServerPlayer caster,ServerPlayer target){
        var w=caster.serverLevel();Vec3 p=target.position();
        if(caster!=target)trail(w,caster.position().add(0,1,0),p.add(0,1,0),true);
        else for(int i=0;i<18;i++)dot(w,orbit(p.add(0,i*.075,0),i*.65,.56),GOLD);
        ring(w,p.add(0,.08,0),GOLD,.75,14,0);
        sound(w,p,SOUL_ESCAPE,1.25f);accent(w,p,BEACON_POWER_SELECT,1.5f);
    }
    static void ward(ServerPlayer target,long left){
        var w=target.serverLevel();Vec3 p=target.position();
        for(int i=0;i<6;i++){
            double a=i*TAU/6+left*.12;
            Vec3 q=orbit(p.add(0,.86+.34*sin(2*a),0),a,.59);
            dot(w,q,left<=12?END_ROD:GOLD);
            if(i%3==0)dot(w,q,WAX_ON);
        }
    }
    static void rescue(ServerPlayer p){
        var w=p.serverLevel();Vec3 center=p.position().add(0,.9,0);
        for(int i=0;i<28;i++){
            double y=(i+.5)/14-1;
            Vec3 v=orbit(new Vec3(0,y,0),i*2.4,sqrt(1-y*y));
            dot(w,center.add(v),GOLD);
            if(i%3==0)jet(w,center,END_ROD,v.scale(.2));
        }
        burst(w,center,TOTEM_OF_UNDYING,24,.38,.21);
        burst(w,center,FLAME,9,.32,.08);
        ring(w,center,GOLD,1.38,12,0);
        sound(w,center,TOTEM_USE,1.2f);accent(w,center,GLASS_BREAK,.8f);
    }
    static void clock(ServerLevel w,Vec3 p,long left){
        Vec3 base=p.add(0,.09,0);
        double phase=left*.12;
        int ticks=(int)ceil(12.0*left/Settings.TIME_TICKS.get());
        for(int i=0;i<ticks;i++)dot(w,orbit(base,phase+i*TAU/12,.85),GREEN);
        ring(w,base,GREEN,.45,5,-phase);
        for(int i=0;i<5;i++)jet(w,p.add(0,.38*i,0),i%2==0?GLOW:END_ROD,new Vec3(0,.035,0));
    }
    static void recall(ServerLevel w,Vec3 from,Vec3 to){
        trail(w,from.add(0,.9,0),to.add(0,.9,0),false);
        burst(w,from.add(0,1,0),REVERSE_PORTAL,14,.4,.12);
        ring(w,to.add(0,.25,0),GREEN,1,16,0);
        burst(w,to.add(0,.9,0),SCRAPE,10,.32,.08);
        accent(w,from,ENDERMAN_TELEPORT,1.8f);
    }

    // Never use the public helpers above for mind effects.
    private static void privateDot(ServerPlayer viewer,Vec3 p,ParticleOptions type){
        viewer.serverLevel().sendParticles(viewer,type,false,p.x,p.y,p.z,1,0,0,0,0);
    }
    static void mind(ServerPlayer caster,LivingEntity target,long left,boolean lock){
        Vec3 head=target.position().add(0,target.getBbHeight()+.65,0);
        for(var v:caster.serverLevel().players()){
            if(!Teams.ally(caster,v))continue;
            if(lock){
                v.playNotifySound(AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.6f,1.75f);
                v.playNotifySound(BEACON_POWER_SELECT,SoundSource.PLAYERS,.23f,1.8f);
                Vec3 start=caster.getEyePosition(),end=target.getBoundingBox().getCenter();
                for(int i=1;i<=20;i++)privateDot(v,start.lerp(end,i/20.),i%4==0?ELECTRIC_SPARK:YELLOW);
                Vec3 side=head.subtract(v.position()).cross(UP).normalize();
                for(int i=-3;i<=3;i++)for(int sign:new int[]{-1,1})
                    privateDot(v,head.add(side.scale(i*.1)).add(0,sign*(3-abs(i))*.1,0),YELLOW);
            }
            for(int i=0;i<7;i++)privateDot(v,orbit(head,i*TAU/7+left*.1,.32+.09*sin(left*.35)),i==0?GLOW:YELLOW);
            if(left%10==0)for(int i=0;i<8;i++)privateDot(v,orbit(target.position().add(0,.08,0),i*TAU/8,.7),YELLOW);
        }
    }
    private Fx(){}
}
