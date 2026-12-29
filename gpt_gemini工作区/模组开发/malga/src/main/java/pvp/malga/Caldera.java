package pvp.malga;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.GraphicsStatus;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import org.joml.Matrix4f;
import java.util.*;
import static pvp.malga.Art.*;

/** World-space lithic and solar effects. Cast/rift tags are read only. */
final class Caldera {
    private static final int WHITE=0xffffff,AMBER=0xffbd63,RED=0xff532d;
    private static final double TAU=Math.PI*2;
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final Vec3[][] pieces=new Vec3[3][];
    private static final int[][] faces=new int[3][];
    static {
        var src=DukeClient.read("slabs.json").getAsJsonArray("pieces");
        for(int i=0;i<3;i++){
            var mesh=src.get(i).getAsJsonArray();
            var v=mesh.get(0).getAsJsonArray();
            pieces[i]=new Vec3[v.size()];
            for(int k=0;k<v.size();k++){
                var q=v.get(k).getAsJsonArray();
                pieces[i][k]=new Vec3(q.get(0).getAsDouble(),q.get(1).getAsDouble(),q.get(2).getAsDouble());
            }
            var f=mesh.get(1).getAsJsonArray();
            faces[i]=new int[3*f.size()];
            for(int k=0;k<faces[i].length;k++)faces[i][k]=f.get(k/3).getAsJsonArray().get(k%3).getAsInt();
        }
    }
    private final BufferBuilder buf;
    private final Matrix4f mat;
    private final Vec3 eye;
    private final Vec3[] points=new Vec3[21];
    private boolean far;
    Caldera(BufferBuilder buf,Matrix4f m,Vec3 eye){this.buf=buf;this.mat=m;this.eye=eye;}
    static void draw(BufferBuilder buf,Matrix4f m,Vec3 eye,float sub,List<Duke> actors){
        if(actors.stream().noneMatch(b->of(b.cast())==BLAST||of(b.cast())==QUAKE||!b.rift().isEmpty()))return;
        var fx=new Caldera(buf,m,eye);
        RenderSystem.setShader(()->DukeClient.caldera);
        DukeClient.caldera.safeGetUniform("Clock").set((actors.get(0).now()%4096+sub)*.217f);
        RenderSystem.setShaderTexture(0,Malga.id("textures/fx/caldera.png"));
        buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        int detail=0;
        if(actors.size()>2)actors.sort(Comparator.comparingDouble(b->b.distanceToSqr(eye)));
        for(var b:actors){
            fx.far=b.distanceToSqr(eye)>1024||detail++>=2;
            var t=b.cast();var a=of(t);
            if(!b.rift().isEmpty())fx.faults(b,sub);
            if(a!=BLAST&&a!=QUAKE)continue;
            var pose=DukeClient.pose(b);
            double h=b.age()+sub-a.hit;
            Vec3 c=vec(t,a==QUAKE?"center":"o").add(0,.048,0);
            Vec3 source=pose.anchor(b,a==QUAKE?0:1,a==QUAKE?c:c.add(0,3.4,0));
            if(h>=0&&pose.sparks!=t.getInt("seq")){
                pose.sparks=t.getInt("seq");pose.strike=source;
                if(h<2&&!fx.far&&ModList.get().isLoaded("aaa_particles")&&Minecraft.getInstance().options.graphicsMode().get()!=GraphicsStatus.FABULOUS)
                    Extra.emit(b,a==QUAKE?c:source,a==QUAKE?"fault_spray":"sun_bloom");
            }
            if(a==QUAKE)fx.quake(t,c,h<0?source:pose.strike,h);
            else fx.sun(t,c,source,h);
        }
        var batch=buf.endOrDiscardIfEmpty();
        if(batch!=null)BufferUploader.drawWithShader(batch);
    }
    private static final class Extra{
        static void emit(Duke b,Vec3 p,String name){
            var info=mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo.create(b.level(),Malga.id(name)).position(p).scale(1f);
            mod.chloeprime.aaaparticles.api.common.AAALevel.addParticle(b.level(),true,info);
        }
    }
    private static double sat(double x){return Math.max(0,Math.min(1,x));}
    private void vert(int tile,Vec3 p,int color,double a,double u,double v){
        buf.vertex(mat,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
           .uv((float)((tile%4+.006+u*.988)*.25),(float)((tile/4+.006+v*.988)*.25))
           .color(color>>16&255,color>>8&255,color&255,(int)(255*sat(a))).endVertex();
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
    private void slab(int id,Vec3 p,double w,double h,double z,double angle,double tip,double alpha){
        if(alpha<.025)return;
        double ds=p.distanceToSqr(eye);
        if(ds<4){alpha*=sat((ds-1.1)/2.9);if(alpha<=.01)return;}
        Vec3 u=Arena.ray(angle),k=u.cross(UP);
        Vec3 v=UP.scale(Math.cos(tip)).add(u.scale(Math.sin(tip)));
        u=v.cross(k).scale(w);v=v.scale(h);k=k.scale(z);
        var model=pieces[id];var ix=faces[id];
        for(int i=0;i<model.length;i++){
            Vec3 q=model[i];
            points[i]=new Vec3(p.x+u.x*q.x+v.x*q.y+k.x*q.z,p.y+u.y*q.x+v.y*q.y,p.z+u.z*q.x+v.z*q.y+k.z*q.z);
        }
        for(int i=0;i<ix.length;i+=3){
            Vec3 a=points[ix[i]],b=points[ix[i+1]],c=points[ix[i+2]];
            Vec3 norm=b.subtract(a).cross(c.subtract(a));
            if(norm.dot(eye.subtract(a))<=0)continue;
            int lit=(int)(132+110*norm.normalize().y);
            int color=(Math.min(255,lit+50)<<16)|(lit<<8)|lit;
            quad(i<3*(model.length/3-2)?13:3,a,b,c,c,color,alpha);
        }
    }
    private void faults(Duke b,float sub){
        var t=b.rift();
        double h=b.now()-t.getLong("start")-QUAKE.hit+sub;
        double fade=sat((t.getLong("until")-b.now()-sub)/9.);
        double pulse=Math.exp(-(h%Math.max(1,Tuning.PERIOD.get()))*.42);
        double w=t.getDouble("width");
        Vec3 o=vec(t,"o").add(0,.066,0);
        for(int k=0;k<3;k++){
            Vec3 end=vec(t,"end"+k).add(0,.066,0),axis=end.subtract(o);
            if(axis.lengthSqr()<.01)continue;
            Vec3 side=axis.normalize().cross(UP);
            var rng=new Random(197L*k+t.getInt("seed"));
            int n=Math.max(1,(int)Math.ceil(axis.length()/.93));
            for(int i=0;i<n;i++){
                double q=(i+.5)/n;
                Vec3 mid=o.add(axis.scale(q)),e=axis.scale(.51/n);
                double heat=.5+.5*Math.sin(i*1.8-h*.52+k);
                panel(2,mid,side.scale(w),e,WHITE,fade);
                panel(13,mid.add(0,.018,0),side.scale(w*.93),e,WHITE,(.16+.26*heat)*fade);
                double lift=sat((h-i*.19+1)*.39);
                for(int s=-1;s<=1;s+=2){
                    double size=.09+.39*rng.nextDouble(),ht=.105+.48*rng.nextDouble();
                    double shift=(rng.nextDouble()-.5)*.84,roll=rng.nextDouble()-.5;
                    double ledge=.16+.56*rng.nextDouble();
                    Vec3 p=mid.add(side.scale(s*w*(.79+.42*roll))).add(e.scale(shift));
                    if(!far||i%3==0)slab((i+k+s+3)%3,p.add(0,.095*lift,0),size,ht*lift,ledge,
                        Math.atan2(side.z,side.x)+roll*1.65,s*(.49+.69*shift),fade*lift);
                }
                if(!far&&i%2==0){
                    double ht=.2+.36*heat+.58*pulse;
                    flare(4,mid.add(0,ht*.65,0),w*.86,ht,WHITE,fade*(.6+.38*pulse));
                    double age=(h+i*5+k)%12;
                    streak(mid.add(0,age*.096,0),mid.add(side.scale(.14)).add(0,age*.096+.23,0),.038,AMBER,fade*(1-age/12));
                }
            }
        }
    }
    private void quake(CompoundTag t,Vec3 c,Vec3 head,double h){
        double r=t.getDouble("r");
        Vec3 o=vec(t,"o").add(0,.058,0);
        if(h<0){
            double f=sat(1+h/16);
            disk(7,c,r,0,WHITE,.66);
            disk(0,c.add(0,.012,0),r*1.026,h*.027,WHITE,.75+.25*f);
            for(int k=0;k<3;k++){
                Vec3 e=vec(t,"end"+k).add(0,.058,0),v=e.subtract(o);
                Vec3 w=v.normalize().cross(UP).scale(t.getDouble("width"));
                int count=Math.max(1,(int)Math.ceil(v.length()/2.6));
                for(int i=0;i<count;i++)
                    panel(8,o.add(v.scale((i+.5)/count)),w,v.scale(.502/count),WHITE,.68+f*.3);
            }
            flare(10,head,.44+f,.44+f,AMBER,f);
            if(!far)for(int i=0;i<15;i++){
                Vec3 p=c.add(Arena.ray(i*2.4).scale(r*(.62+.31*Math.sin(i*34.)))).add(0,.15+f*(.28+.66*Math.abs(Math.cos(i))),0);
                slab(i%3,p,.12,.24,.11,i,h*.15+i,f);
                streak(p,p.add(0,-.32,0),.044,RED,f);
            }
            return;
        }
        if(h>=20)return;
        double fade=sat((20-h)/9),shock=sat(1-h/9);
        Vec3 contact=new Vec3(head.x,c.y+.12,head.z);
        if(shock>0){
            Vec3 link=contact.lerp(c,sat((h+1)/2.4));
            Vec3 w=c.subtract(contact).normalize().cross(UP).scale(.48);
            quad(2,contact.subtract(w),contact.add(w),link.add(w),link.subtract(w),WHITE,shock);
            streak(head,contact,.5,WHITE,shock);
            flare(10,link.add(0,.29,0),1.8,1.65,WHITE,shock);
        }
        disk(7,c,r,0,WHITE,.4*fade);
        disk(6,c.add(0,.114,0),r*(.42+.88*sat(h/6)),.08*h,AMBER,shock);
        var rng=new Random(t.getInt("seed"));
        for(int i=0;i<(far?10:24);i++){
            double theta=TAU*i/(far?10:24);
            Vec3 dir=Arena.ray(theta);
            double height=.57+rng.nextDouble()*1.12;
            Vec3 p=c.add(dir.scale(r*(.6+rng.nextDouble()*.28)));
            double rise=sat(h*.41)*fade;
            slab(i%3,p.add(0,.16*rise,0),.38,height*rise,.43,theta,.55,fade);
            if(far)continue;
            double speed=.115+rng.nextDouble()*.145;
            Vec3 fly=c.add(dir.scale(.24+h*speed)).add(0,h*(.45+rng.nextDouble()*.44-h*.046),0);
            if(fly.y>c.y)slab((i+1)%3,fly,.05+speed,.29+.11*Math.cos(i),.15,theta,h*.37,fade);
            Vec3 crown=p.add(dir.scale(.55)).add(0,shock*height*1.23,0);
            panel(4,crown,dir.cross(UP).scale(.81),dir.scale(-.69).add(0,-shock*height*1.98,0),WHITE,shock);
            if(i%3==0)streak(p,crown.add(0,.76,0),.16,AMBER,shock);
            flare(5,p.add(dir.scale(.065*h)).add(0,h*.08,0),1.22,.96,WHITE,.54*fade*sat(h/4));
        }
        if(!far)spray(c,t.getInt("seed"),h,false);
    }
    private void spray(Vec3 p,int seed,double age,boolean sun){
        var rng=new Random(seed+327);
        for(int i=0;i<72;i++){
            double t=age-rng.nextDouble()*2,life=5+8*rng.nextDouble();
            double speed=(sun?.45:.18)+rng.nextDouble()*(sun?.47:.26);
            Vec3 dir=Arena.ray(i*2.4).scale(speed).add(0,sun?rng.nextDouble()*.59-.35:.12+rng.nextDouble()*.68,0);
            if(t<0||t>=life)continue;
            Vec3 tip=p.add(dir.scale(t)).add(0,-.035*t*t,0);
            if(tip.y<p.y-(sun?2.85:0))continue;
            double opacity=sat(2-t*2/life)*sat((tip.distanceToSqr(eye)-1.1)/3);
            streak(tip.subtract(dir.scale(.85)),tip,.062,i%3==0?RED:WHITE,opacity);
            if(i%4==0)flare(10,tip,.21,.21,AMBER,opacity);
        }
    }
    private static Vec3 latitude(Vec3 center,double radius,double theta,double lat){
        return center.add(Arena.ray(theta).scale(Math.cos(lat)*radius)).add(0,radius*Math.sin(lat),0);
    }
    private void shell(Vec3 center,double radius,double h,double fade){
        int sectors=far?16:32;
        double base=Math.asin(-Math.min(.99,(center.y-floor)/radius));
        double distance=center.distanceTo(eye);
        double near=sat(Math.abs(distance-radius)/1.7);
        for(int i=0;i<sectors;i++){
            double a=i*TAU/sectors+h*.032,b=a+TAU/sectors;
            for(int j=0;j<6;j++){
                double y=base+(1.54-base)*j/6,z=base+(1.54-base)*(j+1)/6;
                Vec3 p=latitude(center,radius,a,y),q=latitude(center,radius,b,y);
                Vec3 top=latitude(center,radius,a,z),u=latitude(center,radius,b,z);
                if(p.distanceToSqr(eye)<2)continue;
                double rim=1-Math.abs(p.subtract(eye).normalize().dot(p.subtract(center).normalize()));
                double op=fade*(.13+1.47*rim*rim)*near;
                quad(12,p,q,u,top,WHITE,op);
                if(j==0)quad(4,top,u,q,p,AMBER,op*.94);
            }
        }
    }
    private double floor;
    private void sun(CompoundTag t,Vec3 c,Vec3 core,double h){
        double r=t.getDouble("r");
        Vec3 d=vec(t,"d"),side=d.cross(UP);
        Vec3 heart=core.add(d.scale(.57));
        floor=c.y;
        if(h<0){
            double heat=sat(1+h/12);
            disk(7,c,r,h*.012,RED,.44);
            disk(1,c.add(0,.014,0),r*1.026,-h*.019,WHITE,.72+.28*heat);
            disk(6,c.add(0,.028,0),r*(1-.72*heat),h*.15,AMBER,.84);
            for(int i=0;i<2;i++){
                double theta=h*(i==0?.153:-.12);
                Vec3 u=side.scale(Math.cos(theta)).add(UP.scale(Math.sin(theta)));
                Vec3 v=side.scale(-Math.sin(theta)).add(UP.scale(Math.cos(theta)));
                double radius=i==0?1.09+heat*.34:.67;
                panel(i==0?1:0,heart.add(d.scale(.08*i)),u.scale(radius),v.scale(radius),WHITE,.88);
            }
            flare(14,heart,.22+heat*.38,.22+heat*.38,WHITE,.96);
            flare(10,heart,heat*1.85,heat*.82,WHITE,heat);
            if(!far)for(int i=0;i<62;i++){
                double f=(i*.41421356-h*.079)%1;
                Vec3 p=intake(heart,c,i,f,r);
                Vec3 q=intake(heart,c,i,Math.min(1,f+.10),r);
                streak(p,q,i%4==0?.092:.044,i%3==0?AMBER:WHITE,Math.sin(f*Math.PI));
                if(i%4==0)flare(10,p,.21,.21,AMBER,.83);
                if(i<6){
                    Vec3 prev=heart;
                    for(int k=1;k<=18;k++){
                        double t0=k/18.;
                        Vec3 next=heart.lerp(c,t0).add(Arena.ray(i*TAU/6+h*.16+1.32*t0).scale(t0*r*.82));
                        streak(prev,next,.054,AMBER,.8*(1-t0));
                        prev=next;
                    }
                }
            }
        }else if(h<18){
            double fade=sat((12-h)/7),spread=Math.sqrt(sat(h/8));
            Vec3 center=heart.lerp(c.add(0,1.27,0),spread);
            double radius=.6+(r-.6)*spread;
            flare(14,heart,1.62,1.62,WHITE,sat(1-h/4)*.72);
            flare(10,heart,3.5,1.85,WHITE,sat(1-h/5));
            if(fade>0){
                shell(center,radius,h,fade);
                // Incandescent prominences sweep along the expanding photosphere.
                for(int arm=0;arm<9;arm+=far?3:1){
                    double yaw=arm*TAU/9+h*.125;
                    Vec3 prev=latitude(center,radius,yaw,-.16);
                    Vec3 edge=prev;
                    for(int j=1;j<=12;j++){
                        double f=j/12.;
                        double lat=-.16+f*(.68+.31*Math.sin(arm*4.1));
                        Vec3 a=latitude(center,radius,yaw+.95*f,lat);
                        Vec3 z=latitude(center,radius*1.05,yaw+.95*f,lat+Math.sin(f*Math.PI)*.11);
                        if(a.distanceToSqr(eye)>3){
                            quad(2,prev,edge,z,a,WHITE,fade*.83);
                            streak(prev,a,.093,WHITE,fade);
                        }
                        edge=z;prev=a;
                    }
                }
                disk(6,c.add(0,.092,0),radius*1.18,h*.085,WHITE,.88*fade);
                for(int i=0;i<28;i+=far?2:1){
                    double a=i*TAU/28;
                    Vec3 p=c.add(Arena.ray(a).scale(radius*.93));
                    double ht=(.8+.65*Math.sin(7.1*i+h*.54))*fade;
                    flare(4,p.add(0,ht*.72,0),.86,.38+ht,WHITE,.8*fade);
                }
            }
            if(!far)spray(heart,t.getInt("seed"),h,true);
            for(int i=0;i<6;i++){
                Vec3 p=heart.add(Arena.ray(i*2.4).scale(h*.045)).add(0,h*.054,0);
                flare(5,p,.38,.53,WHITE,.24*sat((18-h)/7));
            }
        }
    }
    private Vec3 intake(Vec3 heart,Vec3 c,int i,double f,double r){
        return heart.lerp(c,f).add(Arena.ray(i*2.4+f*1.74).scale(r*.88*f)).add(0,f*(.45+Math.sin(i*2.7)*.41),0);
    }
}
