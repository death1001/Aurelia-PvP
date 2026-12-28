package pvp.malga;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import static pvp.malga.Art.*;

@Mod.EventBusSubscriber(modid="malga",value=Dist.CLIENT)
public final class Embers {
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final int RED=0xff2608,GOLD=0xff810d,COAL=0x66130b;
    private final BufferBuilder buf=Tesselator.getInstance().getBuilder();
    private final Matrix4f matrix;
    private final Vec3 eye;
    private final float sub;
    private float clock;
    private static int snapshot,sw,sh;
    private static void capture(){
        var target=Minecraft.getInstance().getMainRenderTarget();
        if(snapshot==0)snapshot=com.mojang.blaze3d.platform.TextureUtil.generateTextureId();
        if(sw!=target.width||sh!=target.height){
            sw=target.width;sh=target.height;
            com.mojang.blaze3d.platform.TextureUtil.prepareImage(snapshot,sw,sh);
        }
        RenderSystem.bindTexture(snapshot);
        com.mojang.blaze3d.platform.GlStateManager._glCopyTexSubImage2D(3553,0,0,0,0,0,sw,sh);
        RenderSystem.setShaderTexture(0,snapshot);
    }
    private boolean far;
    Embers(RenderLevelStageEvent e){
        matrix=e.getPoseStack().last().pose();eye=e.getCamera().getPosition();sub=e.getPartialTick();
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||DukeClient.molten==null)return;
        var w=Minecraft.getInstance().level;
        if(w==null)return;
        Vec3 eye=e.getCamera().getPosition();
        var actors=w.getEntitiesOfClass(Duke.class,new AABB(eye,eye).inflate(176),b->b.isAlive()&&(of(b.cast())==STAR&&b.distanceToSqr(eye)<176*176||of(b.cast())==PILLARS&&b.distanceToSqr(eye)<112*112||b.distanceToSqr(eye)<=4096&&(of(b.cast()).slot>=0||of(b.cast())==OVERLOAD||!b.rift().isEmpty())));
        if(actors.isEmpty())return;
        var m=new Embers(e);
        var old=RenderSystem.getShader();
        int tex=RenderSystem.getShaderTexture(0);
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.disableCull();RenderSystem.depthMask(false);
        try{
            boolean sky=true;
            for(var actor:actors)if(of(actor.cast())==STAR){
                var tag=actor.cast();
                float time=Inferno.clock(tag,actor.age()+m.sub);
                new StarMesh(tag,time,m.matrix,m.eye).draw(sky);
                sky=false;
            }
            if(actors.stream().anyMatch(b->of(b.cast())==BLAST&&b.age()>=12&&b.age()<21))capture();
            else RenderSystem.setShaderTexture(0,Minecraft.getInstance().getTextureManager().getTexture(Malga.id("textures/entity/malga.png")).getId());
            RenderSystem.setShader(()->DukeClient.molten);
            m.buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR_TEX);
            for(var b:actors)m.actor(b);
            var batch=m.buf.endOrDiscardIfEmpty();
            if(batch!=null)BufferUploader.drawWithShader(batch);
        }finally{
            RenderSystem.bindTexture(tex);RenderSystem.setShaderTexture(0,tex);RenderSystem.depthMask(true);RenderSystem.enableCull();RenderSystem.disableBlend();RenderSystem.setShader(()->old);
        }
    }
    private void point(Vec3 p,int c,double alpha,double u,int v){
        buf.vertex(matrix,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
           .color(c>>16&255,c>>8&255,c&255,(int)(255*Mth.clamp(alpha,0,1))).uv((float)u-clock,v).endVertex();
    }
    private void band(Vec3 a,Vec3 b,Vec3 u,Vec3 v,int color,double alpha,double x,double y){
        point(a.subtract(u),color,alpha,x,0);point(a.add(u),color,alpha,x,1);
        point(b.add(v),color,alpha,y,1);point(b.subtract(v),color,alpha,y,0);
    }
    private void arc(Vec3 o,Vec3 dir,double r,double angle,double width,double height,int color,double alpha){
        int n=Math.max(8,(int)(angle/(far?6:3)));
        Vec3 d=dir.yRot((float)-Math.toRadians(angle));
        for(int i=1;i<=n;i++){
            Vec3 f=dir.yRot((float)Math.toRadians(angle*(2.*i/n-1)));
            band(o.add(d.scale(r)),o.add(f.scale(r)),d.scale(width).add(0,height,0),f.scale(width).add(0,height,0),color,alpha,i-1,i);
            d=f;
        }
    }
    private void ring(Vec3 o,double r,double width,int color,double alpha){
        arc(o,new Vec3(1,0,0),r,180,width,0,color,alpha);
    }
    private void line(Vec3 a,Vec3 b,double w,double alpha){
        Vec3 v=flat(b.subtract(a)).normalize().cross(UP);
        band(a,b,v.scale(w),v.scale(w),RED,alpha*.32,0,a.distanceTo(b));
        for(int s:new int[]{-1,1}){
            Vec3 edge=v.scale(w*s),h=v.scale(.065);
            band(a.add(edge),b.add(edge),h,h,RED,alpha,0,a.distanceTo(b));
        }
    }
    private void fissures(CompoundTag t,boolean active,double alpha){
        Vec3 o=vec(t,"o").add(0,.055,0);
        double w=t.getDouble("width");
        for(int k=0;k<3;k++){
            Vec3 end=vec(t,"end"+k).add(0,.055,0);
            if(!active){line(o,end,w,alpha);continue;}
            Vec3 side=end.subtract(o).normalize().cross(UP);
            int n=(int)Math.ceil(end.distanceTo(o)*(far?1:3));
            var rng=new java.util.Random(t.getInt("seed")*31L+k);
            Vec3 a=o,h=side.scale(w);
            for(int i=1;i<=n;i++){
                double noise=rng.nextDouble()*2-1;
                Vec3 b=o.lerp(end,(double)i/n).add(side.scale(w*.41*noise)),u=side.scale(w*(.46+.45*rng.nextDouble()-.34*Math.abs(noise)));
                Vec3 outer=side.scale(w);
                band(o.lerp(end,(i-1.)/n),o.lerp(end,(double)i/n),outer,outer,COAL,.56*alpha,i-1,i);
                band(a,b,h,u,COAL,alpha,i-1,i);
                if(!far&&rng.nextFloat()<.38){
                    Vec3 tip=b.add(side.scale(-noise*w*1.28)).add(0,.08+Math.abs(noise)*.23,0);
                    band(a.add(0,.05,0),tip,h.scale(.33),Vec3.ZERO,RED,alpha,i-1,i);
                }
                band(a.add(0,.025,0),b.add(0,.025,0),h.scale(.67),u.scale(.67),RED,alpha,i-1,i);
                band(a.add(0,.09,0),b.add(0,.09,0),h.scale(.25).add(0,.06,0),u.scale(.25).add(0,.06,0),GOLD,alpha,i-1,i);
                a=b;h=u;
            }
        }
    }
    private void links(Vec3 start,Vec3 end){links(start,end,false);}
    private void links(Vec3 start,Vec3 end,boolean big){
        Vec3 axis=end.subtract(start).normalize(),side=axis.cross(UP).normalize(),up=axis.cross(side);
        double length=start.distanceTo(end);
        int n=Math.min(big?(far?48:96):54,(int)Math.ceil(length/(big?1.28:.41))),m=far?6:10;
        if(n==0)return;
        double size=big?Math.max(2.3,length/n/.41):1;
        double width=big?(far?4.2:2.95):1;
        for(int i=0;i<n;i++){
            Vec3 c=start.lerp(end,(i+.5)/n);
            Vec3 v=side.scale(.72).add(up.scale(i%2==0?.72:-.72));
            Vec3 a=axis.scale(.27*size);
            for(int j=1;j<=m;j++){
                double f=j*Math.PI*2/m;
                Vec3 b=axis.scale(.27*size*Math.cos(f)).add(v.scale(.14*width*Math.sin(f)));
                band(c.add(a),c.add(b),a.normalize().scale(.058*width),b.normalize().scale(.058*width),j%4==1?GOLD:0xbd2a0b,1,j-1,j);
                a=b;
            }
        }
    }
    private void spire(Vec3 p,double radius,double height,int color,double alpha){
        int n=far?4:7;
        for(int k=0;k<n;k++){
            Vec3 a=Arena.ray(k*Math.PI*2/n).scale(radius),z=Arena.ray((k+1)*Math.PI*2/n).scale(radius);
            Vec3 top=p.add(.16*radius,height,.28*radius);
            point(p.add(a),color,alpha,0,2);point(p.add(z),color,alpha,0,3);
            point(top.add(z.scale(.12)),color,alpha,6,3);point(top.add(a.scale(.12)),color,alpha,6,2);
        }
    }
    private void pillars(CompoundTag t,double age){
        if(age>=112)return;
        Vec3 o=vec(t,"center").add(0,.065,0);
        double r=t.getBoolean("court")?51:t.getDouble("r");
        int wave=Math.max(0,Math.min(3,(int)((age-16)/24)));
        double dt=age-Arena.IMPACT[wave];
        int mask=t.getIntArray("safe")[wave];
        double surge=dt>=0?Math.sin(Math.PI*dt/8):0;
        for(int i=0;i<8;i++){
            if(age<i*2)continue;
            boolean safe=(mask&(1<<i))!=0;
            int color=age<16?GOLD:safe?0x22ead4:RED;
            Vec3 p=vec(t,"pillar"+i).add(0,.08,0),d=Arena.ray(t.getDouble("axis")+i*Arena.STEP);
            double rise=Math.min(1,(age-i*2)/2);
            if(t.getBoolean("court")){
                if((i&1)==0){
                    for(int j=0;j<3;j++)ring(p.add(0,2+j*1.7*rise,0),1.75-j*.35,.14,color,.85);
                }else{
                    ring(p.add(0,4,0),5.9,.25,color,.9);
                    ring(p.add(0,9,0),5.6,.19,color,.85);
                }
            }else{
            spire(p,1.35,(7+(safe?0:surge*6))*rise,color,.91);
            for(int j=0;j<3;j++)ring(p.add(0,j*2.15*rise,0),1.7-j*.28,.17,color,.95);
            }
            if(age<16)continue;
            double flash=safe?.36:dt<0?.33+.13*Math.cos(dt*1.25):.28+.47*surge;
            arc(o,d,r/2,22.5,r/2,0,color,flash);
            arc(o,d,r,22.5,.24,0,color,.99);
            for(int side:new int[]{-1,1}){
                Vec3 edge=d.yRot((float)(side*Arena.STEP*.493)),w=edge.cross(UP).scale(.096);
                band(o,o.add(edge.scale(r)),w,w,color,.97,0,r);
            }
            if(safe){
                for(int j=1;j<5;j++)arc(o,d,j*r/5,21,.105,0,color,.74);
                if(((t.getIntArray("safe")[0]&t.getIntArray("safe")[1])&(1<<i))!=0){
                    for(int j=1;j<=5;j++){
                        Vec3 tip=o.add(d.scale(j*r/6));
                        Vec3 side=d.cross(UP);
                        for(int sign:new int[]{-1,1}){
                            Vec3 arm=side.scale(sign*.95).subtract(d.scale(1.25));
                            Vec3 normal=arm.cross(UP).normalize().scale(.18);
                            band(tip,tip.add(arm),normal,normal,0x75ffe3,.98,0,1);
                        }
                    }
                }
            }else if(dt<0){
                arc(o,d,r*(1+dt/16),22,.24,.05,GOLD,.86);
            }else{
                var rng=new java.util.Random(t.getInt("seed")+wave*37L+i);
                for(int j=0;j<(far?7:18);j++){
                    Vec3 at=o.add(d.yRot((rng.nextFloat()-.5f)*.67f).scale(r*(.16+.76*rng.nextDouble())));
                    double distance=flat(eye.subtract(at)).length();
                    double clear=Mth.clamp((distance-1.7)/6,0,1);
                    double width=.32+.66*rng.nextDouble(),height=.86+4.25*rng.nextDouble();
                    if(clear>0)spire(at,width,height*surge*(.42+.58*clear),j%3==0?GOLD:RED,.84*surge*clear);
                }
                arc(o.add(0,.35,0),d,r*dt/8,22,.55,.36,GOLD,.93);
            }
        }
    }
    private void star(Duke b,CompoundTag t,float time){
        var rock=new StarMesh(t,time,matrix,eye);
        Vec3 c=vec(t,"center").add(0,.072,0),d=vec(t,"d");
        double r=t.getBoolean("court")?51:t.getDouble("r"),radius=rock.radius;
        far=eye.distanceTo(c)>48;
        if(time<72){
            ring(c,r,.23,RED,.94);
            ring(c,r*(1-time/72),.15,GOLD,.85);
            for(int i=0;i<8;i++){
                Vec3 anchor=vec(t,"pillar"+i).add(0,.1,0);
                if(t.getBoolean("court")){
                    if((i&1)==1){
                        ring(anchor.add(0,5,0),5.7,.26,GOLD,.92);
                        ring(Arena.ledge(c,anchor),.48,.14,GOLD,1);
                    }
                    continue;
                }
                ring(anchor,t.getDouble("width"),.13,t.getBoolean("physical")?GOLD:RED,.67);
            }
            if(time>54){
                ring(c,r*(72-time)/18,.56,GOLD,.92);
                ring(c,2.6,.24,RED,.65+.3*Math.sin(time*2.5));
            }
        }
        if(time>=12&&time<88){
            Vec3[] hands=DukeClient.pose(b).hand;
            for(int k=0;k<2;k++){
                Vec3 start=hands[k];
                if(start==null||start.distanceTo(c)>8)continue;
                Vec3 hook=rock.hook(d,k);
                double fraction=Math.min(StarMesh.clamp((time-12)/13),StarMesh.clamp((88-time)/10));
                Vec3 end=start.lerp(hook,fraction);
                links(start,end,true);
                if(time>=25&&time<78){
                    ring(hook,1.47,.25,GOLD,.98);
                    spire(hook.add(0,-1.2,0),.86,2.4,GOLD,.94);
                }
            }
        }
        if(time>=25&&time<94&&eye.distanceTo(c)<128){
            var rng=new java.util.Random(t.getInt("seed"));
            for(int i=0;i<(far?12:32);i++){
                double h=(time/22+rng.nextDouble())%1;
                Vec3 radial=Arena.ray(rng.nextDouble()*Math.PI*2);
                double x=.4+rng.nextDouble()*.57;
                Vec3 p=rock.center.add(radial.scale(x*radius)).add(0,-radius*Math.sqrt(1-x*x),0);
                p=p.add(0,-h*h*(p.y-c.y),0);
                if(p.distanceTo(eye)<2)continue;
                Vec3 v=radial.cross(UP).scale(i%5==0?.21:.075);
                band(p,p.add(0,i%5==0?4.5:1.1,0),v,Vec3.ZERO,GOLD,Math.sin(h*Math.PI)*StarMesh.clamp((94-time)/15),0,2);
            }
        }
        double hit=time-72;
        if(hit>=0&&hit<23){
            double fade=1-hit/23;
            double front=r*Math.min(1,hit/9);
            if(hit<5){
                ring(c,Math.max(1,front),2.1,GOLD,.95-hit*.12);
                arc(c.add(0,.4,0),d,2+hit*1.4,180,1.5,.39,GOLD,1-hit*.2);
            }
            arc(c.add(0,.68,0),d,front,180,1.14,.65,GOLD,fade);
            ring(c,front*.84,.65,RED,fade);
            if(hit<8)arc(c.add(0,1.8,0),d,front*.9,180,.62,1.8,GOLD,.43*(1-hit/8));
            var rng=new java.util.Random(t.getInt("seed"));
            for(int i=0;i<16;i++){
                Vec3 v=Arena.ray(i*Math.PI/8).scale(.3+.8*rng.nextDouble());
                Vec3 p=c.add(v.scale(hit)).add(0,hit*(.5+.44*rng.nextDouble()-.045*hit),0);
                if(p.y>c.y)spire(p,.36,1.2,COAL,fade);
            }
        }
    }
    private void actor(Duke b){
        var t=b.cast();Art a=of(t);
        far=b.distanceToSqr(eye)>1024;
        clock=(b.now()%200+sub)*.21f;
        if(!b.rift().isEmpty())fissures(b.rift(),true,Mth.clamp((b.rift().getLong("until")-b.now()-sub)/9.,0,1));
        if(a==STAR){star(b,t,Inferno.clock(t,b.age()+sub));return;}
        if(a==PILLARS){pillars(t,b.age()+sub);return;}
        if(a==OVERLOAD){
            double time=b.age()+sub;
            Vec3 core=b.position().add(0,.08,0);
            if(time<24){
                ring(core,4-time*.15,.14,RED,.95);
                for(int j=0;j<6;j++){
                    Vec3 d=Arena.ray(j*Math.PI/3+time*.14);
                    band(core.add(d.scale(2.6)),core.add(d.scale(.62)).add(0,2.8,0),d.cross(UP).scale(.14),Vec3.ZERO,GOLD,time/28,0,5);
                }
            }else if(time<39){
                double k=(time-24)/15;
                arc(core.add(0,.48,0),new Vec3(1,0,0),1+7*k,180,.38,.42,GOLD,1-k);
                ring(core,1+5*k,.15,RED,1-k);
            }
            return;
        }
        if(a.slot<0)return;
        double age=b.age()+sub,dt=age-a.hit,r=t.getDouble("r"),angle=t.getDouble("angle");
        Vec3 o=vec(t,"o").add(0,.06,0),d=vec(t,"d"),c=vec(t,"center").add(0,.06,0);
        double fade=Mth.clamp(1-dt/9,0,1),flash=.8+.2*Math.sin(age*1.7);
        var pose=DukeClient.pose(b);
        if(dt>=0&&dt<2&&pose.sparks!=t.getInt("seq")&&a!=CHAIN){
            pose.sparks=t.getInt("seq");
            if(!far&&ModList.get().isLoaded("aaa_particles")&&Minecraft.getInstance().options.graphicsMode().get()!=GraphicsStatus.FABULOUS)
                Slag.emit(b,a==QUAKE||a==RUSH?c:a==BLAST?o.add(0,3,0):o.add(d.scale(r*.7)));
        }
        if(!far&&dt>=0&&dt<10&&a!=CHAIN&&Minecraft.getInstance().options.graphicsMode().get()==GraphicsStatus.FABULOUS){
            Vec3 center=a==QUAKE||a==RUSH?c:a==BLAST?o:o.add(d.scale(r*.7));
            var rng=new java.util.Random(t.getInt("seed"));
            for(int i=0;i<12;i++){
                Vec3 v=d.yRot(rng.nextFloat()*6.28f).scale(.09+.17*rng.nextDouble()).add(0,.21+.21*rng.nextDouble(),0);
                Vec3 p=center.add(v.scale(dt)).add(0,.08-.023*dt*dt,0);
                band(p,p.subtract(v.scale(.67)),v.cross(UP).normalize().scale(.054),Vec3.ZERO,GOLD,fade,0,1);
            }
        }
        if(a.slot==0&&dt<8){
            if(dt<0){
                arc(o,d,r,angle,.13,0,RED,flash);
                arc(o,d,r*.5,angle,r*.5,0,RED,.21);
                for(int s:new int[]{-1,1})line(o,o.add(d.yRot((float)Math.toRadians(s*angle)).scale(r)),.035,flash);
            }
            if(dt>=-2){
                double turn=(a==A2?-1:1)*Mth.clamp(dt/6,-.4,.4);
                arc(o.add(0,a==A3?.34:1.12,0),d.yRot((float)turn),r*.84,angle,.75,.27,RED,fade);
                arc(o.add(0,a==A3?.46:1.26,0),d.yRot((float)turn),r*.90,angle,.22,.12,GOLD,fade);
                if(a==A3&&dt>0)ring(o.add(d.scale(5)),dt*.55,.22,GOLD,fade);
            }
        }else if(a==CHAIN&&age<26){
            for(int i=0;i<t.getInt("count");i++){
                if(dt<0)line(o,vec(t,"end"+i).add(0,.06,0),t.getDouble("width"),flash);
                if(age<10)continue;
                var target=b.level().getEntity(t.getInt("id"+i));
                boolean caught=t.getBoolean("caught"+i)&&target!=null;
                Vec3 end=(caught?target.getPosition(sub):vec(t,"lock"+i)).add(0,1,0);
                Vec3 hand=pose.hand[i];
                if(hand==null||hand.distanceTo(o)>7)hand=o.add(0,2.3,0).add(d.cross(UP).scale(i==0?2:-2));
                links(hand,hand.lerp(end,dt<0?(age-10)/6:caught?1:Math.max(0,1-dt/10)));
            }
        }else if(a==QUAKE){
            if(dt<0){fissures(t,false,flash);ring(c,r,.16,RED,flash);}
            else if(dt<9)arc(c,d,r*(1-fade),180,.32,.25,GOLD,fade);
        }else if(a==RUSH){
            if(dt<0){line(o,c,1,.76);ring(c,r,.14,RED,flash);}
            if(age>=8&&dt<0){
                Vec3 foot=b.getPosition(sub).add(0,.1,0);
                ring(foot,1,.27,GOLD,.9);
                Vec3 v=d.cross(UP);
                for(int s:new int[]{-1,1}){
                    Vec3 toe=foot.add(v.scale(s*.88));
                    band(toe,toe.subtract(d.scale(Math.min(4,foot.distanceTo(o)))),v.scale(.17).add(0,.24,0),Vec3.ZERO,GOLD,.88,0,4);
                }
            }
            if(dt>=0&&dt<9)arc(c.add(0,dt*.36,0),d,r*.84,100,.4,.66,GOLD,fade);
        }else if(a==BLAST){
            if(dt>-9&&dt<4){
                double heat=dt<=0?1+dt/9:1-dt/4;
                Vec3 core=o.add(0,3.62,0).add(d.scale(.68));
                arc(core,d,.33*heat,180,.18*heat,.48*heat,0xffb95c,.86*heat);
            }
            if(dt<0){ring(o,r,.2,RED,flash);ring(o,r*(-dt/12),.12,GOLD,flash);}
            else if(dt<9){
                double radius=r*Math.sqrt(1-fade);
                arc(o.add(0,.44,0),d,radius,180,.46,.43,GOLD,fade);
                ring(o,radius*.78,.28,RED,fade);
                arc(o.add(0,.95,0),d,radius*.96,180,.18,.83,0x0000ff,.86*fade);
            }
        }
    }
    private static class Slag{
        static void emit(Duke b,Vec3 p){
            var info=mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo.create(b.level(),Malga.id("slag")).position(p).scale(1f);
            mod.chloeprime.aaaparticles.api.common.AAALevel.addParticle(b.level(),true,info);
        }
    }
    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles e){
        var w=Minecraft.getInstance().level;if(w==null)return;
        Vec3 eye=e.getCamera().getPosition();
        for(Duke b:w.getEntitiesOfClass(Duke.class,new AABB(eye,eye).inflate(96))){
            Art a=of(b.cast());double t=b.age()+e.getPartialTick()-a.hit;
            if(a==STAR){
                double impact=b.age()+e.getPartialTick()-Inferno.hit(b.cast());
                if(impact>=0&&impact<8&&eye.distanceTo(vec(b.cast(),"center"))<=b.cast().getDouble("r")){
                    e.setPitch(e.getPitch()+(float)(.63*Math.sin(impact*2.6)*(1-impact/8)));break;
                }
            }
            if((a==A3||a==QUAKE)&&b.distanceToSqr(eye)<=144&&t>=0&&t<5){
                e.setPitch(e.getPitch()+(float)(.36*Math.sin(3*t)*(1-t/5)));break;
            }
        }
    }
}
