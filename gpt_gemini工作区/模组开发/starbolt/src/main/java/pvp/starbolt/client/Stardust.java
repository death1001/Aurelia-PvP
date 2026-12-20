package pvp.starbolt.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pvp.starbolt.StarboltNet.S2CVfxPacket;
import static pvp.starbolt.client.StarboltDraw.*;
import static pvp.starbolt.StarboltNet.*;

/** Analytic particles. Seeds stay fixed for an event; age and velocity are measured in ticks. */
final class Stardust {
    private static final Layer[] NOVA={Layer.NOVA0,Layer.NOVA1,Layer.NOVA2,Layer.NOVA3,Layer.NOVA4,Layer.NOVA5};
    private static final int[] COUNTS={0,16,30,23,44,58,32,72,64};
    private static int remaining;
    private static final Map<Integer,Integer> used=new HashMap<>();
    static void begin(){
        remaining=640;
        used.clear();
    }
    private static double rand(double n){
        double x=Math.sin(n*34.389)*9823.193;
        return x-Math.floor(x);
    }
    static void draw(StarboltDraw d,S2CVfxPacket v,Vec3 origin,Vec3 center,Vec3 axis,
                     Entity actor,double age,double progress,double r){
        int type=v.type(), id=v.casterId();
        if(type<1 || type>8) return;
        double distance=d.eye.distanceTo(center);
        if(distance>64) return;
        int n=Math.min(Math.min(remaining,128-used.getOrDefault(id,0)),
            COUNTS[type]/(distance>36?5:distance>18?2:1));
        if(n<=0) return;
        used.merge(id,n,Integer::sum);
        remaining-=n;
        boolean self=d.first && actor==Minecraft.getInstance().player;
        boolean anchor=Motion.anchor(v);
        int color=anchor || type==7?LILAC:type==1 || type==3 || type==6?JADE:GOLD;
        Vec3 look=actor==null?axis:actor.getLookAngle();
        Vec3 side=side(look);
        double fade=1-progress;
        if(type==7) field(d,origin,r,age,Math.min(1,v.durationTicks()-age),distance);
        if(type==8 && !self && age<17) wings(d,center,look,side,age);
        if(type>=3 && type<=5 || type==7 && age<10 || type==8 && age<10){
            double t=Math.min(.999,age/10);
            Vec3 epicenter=type==8?center.add(0,1,0):origin;
            d.disc(NOVA[(int)(t*6)],epicenter,d.look,Math.min(r,1.8),.24,color,1-t);
            d.disc(Layer.HALO,epicenter,d.look,r*.72,0,color,.62*(1-t));
            if(type==5) d.beam(origin,origin.add(0,3.5*(1-t),0),.52,GOLD,1-t,0);
        }
        if(type<=2){
            for(int s:new int[]{-1,1}){
                Vec3 edge=origin.add(side(axis).scale(s*.45)).subtract(axis.scale(.31));
                d.beam(edge.lerp(origin,progress),origin,.045,color,.08,fade);
            }
            if(anchor) for(int i=0;i<3;i++){
                Vec3 u=radial(axis,age*.28+i*2.094);
                d.gem(origin.add(u.scale(.27+progress*.42)),u,.12,.055,age,JADE,fade);
            }
        }
        for(int i=0;i<n;i++){
            double seed=i+id*.73, k=rand(seed+17), b=rand(seed+4), angle=6.283*rand(seed+2);
            double t=age/(v.durationTicks()*(.54+.46*k));
            Vec3 p,vel;
            double alpha,size=.048+.092*b;
            int tint=i%5==0?WHITE:color;
            if(type==7){
                double u=(age/(19+17*k)+b)%1;
                double a=angle+u*u*5.4;
                p=origin.add(radial(UP,a).scale(r*(1-u)*.97)).add(0,.08+u*(.48+k),0);
                vel=radial(UP,a+1.95).scale(.35).add(0,.048,0);
                alpha=Math.sin(Math.PI*u)*Math.min(1,(v.durationTicks()-age)/10);
                tint=i%2==0?LILAC:JADE;
            } else if(type==8){
                double u=(age/(17+18*k)+b)%1;
                if(age>16 && i>19 && fade>.12) continue;
                p=center.add(radial(UP,angle+u*3).scale((.48+k)*(.61+u*.55)))
                    .add(0,(fade<.12?1-u:u)*(1.45+b),0);
                vel=new Vec3(0,fade<.12?-.21:.14,0);
                alpha=Math.sin(Math.PI*u)*Math.min(1,fade*16);
            } else if(type==6){
                double u=(age/11+b)%1;
                p=center.subtract(axis.scale(u*(1+2*k))).add(side(axis).scale((i%2==0?1:-1)*(.26+.56*u)))
                    .add(0,.12+k*.82,0);
                vel=axis.scale(.31);
                alpha=Math.sin(u*Math.PI)*Math.min(1,fade*4);
                if(i%4==0 && actor!=null && actor.onGround()){
                    p=p.add(0,-.08-k*.82,0); tint=WHITE;
                }
            } else {
                if(t>=1) continue;
                Vec3 dir=type<=2?axis:d.look.scale(-1);
                Vec3 transverse=radial(dir,angle);
                vel=transverse.scale(.32+k*.65).add(dir.scale(type<=2?(anchor?.6:i%3==0?-.65:.73):b*.72));
                double travel=r*(1-Math.exp(-3.3*t))*(.58+.61*b);
                p=origin.add(vel.scale(travel)).add(0,type>=3?-.54*t*t:0,0);
                vel=vel.scale(.36*(1-t));
                alpha=(1-t*t);
            }
            d.beam(p.subtract(vel),p,size*.62,tint,0,alpha);
            d.disc(type==6?Layer.PLUME:Layer.SHARD,p,d.look,size,angle+age*(b-.5),tint,alpha);
            if(i%4==0 && distance<28) d.disc(Layer.BURST,p,d.look,size*1.68,angle,tint,alpha*.85);
        }
    }
    private static void field(StarboltDraw d,Vec3 o,double r,double age,double alpha,double dist){
        if(dist>36) return;
        for(int i=0;i<6;i++){
            double a=i*Math.PI/3+age*.013;
            Vec3 p=o.add(radial(UP,a).scale(.91*r)).add(0,.28+.12*Math.sin(age*.23+i),0);
            Vec3 q=o.add(radial(UP,a+Math.PI/3).scale(.91*r)).add(0,.28+.12*Math.sin(age*.23+i+1),0);
            d.gem(p,UP,.23,.081,a+age*.12,LILAC,alpha);
            d.disc(Layer.HALO,p,d.look,.38,0,LILAC,alpha*.62);
            Vec3 from=p;
            for(int j=1;j<=8;j++){
                Vec3 next=p.lerp(q,j/8d);
                if(j<8) next=next.add(0,.34*(rand(i*9+j+Math.floor(age*.6))-.5),0);
                d.beam(from,next,.048,j%3==0?JADE:LILAC,alpha*.81,alpha*.81);
                from=next;
            }
        }
    }
    private static void wings(StarboltDraw d,Vec3 center,Vec3 look,Vec3 right,double age){
        Vec3 back=center.add(0,1.28,0).subtract(look.multiply(.33,0,.33));
        Vec3 core=center.add(0,1.31,0).add(look.scale(.47));
        for(int s:new int[]{-1,1}){
            Vec3 prev=back;
            for(int i=0;i<3;i++){
                float t=(float)(age-i*1.3);
                float fan=Motion.smooth(t/4),pull=Motion.smooth((t-7)/6);
                if(fan<=0 || pull>=1)continue;
                Vec3 direction=right.scale(s*(.9+.32*i)).add(0,1.17-.56*i,0);
                Vec3 p=back.add(direction.scale(fan)).lerp(core,pull).add(0,.58*Math.sin(Math.PI*pull),0);
                double a=fan*(1-pull);
                d.beam(prev,p,.041,GOLD,.86*a,a);
                d.beam(back,p,.16,JADE,.22*a,.92*a);
                d.gem(p,direction.normalize(),.48*a,.108*a,age*.27,GOLD,a);
                d.disc(Layer.BURST,p,d.look,.49,a,WHITE,a);
                d.disc(Layer.HALO,p,d.look,.48,a,GOLD,.31*a);
                prev=p;
            }
        }
    }
}

