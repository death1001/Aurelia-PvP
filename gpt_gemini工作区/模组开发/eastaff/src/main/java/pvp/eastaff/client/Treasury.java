package pvp.eastaff.client;

import java.util.*;
import net.minecraft.world.phys.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.sounds.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import pvp.eastaff.*;
import static pvp.eastaff.client.Fx.*;

/** Only confirmed impacts may leave a sword. Each sword shares one of six profiles. */
final class Treasury {
    private record Blade(Vec3 floor,Vec3 up,Vec3 side,Vec3 front,double length,double depth,
                         int style,int hit,int dissolve,AABB bounds){}
    private static final double[] WIDTH={.072,.118,.034,.084,.095,.063};
    private static final double[] GUARD={.24,.29,.14,.26,.17,.22};
    private static final int[] INLAY={0xffb335,0xff7826,0xffeb9f,0xffad35,0xfffaf0,0xff853e};
    private final List<Blade> swords=new ArrayList<>();
    private final Net.Crown cast;
    private final int finish;
    private long last=-1;
    private boolean chime;
    Treasury(Net.Crown c){
        cast=c;
        finish=(c.waves()-1)*c.period()+c.warning();
    }
    void impact(Net.Wave wave,Vec3[] tops){
        if(!wave.impact())return;
        for(var col:wave.cols()){
            int i=col.i();
            Vec3 top=tops[i],floor=new Vec3(top.x,col.y(),top.z);
            if(col.y()<=world.getMinBuildHeight()+.02)continue;
            double r=Pattern.jitter(cast.seed(),i),phi=r*Math.PI*2;
            double tilt=Pattern.jitter(~cast.seed(),i)*.312;
            Vec3 side=new Vec3(Math.cos(phi),0,Math.sin(phi));
            Vec3 up=Y.scale(Math.cos(tilt)).add(side.scale(Math.sin(tilt)));
            Vec3 front=side.cross(Y);
            double radius=Math.hypot(floor.x-cast.pos().x,floor.z-cast.pos().z);
            swords.add(new Blade(floor,up,up.cross(front),front,1.32+.87*Pattern.jitter(cast.seed()+5,i),.3+.3*r,
                i%6,wave.n()*cast.period()+cast.warning(),finish+100+(int)(radius*36/cast.radius()),
                new AABB(floor,floor.add(0,2.6,0)).inflate(1)));
        }
    }
    void particles(long t,Vec3 eye,int[] quota){
        if(t==last)return;
        last=t;
        long age=t-cast.start();
        if(age>=finish+100&&!chime){
            chime=true;
            world.playLocalSound(eye.x,eye.y,eye.z,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1,.64f,false);
        }
        for(var b:swords){
            if(quota[0]<=0)break;
            var p=b.floor;
            if(eye.distanceToSqr(p)>32*32)continue;
            long dt=age-b.hit,fade=age-b.dissolve;
            if(dt>=0&&dt<2){
                var state=world.getBlockState(BlockPos.containing(p.add(0,-.05,0)));
                if(!state.isAir())world.addParticle(new BlockParticleOption(ParticleTypes.BLOCK,state),p.x,p.y+.06,p.z,b.side.x*.13,.16,b.side.z*.13);
                world.addParticle(ParticleTypes.FIREWORK,p.x,p.y+.08,p.z,-b.side.x*.1,.18,-b.side.z*.1);
                quota[0]--;
            }else if(fade>=0&&fade<13&&fade%3==0){
                var tip=p.add(b.up.scale(b.length*fade/13));
                world.addParticle(ParticleTypes.END_ROD,tip.x,tip.y+.12,tip.z,.008,.095,.005);
                quota[0]--;
            }
        }
    }
    static void segment(Draw d,Vec3 p,Vec3 q,Vec3 side,Vec3 front,double w,double w2,int tint,float alpha){
        Vec3 a=p.add(side.scale(w)),b=p.add(front.scale(w*.45)),c=p.subtract(side.scale(w)),e=p.subtract(front.scale(w*.45));
        Vec3 f=q.add(side.scale(w2)),g=q.add(front.scale(w2*.45)),h=q.subtract(side.scale(w2)),i=q.subtract(front.scale(w2*.45));
        quad(d.out(),d.pose(),d.eye(),a,b,g,f,0xfffbca,alpha);
        quad(d.out(),d.pose(),d.eye(),b,c,h,g,tint,alpha);
        quad(d.out(),d.pose(),d.eye(),c,e,i,h,0xffe288,alpha);
        quad(d.out(),d.pose(),d.eye(),e,a,f,i,tint,alpha);
    }
    void draw(Draw d,Frustum frustum,double t,boolean low){
        double age=t-cast.start();
        for(var b:swords){
            double ageHit=age-b.hit,fade=age-b.dissolve;
            if(fade>=14||ageHit<0||!frustum.isVisible(b.bounds))continue;
            var p=b.floor;
            double dist=d.eye().distanceToSqr(p);
            if(dist>115*115)continue;
            float alpha=(float)Math.min(1,(14-fade)/12);
            double scale=b.length;
            Vec3 axis=b.up;
            if(ageHit<6)axis=axis.add(b.side.scale(.07*Math.sin(ageHit*3)*(1-ageHit/6)));
            Vec3 guard=p.add(axis.scale(scale*.76)),end=p.add(axis.scale(scale));
            Vec3 start=p.add(axis.scale(-b.depth+Math.max(0,fade/14)*(scale+b.depth)));
            int k=b.style;
            int gold=fade>=-5?0xffffff:INLAY[k];
            if(dist>(low?144:1024)){
                d.beam(start,end,.055,gold,alpha);
                if(fade<10)d.beam(guard.subtract(b.side.scale(.16)),guard.add(b.side.scale(.16)),.033,0xffe5a2,alpha);
                continue;
            }
            if(fade<11){
                double width=WIDTH[k];
                segment(d,start,guard,b.side,b.front,width*(k==4?1.48:.66),width,gold,alpha);
                if(dist<256)d.beam(start.add(b.front.scale(.035)),guard.add(b.front.scale(.035)),.012,0xffffff,alpha);
                for(int side:new int[]{-1,1}){
                    var wing=guard.add(b.side.scale(GUARD[k]*side)).add(axis.scale((k%3-1)*.11));
                    segment(d,guard,wing,axis,b.front,.056,k%2==0?.004:.023,0xff9626,alpha);
                }
            }
            segment(d,fade<11?guard:start,end,axis.cross(b.front),b.front,.037,.025,0xc16723,alpha);
            segment(d,end.add(axis.scale(-.07)),end,b.side,b.front,.066,0,0xffe49b,alpha);
        }
    }
    void flight(Draw d,Frustum view,Scene scene,double t,boolean low){
        double age=t-cast.start();
        for(var wave:scene.waves.values()){
            double local=age-wave.n()*cast.period();
            if(wave.impact()||local<0||local>cast.warning())continue;
            for(var pillar:wave.cols()){
                int i=pillar.i(),k=i%6;
                Vec3 top=scene.tops[i];
                double speed=.85+.35*Pattern.jitter(cast.seed()^0x517cc1b727220a95L,i);
                double length=Math.max(1.8,cast.warning()*.86)/speed;
                double u=Math.max(0,1+(local-cast.warning())/length);
                double drop=(top.y-pillar.y())*Math.pow(u,1.35);
                Vec3 tip=top.add(0,-Math.max(.45,drop),0);
                if(!view.isVisible(new AABB(tip,tip.add(0,3,0)).inflate(.45)))continue;
                double a=Pattern.jitter(cast.seed(),i)*6.283;
                Vec3 side=new Vec3(Math.cos(a),0,Math.sin(a));
                Vec3 hand=tip.add(0,1.5,0);
                if(low||tip.distanceToSqr(d.eye())>56*56)d.beam(tip,hand,.067,0xffdd74,1);
                else{
                    segment(d,tip,hand,side,side.cross(Y),0,WIDTH[k],INLAY[k],1);
                    d.beam(hand.subtract(side.scale(GUARD[k])),hand.add(side.scale(GUARD[k])),.05,0xffb739,1);
                    d.beam(hand,hand.add(0,.45,0),.045,0xffe7a1,1);
                }
            }
        }
    }
    void halos(Draw d,double t){
        double age=t-cast.start();
        for(var b:swords){
            double dt=age-b.hit;
            if(dt>=0&&dt<6&&b.floor.distanceToSqr(d.eye())<1600)
                d.ring(b.floor.add(0,.035,0),.18+dt*.17,dt*.22,0xffca51,(float)(1-dt/6));
        }
    }
}
