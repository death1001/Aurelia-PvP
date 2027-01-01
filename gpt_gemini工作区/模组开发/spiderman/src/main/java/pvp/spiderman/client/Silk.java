package pvp.spiderman.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/** Camera-facing strips. Coordinates relative to the current render origin. */
record Silk(VertexConsumer buffer, Matrix4f matrix, Vec3 eye) {
    static final int ICE=0x68deff, WHITE=0xeaffff, RED=0xff2446, GOLD=0xffab27;
    static final double TAU=2*PI;

    static Vec3 radial(double angle,double r,double y) {
        return new Vec3(cos(angle)*r,y,sin(angle)*r);
    }

    void vertex(Vec3 p,int rgb,int alpha) {
        buffer.vertex(matrix,(float)p.x,(float)p.y,(float)p.z)
            .color(rgb>>16,(rgb>>8)&255,rgb&255,alpha).endVertex();
    }

    // Winding faces the eye. Feather both edges without a shader-pack dependency.
    void line(Vec3 a,Vec3 b,double w,int rgb,int alpha) {
        if(alpha<=0) return;
        Vec3 normal=b.subtract(a).cross(eye.subtract(a));
        if(normal.lengthSqr()<1e-12) return;
        double width=max(w,min(.065,eye.distanceTo(a)*.00125));
        Vec3 side=normal.scale(width/sqrt(normal.lengthSqr()));
        Vec3 lo=a.subtract(side), hi=a.add(side), endLo=b.subtract(side), endHi=b.add(side);
        vertex(lo,rgb,alpha);
        vertex(hi,rgb,alpha);
        vertex(endHi,rgb,alpha);
        vertex(endLo,rgb,alpha);
        if(alpha<90 || w<.014) return;
        Vec3 fringe=side.scale(2.7);
        vertex(a.subtract(fringe),rgb,0);
        vertex(lo,rgb,alpha/2);
        vertex(endLo,rgb,alpha/2);
        vertex(b.subtract(fringe),rgb,0);
        vertex(hi,rgb,alpha/2);
        vertex(a.add(fringe),rgb,0);
        vertex(b.add(fringe),rgb,0);
        vertex(endHi,rgb,alpha/2);
    }

    static Vec3 hand(net.minecraft.world.entity.Entity caster,float pt) {
        Vec3 look=caster.getViewVector(pt);
        double side=caster instanceof net.minecraft.world.entity.LivingEntity living
                && living.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT ? -.31 : .31;
        return caster.getEyePosition(pt).add(look.scale(.54))
                .add(look.cross(new Vec3(0,1,0)).normalize().scale(side)).add(0,-.29,0);
    }

    // A scalloped rosette in the impact plane, with tapered rays beyond the rim.
    void bloom(Vec3 c,double radius,double phase,int color,int alpha) {
        Vec3 n=eye.subtract(c).normalize();
        if(n.lengthSqr()<.5 || radius<=0) return;
        Vec3 u=n.cross(abs(n.y)>.96?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 v=n.cross(u);
        Vec3[] tips=new Vec3[12];
        for(int i=0;i<12;i++) {
            double a=phase+TAU*i/12;
            tips[i]=u.scale(radius*cos(a)).add(v.scale(radius*sin(a)));
        }
        for(int i=0;i<12;i++) {
            Vec3 dir=tips[i], next=tips[(i+1)%12];
            line(c,c.add(dir),.018,WHITE,alpha);
            line(c.add(dir.scale(1.04)),c.add(dir.scale(i%3==0?1.62:1.21)),.027,color,alpha);
            for(int k=1;k<=3;k++) {
                double f=k*.31;
                Vec3 mid=c.add(dir.add(next).scale(f*.425));
                line(c.add(dir.scale(f)),mid,.013,color,alpha);
                line(mid,c.add(next.scale(f)),.013,color,alpha);
            }
        }
    }

    // Small camera-facing target seal. Depth-tested: never an x-ray marker.
    void badge(Vec3 c,double radius,int color,int alpha) {
        if(radius<=.001 || alpha<=0) return;
        Vec3 n=eye.subtract(c).normalize();
        if(n.lengthSqr()<.5) return;
        Vec3 u=n.cross(abs(n.y)>.96?new Vec3(1,0,0):new Vec3(0,1,0)).normalize().scale(radius);
        Vec3 v=n.cross(u);
        Vec3 l=c.subtract(u), r=c.add(u), top=c.add(v.scale(.83)), bot=c.subtract(v.scale(.83));
        line(l,top,.022,color,alpha); line(top,r,.022,WHITE,alpha);
        line(r,bot,.022,color,alpha); line(bot,l,.022,WHITE,alpha);
        line(c.subtract(v.scale(.46)),c.add(v.scale(.46)),.024,WHITE,alpha);
    }

    void tug(Vec3 c,Vec3 motion,int color,int alpha) {
        if(motion.lengthSqr()<.04) return;
        Vec3 axis=motion.normalize(), side=axis.cross(eye.subtract(c)).normalize();
        if(side.lengthSqr()<.5) return;
        for(int i=0;i<2;i++){
            Vec3 apex=c.subtract(axis.scale(i*.32)),tail=apex.subtract(axis.scale(.28));
            line(tail.add(side.scale(.18)),apex,.035,color,alpha);
            line(tail.subtract(side.scale(.18)),apex,.035,color,alpha);
        }
    }

    void ring(Vec3 c,double radius,int steps,double w,int rgb,int alpha) {
        Vec3 a=c.add(radius,0,0);
        for(int i=1;i<=steps;i++) {
            Vec3 b=c.add(radial(TAU*i/steps,radius,0));
            line(a,b,w,rgb,alpha);
            a=b;
        }
    }

    void web(Vec3 c,double r,int color,int alpha) {
        for(int i=0;i<8;i++) {
            double a=i*TAU/8;
            line(c,c.add(radial(a,r,0)),.016,color,alpha);
            for(double k:new double[]{.45,.82}) {
                Vec3 mid=c.add(radial(a+PI/8,r*k*.78,0));
                line(c.add(radial(a,r*k,0)),mid,.012,WHITE,alpha);
                line(mid,c.add(radial(a+PI/4,r*k,0)),.012,WHITE,alpha);
            }
        }
    }

    void cable(Vec3 a,Vec3 b,double t,double slack,boolean pull) {
        Vec3 axis=b.subtract(a).normalize();
        Vec3 u=axis.cross(abs(axis.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 v=axis.cross(u);
        for(int strand=0;strand<2;strand++) {
            Vec3 prev=a;
            for(int i=1;i<=24;i++) {
                double f=i/24., phase=f*TAU*3+t+strand*PI;
                Vec3 p=a.lerp(b,f).add(0,-sin(f*PI)*slack,0)
                    .add(u.scale(.026*cos(phase))).add(v.scale(.026*sin(phase)));
                boolean pulse=pull && abs(f-(1-t/10))<.09;
                line(prev,p,pulse?.055:.022,pulse?GOLD:strand==0?WHITE:pull?RED:ICE,245);
                prev=p;
            }
        }
    }
}
