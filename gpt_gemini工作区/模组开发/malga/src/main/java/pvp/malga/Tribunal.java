package pvp.malga;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.*;
import static pvp.malga.Art.*;

final class Tribunal {
    static boolean handles(Art a){return a.slot==0||a==CHAIN||a==RUSH;}
    private static final int GOLD=0xffce68,FIRE=0xff4812,IRON=0x341723,WHITE=0xffffff;
    private static final double TAU=2*Math.PI;
    private static final Vec3 UP=new Vec3(0,1,0);
    private final BufferBuilder buf;
    private final Matrix4f mat;
    private final Vec3 eye;
    private boolean far;
    Tribunal(BufferBuilder buf,Matrix4f m,Vec3 eye){this.buf=buf;this.mat=m;this.eye=eye;}
    static void draw(BufferBuilder buf,Matrix4f m,Vec3 eye,float sub,List<Duke> actors){
        if(DukeClient.tribunal==null||actors.stream().noneMatch(b->handles(of(b.cast()))))return;
        var fx=new Tribunal(buf,m,eye);
        RenderSystem.setShader(()->DukeClient.tribunal);
        DukeClient.tribunal.safeGetUniform("Clock").set((actors.get(0).now()%4096+sub)*.217f);
        RenderSystem.setShaderTexture(0,Malga.id("textures/fx/caldera.png"));
        buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        int detail=0;
        if(actors.size()>2)actors.sort(Comparator.comparingDouble(b->b.distanceToSqr(eye)));
        for(var b:actors)if(handles(of(b.cast()))){
            fx.far=b.distanceToSqr(eye)>1024||detail++>=2;
            fx.cast(b,sub);
        }
        var batch=buf.endOrDiscardIfEmpty();
        if(batch!=null)BufferUploader.drawWithShader(batch);
    }
    private static double sat(double x){return Math.max(0,Math.min(1,x));}
    private void vert(int tile,Vec3 p,int color,double a,double u,double v){
        buf.vertex(mat,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
           .uv((float)((tile%4+.006+u*.988)*.25),(float)((tile/4+.006+v*.988)*.25))
           .color(color>>16&255,color>>8&255,color&255,(int)(255*sat(a)*sat((p.distanceToSqr(eye)-.54)/2.1))).endVertex();
    }
    private void quad(int tile,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,double alpha){
        if(alpha<=.004)return;
        vert(tile,a,color,alpha,0,0);vert(tile,b,color,alpha,1,0);
        vert(tile,c,color,alpha,1,1);vert(tile,d,color,alpha,0,1);
    }
    private void panel(int tile,Vec3 p,Vec3 u,Vec3 v,int col,double alpha){
        quad(tile,p.subtract(u).subtract(v),p.add(u).subtract(v),p.add(u).add(v),p.subtract(u).add(v),col,alpha);
    }
    private void disk(int tile,Vec3 p,double r,double turn,int col,double alpha){
        Vec3 u=Arena.ray(turn).scale(r);
        panel(tile,p,u,u.cross(UP),col,alpha);
    }
    private void flare(int tile,Vec3 p,double w,double h,int col,double alpha){
        Vec3 n=eye.subtract(p);
        if(n.lengthSqr()<1.8)return;
        Vec3 x=n.cross(UP).normalize();
        panel(tile,p,x.scale(w),x.cross(n).normalize().scale(-h),col,alpha);
    }
    private void streak(Vec3 start,Vec3 end,double width,int col,double opacity){
        if(end.distanceToSqr(eye)<1.1)return;
        Vec3 side=end.subtract(start).cross(eye.subtract(start)).normalize().scale(width);
        quad(9,start.subtract(side),start.add(side),end.add(side),end.subtract(side),col,opacity);
    }
    private void cast(Duke b,float sub){
        var t=b.cast(); Art a=of(t);
        double age=b.age()+sub,h=age-a.hit,r=t.getDouble("r");
        if(age<0||age>=a.duration)return;
        Vec3 o=vec(t,"o").add(0,.055,0),d=vec(t,"d");
        if(a==CHAIN){
            for(int i=0;i<t.getInt("count");i++)chain(b,t,i,o,d,sub,h);
            return;
        }
        var pose=DukeClient.pose(b);
        Vec3 hammer=pose.anchor(b,0,b.getPosition(sub).add(d.scale(2)).add(0,1.3,0));
        if(h>=0&&pose.sparks!=t.getInt("seq")){
            pose.sparks=t.getInt("seq");pose.strike=hammer;
        }
        if(!far&&pose.tracked==b.now()&&h>=-6&&h<6)
            wake(pose,t.getInt("seq"),hammer,(int)age,h,a==RUSH);
        double heat=sat(1-Math.abs(h)/10);
        flare(11,hammer,2,2,WHITE,heat*.87);
        flare(10,hammer,1.55,.95,WHITE,heat);
        if(h>=0&&h<12){
            burst(pose.strike,t.getInt("seed"),h,a==RUSH);
            if(h<3)flare(10,pose.strike,3,2,WHITE,1-h/3);
        }
        if(a==RUSH)rush(b,sub,t,o,d,r,h,hammer,h<0?hammer:pose.strike);
        else sweep(a,o,d,r,Math.toRadians(t.getDouble("angle")),h,hammer);
    }
    // Sample the rendered bone only. Never join poses across casts or missing frames.
    private void wake(DukeClient.Pose pose,int seq,Vec3 hammer,int tick,double h,boolean rise){
        if(seq!=pose.trailSeq){
            Arrays.fill(pose.pathTicks,-1);
            pose.trailSeq=seq;
        }
        pose.hammerPath[tick%6]=hammer;
        pose.pathTicks[tick%6]=tick;
        Vec3 q=hammer;
        double fade=sat((h+6)/3)*sat((6-h)/3);
        for(int k=1;k<=5&&tick>=k;k++){
            int idx=(tick-k)%6;
            if(pose.pathTicks[idx]!=tick-k)break;
            Vec3 p=pose.hammerPath[idx];
            if(p.distanceToSqr(q)>36)break;
            Vec3 side=rise?new Vec3(.63,0,.16):UP.scale(.6);
            double u=1-k/6.;
            quad(12,p.subtract(side.scale(u)),q.subtract(side.scale(u+.167)),
                q.add(side.scale(u+.167)),p.add(side.scale(u)),WHITE,fade*u*.92);
            streak(p,q,.33*u,GOLD,fade*u);
            flare(4,p,.33*u,.67*u,WHITE,fade*u);
            q=p;
        }
    }
    private void burst(Vec3 p,int seed,double h,boolean rising){
        Random rng=new Random(seed);
        for(int i=0;i<(far?14:48);i++){
            double t=h-rng.nextDouble()*.84,life=6+rng.nextDouble()*6;
            if(t<0||t>=life)continue;
            Vec3 v=Arena.ray(i*2.39996+seed*.001).scale(.13+rng.nextDouble()*.43)
                    .add(0,(rising?.52:.08)+rng.nextDouble()*.58,0);
            Vec3 q=p.add(v.scale(t)).add(0,-.043*t*t,0);
            if(q.y<p.y-.35)continue;
            double fade=sat((life-t)*.43);
            if(i%7==0)flare(5,q,.28+t*.056,.3+t*.063,WHITE,.65*fade);
            else{
                Vec3 tail=v.add(0,-.086*t,0).scale(i%3==0?1.8:.68);
                streak(q.subtract(tail),q,.105,FIRE,fade);
                streak(q.subtract(tail.scale(.84)),q,.041,GOLD,fade);
            }
        }
    }
    private void rail(Vec3 a,Vec3 b,double w,int color,double alpha){
        Vec3 s=b.subtract(a).cross(UP).normalize().scale(w);
        quad(15,a.subtract(s),a.add(s),b.add(s),b.subtract(s),color,alpha);
    }
    private void sweep(Art a,Vec3 o,Vec3 d,double r,double angle,double h,Vec3 hammer){
        double dir=a==A2?-1:1,fade=sat(1-h/8),power=a==A3?1.45:1;
        if(fade<=0)return;
        int n=far?24:60;
        for(int s:new int[]{-1,1}){
            Vec3 end=o.add(d.yRot((float)(s*angle)).scale(r));
            rail(o,end,.074,FIRE,fade);
            rail(o,end,.024,GOLD,fade);
        }
        Vec3 last=null,back=null,tip=null;
        for(int i=0;i<=n;i++){
            double f=i/(double)n,x=(2*f-1)*dir;
            Vec3 v=d.yRot((float)(x*angle)),edge=o.add(v.scale(r));
            double taper=Math.sin(Math.PI*f),y=.28+(a==A3?.26:1.02)+x*.31;
            double reach=sat((h+2.3)*.4);
            Vec3 inner=o.add(v.scale(r*(.36+.42*f))).add(0,Math.max(.08,y-.38*power*taper),0);
            Vec3 outer=o.add(v.scale(r*(.87+.1*taper))).add(0,y+.42*taper*power,0);
            if(i>0){
                quad(15,o,o,edge,last,FIRE,(h<0?.14:.24)*fade);
                rail(last,edge,.105,FIRE,fade);
                rail(last,edge,.035,GOLD,fade);
                if(i%3==0){
                    Vec3 root=edge.subtract(v.scale(.19)),wing=v.cross(UP).scale(.14);
                    Vec3 tooth=root.subtract(v.scale(i%6==0?.67:.36));
                    quad(15,root.subtract(wing),root.add(wing),tooth,tooth,GOLD,fade);
                }
                if(h>=-2.3&&f<=reach+.04){
                    double alpha=fade*sat(taper*6)*sat((reach-f+.045)*12);
                    quad(12,back,inner,outer,tip,WHITE,alpha);
                    Vec3 lift=UP.scale(.65*taper*power);
                    quad(12,tip,outer,outer.add(lift),tip.add(lift),FIRE,.5*alpha);
                    streak(tip,outer,.091,GOLD,alpha);
                    if(!far&&i%2==0){
                        double ember=.5+.5*Math.sin(i*7.36);
                        Vec3 hot=outer.add(0,taper*(.22+.44*ember),0);
                        flare(4,hot,.19+.17*ember,.32+.47*taper*ember,WHITE,.82*alpha);
                        if(h>0){
                            Vec3 spark=hot.add(v.scale(.035*h)).add(0,h*(.15+.31*ember)-.038*h*h,0);
                            if(spark.y>o.y+.2)streak(spark.subtract(v.scale(.22)).add(0,-.24,0),spark,.079,GOLD,alpha);
                        }
                    }
                }
            }
            last=edge;back=inner;tip=outer;
        }
        disk(0,o.add(d.scale(.52*r)),Math.min(r*.36,Math.sin(angle)*r*.47),dir*h*.09,WHITE,fade);
        if(h<1)streak(hammer,o.add(d.scale(r*.79)).add(0,1,0),.31,GOLD,sat((h+3)/3));
    }
    private void chain(Duke b,CompoundTag t,int i,Vec3 o,Vec3 d,float sub,double h){
        Vec3 end=vec(t,"end"+i).add(0,.055,0),axis=end.subtract(o).normalize();
        Vec3 side=axis.cross(UP).scale(t.getDouble("width"));
        if(h<0){
            quad(8,o.subtract(side),o.add(side),end.add(side),end.subtract(side),WHITE,.94);
            rail(end.subtract(side),end.add(side),.053,GOLD,1);
            for(double z=.6;z<end.distanceTo(o);z+=1.45){
                Vec3 p=o.add(axis.scale(z));
                for(int s:new int[]{-1,1})rail(p.add(side.scale(s*.44)),p.add(axis.scale(.42)),.041,GOLD,.91);
            }
        }
        var pose=DukeClient.pose(b);
        Vec3 start=pose.hand[i];
        if(pose.tracked<b.now()-1||start==null||start.distanceToSqr(b.position())>64)
            start=pose.anchor(b,4+i,o.add(0,2,0).add(d.cross(UP).scale(i==0?1.6:-1.6)));
        var target=b.level().getEntity(t.getInt("id"+i));
        boolean caught=t.getBoolean("caught"+i)&&target!=null&&target.isAlive();
        Vec3 goal=caught?target.getPosition(sub).add(0,target.getBbHeight()*.53,0):vec(t,"lock"+i).add(0,.98,0);
        // Follow movement inside the locked lane. A sidestep never bends the shot out of it.
        if(h<0&&target!=null){
            Vec3 point=target.getPosition(sub);
            if(strip(point,o,end,t.getDouble("width")))goal=point.add(0,target.getBbHeight()*.53,0);
        }
        double f=h<0?sat(1+h/6):caught?sat((16-h)/6):sat(1-h/7);
        Vec3 head=start.lerp(goal,f),v=head.subtract(start).normalize(),x=v.cross(UP).normalize(),y=x.cross(v);
        double fade=sat((16-h)/5);
        if(f<=0&&h>=0)return;
        if(h<0)panel(1,start,d.cross(UP).scale(1.24),UP.scale(1.24),WHITE,sat((h+16)/5));
        if(f<=0)return;
        int count=Math.max(1,Math.min(64,(int)Math.ceil(head.distanceTo(start)/.37)));
        double step=head.distanceTo(start)/count;
        for(int k=0;k<count;k++){
            Vec3 c=start.lerp(head,(k+.5)/count);
            double theta=.52+(k%2)*Math.PI/2+.25*Math.sin(h*.45+k*.6);
            Vec3 u=x.scale(Math.cos(theta)).add(y.scale(Math.sin(theta)));
            link(c,v.scale(step*.69),u.scale(.158),fade,k);
        }
        panel(1,head,x.scale(.87),y.scale(.87),WHITE,fade);
        flare(10,head,1.1,.81,WHITE,fade);
        if(caught&&h>=0){
            // Two bands embrace the actual torso, with the seal facing the chain.
            for(int k=0;k<20;k++){
                Vec3 u=Arena.ray(TAU*k/20+h*.1),w=Arena.ray(TAU*(k+1)/20+h*.1);
                for(int sign=-1;sign<=1;sign+=2){
                    Vec3 c=goal.add(0,sign*.23,0),a=c.add(u.scale(.53)),z=c.add(w.scale(.53));
                    quad(15,a,z,z.add(0,.098,0),a.add(0,.098,0),k%4==0?GOLD:IRON,fade);
                    quad(15,a,z,z.add(0,.027,0),a.add(0,.027,0),FIRE,fade);
                }
            }
            disk(1,goal.add(0,-.88,0),1.27,h*.18,WHITE,fade);
            burst(goal,t.getInt("seed")+i,h,false);
        }
    }
    private void link(Vec3 c,Vec3 longAxis,Vec3 shortAxis,double fade,int index){
        int n=far?6:10;
        Vec3 normal=longAxis.cross(shortAxis).normalize().scale(.052);
        Vec3 prev=longAxis;
        for(int j=1;j<=n;j++){
            Vec3 q=longAxis.scale(Math.cos(TAU*j/n)).add(shortAxis.scale(Math.sin(TAU*j/n)));
            Vec3 a=c.add(prev.scale(1.26)),b=c.add(q.scale(1.26)),e=c.add(prev.scale(.65)),f=c.add(q.scale(.65));
            int color=j<=n/2?0xffb350:0x9e4021;
            quad(15,a.subtract(normal),b.subtract(normal),b.add(normal),a.add(normal),IRON,fade);
            quad(15,e.subtract(normal),f.subtract(normal),f.add(normal),e.add(normal),FIRE,fade);
            for(int s=-1;s<=1;s+=2){
                Vec3 z=normal.scale(s);
                quad(15,a.add(z),b.add(z),f.add(z),e.add(z),index%4==0?GOLD:color,fade);
            }
            prev=q;
        }
    }
    private void rush(Duke b,float sub,CompoundTag t,Vec3 o,Vec3 d,double r,double h,Vec3 hammer,Vec3 strike){
        Vec3 c=vec(t,"center").add(0,.055,0),side=d.cross(UP);
        double fade=sat((18-h)/10);
        if(fade<=0)return;
        disk(1,c,r,-.055*h,WHITE,fade);
        int n=far?24:56;
        for(int k=0;k<n;k++){
            Vec3 a=Arena.ray(k*TAU/n),z=Arena.ray((k+1)*TAU/n);
            rail(c.add(a.scale(r)),c.add(z.scale(r)),.068,GOLD,fade);
            if(k%2==0)rail(c.add(a.scale(r*.83)),c.add(a.scale(r*.97)),.059,FIRE,fade);
        }
        if(h<0){
            Vec3 foot=b.getPosition(sub).add(0,.08,0);
            for(double s=0;s<foot.distanceTo(c);s+=1.4){
                Vec3 p=foot.add(d.scale(s));
                rail(p,p.add(d.scale(.67)),.049,GOLD,.84);
            }
            if(h>=-20){
                double trail=Math.min(5,foot.distanceTo(o));
                for(int j=-1;j<=1;j+=2){
                    Vec3 toe=foot.add(side.scale(.92*j)),tail=toe.subtract(d.scale(trail));
                    quad(13,tail,toe,toe.add(0,.6,0),tail.add(0,1.57,0),WHITE,.86);
                    for(int k=0;k<9;k++){
                        double u=(k+.5)/9;
                        flare(4,toe.lerp(tail,u).add(0,.34,0),.45,.67,WHITE,(1-u)*.87);
                    }
                }
                Vec3 contact=new Vec3(hammer.x,o.y,hammer.z);
                Vec3 behind=contact.subtract(d.scale(trail));
                quad(13,behind,contact,contact.add(0,.54,0),behind.add(0,1.2,0),WHITE,.92);
                rail(contact,behind,.105,FIRE,.92);
                for(int i=0;i<16;i++){
                    double age=(i*.618+h*.12)%1;
                    age-=Math.floor(age);
                    Vec3 p=contact.lerp(behind,age).add(side.scale(Math.sin(i*3.18)*age))
                        .add(0,age*(1-age)*(2+.8*Math.cos(i)),0);
                    streak(p,p.subtract(d.scale(.43)).add(0,.17,0),.083,GOLD,1-age);
                }
            }
            return;
        }
        if(h<4){
            Vec3 ground=new Vec3(strike.x,c.y,strike.z);
            streak(strike,ground,.54,GOLD,1-h/4);
            streak(ground,c,.65,FIRE,1-h/4);
            disk(0,ground,.95+.42*h,h*.21,WHITE,1-h/4);
            flare(4,ground.add(0,.72,0),1.05,1.75,WHITE,1-h/4);
            flare(10,c,4,2,WHITE,1-h/4);
        }
        double height=8*(1-Math.exp(-.39*(h+.4)));
        disk(7,c,r,.35,WHITE,fade);
        for(int k=0;k<(far?6:12);k++){
            double theta=k*TAU/(far?6:12)+h*.11;
            double peak=height*(k%2==0?1:.62);
            Vec3 last=null,edge=null;
            for(int j=0;j<=12;j++){
                double u=j/12.,radius=r*(.77-.56*u+.17*Math.sin(u*TAU));
                Vec3 dir=Arena.ray(theta+1.74*u);
                Vec3 p=c.add(dir.scale(radius)).add(0,peak*u,0);
                Vec3 q=p.add(dir.cross(UP).scale((1-u)*1.18));
                if(j>0)quad(12,last,p,q,edge,WHITE,fade*sat(3*(1-u)));
                last=p;edge=q;
            }
        }
        if(h<12)burst(c,t.getInt("seed")^773,h,true);
    }
}
