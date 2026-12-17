package pvp.classskills.vfx;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pvp.classskills.vfx.ClassVfxRenderer.ActiveVfx;
import static java.lang.Math.*;
import static pvp.classskills.vfx.ClassVfxDraw.*;

final class MageVfx {
    static void blinkDecoy(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        double a=v.fade(t,21);
        d.floor(SNOW,v.start,0,v.radius,.022*t,ICE,a);
        d.floor(RING,v.start,1,v.radius*ease(t/10),0,WHITE,unit(1-t/18));
        d.burst(v.start,t/24,v.radius,44,ICE);
        for (int id:v.extraEntityIds) {
            Entity e=v.entity(id);
            if (e==null) continue;
            d.target(e);
            d.burst(e.getPosition(pt),t/16,.9,8,WHITE);
        }
        d.target(v.entity(v.casterEntityId));
        if (t<7) {
            Vec3 from=v.start.add(0,1,0), to=v.end.add(0,1,0);
            Vec3 head=from.lerp(to,unit(t/5)), tail=from.lerp(to,unit((t-2)/5));
            d.strip(BEAM,tail,head,.44,PURPLE,1);
            d.strip(BEAM,tail,head,.14,ICE,1);
            d.flash(head,.42,ICE,1-t/7);
        }
        double f=unit(1-t/20);
        d.floor(ZODIAC,v.end,1,1.9*f,-t*.14,PURPLE,f);
        d.orbit(RING,v.end.add(0,1,0),1.4*f,t*.1,1.33,ICE,f);
    }

    static void gravityWell(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        d.target(null);
        Vec3 p=v.end;
        double u=unit((t-v.totalTicks)/9);
        if (t>=v.totalTicks) {
            d.floor(RING,p,1,3*ease(u),0,ICE,1-u);
            d.flash(p.add(0,.96,0),1.1*(1-u),PURPLE,1-u);
            d.burst(p,u,2.4,25,BLUE);
            return;
        }
        double r=v.radius, a=v.fade(t,6), angle=t*.035+t*t*.002;
        d.floor(ZODIAC,p,0,r,-t*.018,PURPLE,.92);
        d.floor(VORTEX,p,1,.84*r*a,angle,BLUE,.89);
        d.floor(VORTEX,p,2,.53*r*a,angle*1.8,PURPLE,.93);
        Vec3 center=p.add(0,1.14+.11*sin(t*.16),0);
        d.spark(GLOW,center,1.72*a,BLUE,1);
        d.spark(CORE,center,.61*a,0x592196,1);
        d.spark(CORE,center,.49*a,0x110521,1);
        d.orbit(RING,center,1.41*a,.06*t,.49,ICE,.96);
        d.orbit(VORTEX,center,1.24*a,.06*t,.49,PURPLE,.7);
        for (int i=0;i<34;i++) {
            double f=(t/29+i*.618034)%1;
            Vec3 prev=null;
            for (int j=0;j<=4;j++) {
                double s=unit(f-.018*(4-j));
                Vec3 q=p.add(radial(i*2.4+s*s*7,r*(1-s)*a)).add(0,.11+s*(1+.26*cos(i)),0);
                if (prev!=null) d.strip(BEAM,prev,q,.057,i%2==0?BLUE:PURPLE,j*.2*a);
                prev=q;
            }
            d.spark(STAR,prev,.12,ICE,a);
        }
    }

    static void arcaneOverload(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        Vec3 p=v.caster(pt);
        if (t<23) {
            d.floor(ZODIAC,v.start,2,v.radius*ease(t/5),t*.042,GOLD,1-t/23);
            d.column(v.start,1.67,5*ease(t/9),PURPLE,.53*(1-t/23));
            d.burst(v.start,t/23,1.9,26,GOLD);
        }
        double a=v.fade(t,18);
        d.floor(ZODIAC,p,0,1.25,t*.048,PURPLE,a);
        d.floor(DASH,p,1,.91,-t*.063,GOLD,a);
        Vec3 q=p.add(0,1,0);
        for (int i=-1;i<=1;i+=2) {
            double theta=t*.045+i*.6;
            d.orbit(DASH,q,1.08,theta,i*.64,GOLD,a);
            d.orbit(RING,q,1.05,theta,i*.64,PURPLE,.82*a);
            for (int j=0;j<3;j++) {
                double f=j*TAU/3+i*t*.095;
                Vec3 gem=q.add(radial(theta,1.06*cos(f)))
                    .add(radial(theta+PI/2,1.06*sin(f)*cos(.64))).add(0,i*1.06*sin(f)*sin(.64),0);
                d.spark(GLOW,gem,.3,BLUE,a);
                d.spark(GEM,gem,.19,PURPLE,a);
            }
        }
    }

    static void arcaneOverloadBreak(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        double r=v.radius*ease(t/7);
        d.floor(RING,v.start,0,r,0,WHITE,v.fade(t,10));
        d.column(v.start,r,1.68,PURPLE,.62*v.fade(t,14));
        d.burst(v.start,t/18,v.radius,56,PURPLE);
        for (int id:v.extraEntityIds) {
            Entity e=v.entity(id);
            if (e==null) continue;
            d.target(e);
            d.burst(e.getPosition(pt),t/15,1,10,WHITE);
        }
    }

    static void starBarrage(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        Entity e=v.entity(v.casterEntityId);
        if (e==null) return;
        Vec3 q=e.getEyePosition(pt), right=side(e.getViewVector(pt));
        for (int i=0;i<5;i++) {
            double f=t-3*(i+1);
            double a=unit((f+5)/4)*unit(1-f/12);
            Vec3 p=q.add(0,.55+.12*abs(i-2),0).add(right.scale(1.1*sin((i-2)*.42)));
            d.spark(ZODIAC,p,.29*a,PURPLE,a);
            d.spark(RING,p,.31*a,GOLD,a);
            d.flash(p,.32*unit(1-abs(f)/4),ICE,a);
        }
    }
}
