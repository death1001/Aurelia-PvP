package pvp.classskills.vfx;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pvp.classskills.vfx.ClassVfxRenderer.ActiveVfx;
import static java.lang.Math.*;
import static pvp.classskills.vfx.ClassVfxDraw.*;

final class WarriorVfx {
    static void ironWill(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        Vec3 p=v.caster(pt);
        if (t<20) {
            double u=unit(t/6)-1;
            d.floor(IRON,v.start,1,v.radius*(1+2.3*u*u*u+1.3*u*u),0,0xe69549,1-t/20);
            d.floor(RING,v.start,2,2.3*ease(t/12),0,GOLD,unit(1-t/14));
            d.burst(v.start,t/17,2,26,GOLD);
        }
        double a=v.fade(t,20);
        if (a<1) a*=.73+.27*cos(t*1.3);
        d.floor(HEX,p,0,1.07,t*.036,GOLD,a);
        for (int i=0;i<4;i++) {
            double angle=i*PI/2+.035*t;
            Vec3 center=p.add(radial(angle,.99)).add(0,.73,0);
            d.plane(SHIELD,center,radial(angle+PI/2,.49),Y.scale(.56),0xffa34d,.79*a);
            d.spark(GEM,center,.13,GOLD,a);
            for (int j=-3;j<3;j++) {
                Vec3 left=p.add(radial(angle+j*.18,1.08)).add(0,1.08,0);
                Vec3 right=p.add(radial(angle+(j+1)*.18,1.08)).add(0,1.08,0);
                d.strip(BEAM,left,right,.057,GOLD,a);
            }
        }
    }

    static void earthshatter(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        Vec3 p=v.start;
        double r=v.radius, a=v.fade(t,17);
        d.floor(FAULT,p,0,r,0,FIRE,a);
        d.floor(IRON,p,1,r*.57*ease(t/6),-.02*t,GOLD,.8*a);
        d.floor(RING,p,2,r*ease(t/13),0,GOLD,unit(1-t/22));
        if (t<22) for (int i=0;i<8;i++) {
            for (int j=0;j<6;j++) {
                double f=unit((t-j)/17);
                Vec3 q=p.add(radial(i*PI/4+.067*sin(j*4),r*ease(f)*(1-.08*j)))
                    .add(0,.1+sin(PI*f)*(1.9-.2*j),0);
                d.spark(j%2==0?GEM:STAR,q,.22,j%2==0?FIRE:GOLD,1-f);
            }
        }
        if (t<15) for (int id:v.extraEntityIds) {
            Entity e=v.entity(id);
            if (e==null) continue;
            d.target(e);
            d.burst(e.getPosition(pt).add(0,.45,0),t/15,1.4,14,GOLD);
        }
    }

    static void charge(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        if (t<10) {
            Vec3 p=v.caster(pt), dir=v.end.subtract(v.start).normalize(), side=side(dir);
            Vec3 tip=p.add(dir.scale(1.75)).add(0,.9,0);
            for (int sign=-1;sign<=1;sign+=2) {
                Vec3 wing=p.add(side.scale(sign*1.2)).add(0,.46,0);
                d.strip(BEAM,tip,wing,.46,FIRE,1);
                d.strip(BEAM,tip,wing,.12,GOLD,1);
                d.trail(v,p,pt,side.scale(sign*.48).add(0,.52,0),FIRE,GOLD);
            }
            for (Vec3 q:v.history) d.spark(GLOW,q.add(0,.77,0),.55,0x291920,.52);
            return;
        }
        Vec3 p=v.stop==null?v.end:v.stop;
        double f=t-10;
        d.floor(HEX,p,0,v.radius,0,FIRE,v.fade(t,6));
        d.floor(IRON,p,1,v.radius*.74,-.08*f,GOLD,v.fade(t,9));
        d.floor(RING,p,2,v.radius*ease(f/8),0,WHITE,unit(1-f/13));
        d.burst(p,f/14,v.radius,18,GOLD);
    }

    static void bloodExecute(ClassVfxDraw d, ActiveVfx v, double t, float pt) {
        Vec3 p=v.caster(pt);
        double a=v.fade(t,18);
        if (t<19) {
            d.floor(BLADE,v.start,2,v.radius*ease(t/4),.12*t,RED,1-t/19);
            d.column(v.start,1.56,4*ease(t/6),0xb00931,.72*(1-t/19));
        }
        d.floor(BLADE,p,0,1.26,-.063*t,RED,a);
        d.floor(HEX,p,1,.73,.091*t,0xc51a35,a);
        for (int i=0;i<13;i++) {
            double u=(t/21+i*.618)%1;
            Vec3 q=p.add(radial(i*2.4+u*2,.76)).add(0,2*u,0);
            d.spark(STAR,q,.136,RED,a*sin(PI*u));
        }
        for (int i=0;i<2;i++) {
            Vec3 prev=p;
            for (int j=0;j<=9;j++) {
                Vec3 q=p.add(radial(i*PI+t*.15+j*.18,.74+.15*sin(j*7.8+t*2))).add(0,.15+j*.164,0);
                if (j>0) d.strip(BEAM,prev,q,.052,0xdf0834,a);
                prev=q;
            }
        }
        d.trail(v,p,pt,Y.scale(.84),0x950429,RED);
    }
}
