package pvp.classskills.vfx;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pvp.classskills.vfx.ClassVfxRenderer.ActiveVfx;
import static java.lang.Math.*;
import static pvp.classskills.vfx.ClassVfxDraw.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import java.util.List;

final class ArcherVfx {
    // Mirror the server fan and ground search once, when the cast packet arrives.
    static Vec3[] traps(ClientLevel world,ActiveVfx v) {
        Vec3[] points=new Vec3[3];
        Vec3 f=v.end.subtract(v.start);
        double heading=atan2(f.z,f.x);
        for (int i=0;i<3;i++) {
            Vec3 p=v.start.add(radial(heading+(i-1)*.48,1.85));
            BlockPos top=BlockPos.containing(p.x,p.y+1,p.z);
            for (int j=0;j<=5;j++) {
                BlockPos b=top.below(j);
                if (!world.getBlockState(b).getCollisionShape(world,b).isEmpty()) {
                    p=new Vec3(p.x,b.getY()+1,p.z);
                    break;
                }
            }
            points[i]=p;
        }
        return points;
    }

    static void trigger(List<ActiveVfx> active,ActiveVfx hit) {
        for (ActiveVfx v:active) {
            if (v.traps==null || v.casterEntityId!=hit.casterEntityId) continue;
            for (int i=0;i<3;i++) {
                Vec3 p=v.traps[i];
                if (p!=null && hypot(p.x-hit.start.x,p.z-hit.start.z)<.05) {
                    v.traps[i]=null;
                    return;
                }
            }
        }
    }

    static void windLeap(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        if (t<12) {
            d.floor(WINGS,v.start,1,2*ease(t/4),0,WHITE,1-t/12);
            d.floor(RING,v.start,0,2.6*ease(t/12),0,GREEN,1-t/12);
            d.trail(v,v.caster(pt),pt,Y.scale(.62),GREEN,ICE);
        }
        for (int i=0;i<3;i++) {
            Vec3 p=v.traps[i];
            if (p==null) continue;
            double a=(.64+.18*sin(t*.16+i))*v.fade(t,8);
            d.floor(RING,p,i,v.radius,0,ICE,a);
            d.floor(THORN,p,i,.49,t*.027,ICE,a);
        }
    }

    static void trapTrigger(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        d.target(null);
        if (t<18) {
            double h=ease(t/4)*unit((18-t)/8);
            for (int i=0;i<12;i++) {
                Vec3 p=v.start.add(radial(i*TAU/12,1.21)).add(0,h,0);
                d.plane(GEM,p,radial(i*TAU/12+PI/2,.29),
                    radial(i*TAU/12,(i%2==0?.47:-.47)*h).add(0,h,0),ICE,h);
            }
            d.floor(THORN,v.start,0,v.radius,t*.06,ICE,1-t/18);
        }
        for (int id:v.extraEntityIds) {
            Entity e=v.entity(id);
            if (e==null) continue;
            d.target(e);
            Vec3 p=e.getPosition(pt);
            if (t<v.totalTicks) {
                d.floor(SNOW,p,1,.94,t*.053,ICE,1);
                d.floor(THORN,p,2,.7,-t*.09,WHITE,.76);
            } else d.burst(p,(t-v.totalTicks)/7,1.44,16,ICE);
        }
    }

    static void hawkMark(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        if (t<10) {
            Vec3 dir=v.end.subtract(v.start).normalize(), right=side(dir);
            Vec3 prev=null;
            for (int i=-20;i<=20;i++) {
                double theta=i*.032, r=v.radius*t/10;
                Vec3 p=v.start.add(dir.scale(r*cos(theta))).add(right.scale(r*sin(theta)));
                if (prev!=null) d.strip(BEAM,prev,p,.31,GOLD,unit((10-t)/3));
                prev=p;
            }
        }
        for (int id:v.extraEntityIds) {
            Entity e=v.entity(id);
            if (e==null || !e.isAlive()) continue;
            d.target(e);
            Vec3 p=e.getPosition(pt), q=p.add(0,e.getBbHeight()+.57+.07*sin(t*.14),0);
            double a=v.fade(t,10);
            d.floor(DASH,p,0,.82,t*.036,GOLD,a);
            d.billboard(EYE,q,.41,t*.055,GOLD,a);
            d.spark(STAR,q,.25,RED,a);
            d.spark(WINGS,q,.55,GOLD,.7*a);
        }
    }

    static void piercingSnipe(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        Vec3 axis=v.end.subtract(v.start);
        Vec3 n=axis.normalize(), x=side(n), y=x.cross(n);
        double a=v.fade(t,18);
        d.strip(BEAM,v.start,v.end,.35,GREEN,a);
        d.strip(BEAM,v.start,v.end,.105,WHITE,a);
        for (int i=0;i<2;i++) {
            Vec3 prev=null;
            for (int j=0;j<=72;j++) {
                double f=j/72.0, theta=TAU*6*f+i*PI-t*.45;
                Vec3 q=v.start.add(axis.scale(f)).add(x.scale(.24*cos(theta))).add(y.scale(.24*sin(theta)));
                if (prev!=null) d.strip(BEAM,prev,q,.063,i==0?GOLD:GREEN,a);
                prev=q;
            }
        }
        for (int i=1;i<=4;i++) {
            double f=unit((t-i)/13), r=1.28*ease(f);
            d.plane(RING,v.start.add(axis.scale(i*.2)),x.scale(r),y.scale(r),WHITE,1-f);
        }
        for (int id:v.extraEntityIds) {
            Entity e=v.entity(id);
            if (e==null) continue;
            d.target(e);
            d.flash(e.getPosition(pt).add(0,e.getBbHeight()*.54,0),.95,GOLD,a);
        }
    }

    static void arrowRain(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        d.target(null);
        Vec3 p=v.end;
        double a=v.fade(t,5);
        d.floor(ARROWS,p,0,v.radius,.021*t,GREEN,a);
        d.floor(DASH,p,1,v.radius*.86,-.054*t,GOLD,a);
        d.orbit(ARROWS,p.add(0,9,0),v.radius,-.034*t,0,ICE,.54*a);
        for (int i=0;i<4;i++) {
            double dt=t-(10+15*i);
            if (dt>=0 && dt<8) {
                d.floor(RING,p,2,v.radius*ease((dt+1)/8),0,WHITE,(1-dt/8)*a);
                d.burst(p,dt/8,v.radius,22,GREEN);
            }
            if (dt< -10 || dt>4) continue;
            for (int j=0;j<40;j++) {
                double f=(dt+10-j%5)/10;
                if (f<0 || f>1) continue;
                Vec3 dest=p.add(radial(2.4*j+i,v.radius*.96*sqrt((j+.5)/40)));
                Vec3 head=dest.add(-1.8*(1-f),9*(1-f),.79*(1-f));
                Vec3 tail=head.add(-.43,2.15,.19);
                d.strip(BEAM,head,tail,.11,GREEN,.87*a);
                d.strip(BEAM,head,tail,.036,WHITE,a);
                d.spark(GEM,head,.088,WHITE,a);
            }
        }
    }
}
