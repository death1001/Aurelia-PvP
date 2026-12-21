package pvp.joker.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/** Geometry coordinates relative to the camera, or relative to a projectile with a local eye. */
record Carnival(VertexConsumer sink, Matrix4f matrix, Vec3 eye) {
    static final int LIME=0xaaff40, LILAC=0xcf67ff, GOLD=0xffc23b, WHITE=0xffffff, ROSE=0xff326b;
    static final double TAU=2*PI;
    static final Vec3 UP=new Vec3(0,1,0);
    static Vec3 polar(double a,double radius,double height) {
        return new Vec3(radius*cos(a),height,radius*sin(a));
    }
    static int tint(int i) {
        return switch(i&3) {case 0->GOLD;case 1->LIME;case 2->ROSE;default->LILAC;};
    }
    void point(Vec3 p,int tile,int u,int v,int rgb,int alpha) {
        sink.vertex(matrix,(float)p.x,(float)p.y,(float)p.z)
            .color(rgb>>16&255,rgb>>8&255,rgb&255,min(255,alpha))
            .uv(((tile%4)*64+.5f+63*u)/256,((tile/4)*64+.5f+63*v)/256)
            .overlayCoords(0,10).uv2(240,240).normal(0,1,0).endVertex();
    }
    void quad(int tile,Vec3 p,Vec3 right,Vec3 up,int rgb,int alpha) {
        if(alpha<=0) return;
        point(p.subtract(right).subtract(up),tile,0,1,rgb,alpha);
        point(p.add(right).subtract(up),tile,1,1,rgb,alpha);
        point(p.add(right).add(up),tile,1,0,rgb,alpha);
        point(p.subtract(right).add(up),tile,0,0,rgb,alpha);
    }
    void sprite(int tile,Vec3 p,double w,double h,double roll,int color,int alpha) {
        Vec3 n=eye.subtract(p).normalize();
        Vec3 r=(abs(n.y)>.98?new Vec3(0,0,1):UP).cross(n).normalize();
        Vec3 u=n.cross(r);
        quad(tile,p,r.scale(cos(roll)*w).add(u.scale(sin(roll)*w)),
                u.scale(cos(roll)*h).subtract(r.scale(sin(roll)*h)),color,alpha);
    }
    void strip(Vec3 a,Vec3 b,double width,int color,int alpha) {
        Vec3 dir=b.subtract(a);
        Vec3 side=dir.cross(eye.subtract(a)).normalize();
        quad(8,a.lerp(b,.5),side.scale(width),dir.scale(.5),color,alpha);
    }
    void floor(Vec3 p,double radius,double a,int tile,int alpha) {
        quad(tile,p,polar(a,radius,0),polar(a-PI/2,radius,0),WHITE,alpha);
    }
    void confetti(Vec3 p,double f,double radius,int count,boolean chocolate) {
        for(int i=0;i<count;i++) {
            double a=i*2.4;
            Vec3 q=p.add(polar(a+.24*f,radius*f*(.55+.15*(i%4)),f*(2+i%5)-5*f*f));
            if(chocolate) {
                sprite(14,q,.085+.055*abs(cos(a)),.13+f*.08,a+f*5,WHITE,(int)(255*(1-f)));
                strip(q,q.add(0,.22*f,0),.025,0x17120b,(int)(230*(1-f)));
            } else sprite(i%6==0?10:8,q,.025+.04*abs(cos(a+f*11)),.095,a+f*8,
                          tint(i),(int)(240*(1-f)));
        }
    }
    void stage(Vec3 p,double r,double age,double left) {
        double open=min(1,max(.001,age/18)), fade=min(1,left/18);
        boolean far=p.distanceToSqr(eye)>42*42;
        double t=age*.04, rise=min(open,fade);
        int gold=(int)((left<60?170+75*sin(age*.5):210)*fade);
        floor(p,r*open,t*.16,13,(int)(67*fade));
        floor(p.add(0,.025,0),r*open,t*.16,12,(int)(152*fade));
        if(age<20) confetti(p.add(0,2,0),age/20,r,48,false);
        if(left<20) confetti(p.add(0,2,0),1-left/20,r,48,false);
        for(int i=0;i<16;i++) {
            double a=TAU*i/16, next=a+TAU/16;
            int color=i%2==0?LIME:LILAC;
            Vec3 foot=p.add(polar(a,r*open,0));
            Vec3 crown=foot.add(0,3.8*rise,0);
            Vec3 middle=p.add(polar((a+next)/2,r*open,3.2*rise));
            strip(foot,p.add(polar(next,r*open,0)),.046,color,gold);
            strip(crown,middle,.028,GOLD,gold);
            strip(middle,p.add(polar(next,r*open,3.8*rise)),.028,GOLD,gold);
            sprite(9,middle,.54,.54,0,GOLD,gold);
            sprite(10,crown,.28,.28,t,GOLD,gold);
            double lift=min(1,max(0,(age-i*.65)/14))*fade;
            Vec3 card=foot.add(0,lift*(1.82+.22*sin(t*2+i)),0);
            quad(i%4,card,polar(a+PI/2+(1-lift)*PI,.83,0),UP.scale(1.24*lift),WHITE,(int)(125*lift));
            Vec3 last=crown;
            int steps=far?3:8;
            for(int k=1;k<=steps;k++) {
                double f=(double)k/steps;
                Vec3 q=p.add(polar(a,r*open*(1-f),rise*(3.8+6*f*f)));
                strip(last,q,.048,color,(int)(155*fade));
                if(!far && k%2==0) sprite(9,q,.38,.38,0,color,gold);
                last=q;
            }
            if(!far) {
                double f=(age/52+i*.618)%1;
                sprite(8,foot.add(polar(a+.6,-f,4*(1-f))),.05,.12,t*3+i,tint(i),175);
                if(i%4==0) {
                    Vec3 high=p.add(polar(a+t,4,7*rise));
                    Vec3 low=p.add(polar(a+t*1.8,8,.1));
                    quad(15,low.lerp(high,.5),polar(a+t*1.8+PI/2,1.2,0),
                         high.subtract(low).scale(.5),color,(int)(56*rise));
                }
            }
        }
        Vec3 peak=p.add(0,9.8*rise,0);
        sprite(9,peak,2.6,2.6,0,0x9cba2d,gold);
        for(int i=0;i<5;i++) {
            double drip=(age*.043+i*.37)%1;
            Vec3 q=peak.add(polar(i*2.4,.45,-.3-drip*drip*1.6));
            sprite(14,q,.14,.14+drip*.12,0,WHITE,(int)(gold*(1-drip)));
        }
        sprite(14,peak,.75,.75,.16*sin(t),WHITE,gold);
    }
    void dance(Vec3 p,double t,int alpha) {
        floor(p,1.55,t*.12,12,alpha);
        for(int i=0;i<4;i++) {
            double a=i*PI/2+t*.13;
            Vec3 q=p.add(polar(a,1.08,.93+.29*sin(2*a+t*.06)));
            sprite(i,q,.23,.34,.4*sin(a),WHITE,alpha);
            sprite(9,q,.56,.56,0,tint(i),alpha/2);
            for(int k=0;k<6;k++) {
                double b=a-k*.12;
                strip(p.add(polar(b,1.08,.93+.29*sin(2*b+t*.06))),
                      p.add(polar(b-.12,1.08,.93+.29*sin(2*(b-.12)+t*.06))),
                      .016,tint(i),alpha*(6-k)/7);
            }
            if(t<16) {
                Vec3 top=p.add(polar(a,1.85,3.7));
                quad(15,p.lerp(top,.5),polar(a+PI/2,.35,0),top.subtract(p).scale(.5),tint(i),120);
            }
        }
        if(t<20) confetti(p,t/20,2,30,false);
    }
    void flight(Vec3 velocity,int suit,double t) {
        Vec3 d=velocity.normalize();
        Vec3 side=d.cross(abs(d.y)>.98?new Vec3(1,0,0):UP).normalize();
        Vec3 up=side.cross(d);
        double length=min(4.6,t*velocity.length());
        for(int strand=0;strand<2;strand++) {
            Vec3 prev=Vec3.ZERO;
            for(int i=1;i<=16;i++) {
                double f=i/16.,a=f*TAU+t*.65+strand*PI;
                Vec3 q=d.scale(-f*length).add(side.scale(.14*cos(a))).add(up.scale(.14*sin(a)));
                strip(prev,q,.035*(1-f*.85),strand==0?LIME:LILAC,(int)(240*(1-f)));
                if(i%5==0 && strand==0) sprite(suit,q,.15,.22,a,WHITE,(int)(133*(1-f)));
                prev=q;
            }
        }
        sprite(9,Vec3.ZERO,.59,.59,0,GOLD,188);
        sprite(suit,Vec3.ZERO,.2,.29,t*.63,WHITE,240);
    }
}
