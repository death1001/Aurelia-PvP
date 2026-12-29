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
    private boolean far,crowded;
    Embers(RenderLevelStageEvent e){
        matrix=e.getPoseStack().last().pose();eye=e.getCamera().getPosition();sub=e.getPartialTick();
    }
    @SubscribeEvent public static void caldera(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||DukeClient.caldera==null)return;
        var w=Minecraft.getInstance().level;
        if(w==null)return;
        Vec3 eye=e.getCamera().getPosition();
        var actors=w.getEntitiesOfClass(Duke.class,new AABB(eye,eye).inflate(64),
            b->b.isAlive()&&b.distanceToSqr(eye)<=4096&&(of(b.cast())==QUAKE||of(b.cast())==BLAST||Tribunal.handles(of(b.cast()))||!b.rift().isEmpty()));
        if(actors.isEmpty())return;
        var old=RenderSystem.getShader();
        int tex=RenderSystem.getShaderTexture(0);
        RenderSystem.enableDepthTest();RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();RenderSystem.depthMask(false);
        try{
            Tribunal.draw(Tesselator.getInstance().getBuilder(),e.getPoseStack().last().pose(),eye,e.getPartialTick(),actors);
            Caldera.draw(Tesselator.getInstance().getBuilder(),e.getPoseStack().last().pose(),eye,e.getPartialTick(),actors);
        }finally{
            RenderSystem.bindTexture(tex);RenderSystem.setShaderTexture(0,tex);RenderSystem.depthMask(true);
            RenderSystem.enableCull();RenderSystem.disableBlend();RenderSystem.setShader(()->old);
        }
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
            m.crowded=actors.size()>3;
            // Identical portals and intact hulls coincide in the same court.
            // Never merge different clocks, player warnings, chains or seeded fragments.
            CompoundTag previous=null;
            for(var actor:actors)if(of(actor.cast())==STAR){
                var tag=actor.cast();
                float time=Inferno.clock(tag,actor.age()+m.sub);
                if(time<77&&previous!=null&&previous.getLong("start")==tag.getLong("start")
                    &&previous.getBoolean("court")==tag.getBoolean("court")
                    &&previous.getInt("impact")==tag.getInt("impact")
                    &&previous.getDouble("sky")==tag.getDouble("sky")
                    &&previous.getDouble("radius")==tag.getDouble("radius")
                    &&vec(previous,"center").equals(vec(tag,"center")))continue;
                previous=tag;
                new StarMesh(tag,time,m.matrix,m.eye).draw(sky);
                sky=false;
            }

            RenderSystem.setShaderTexture(0,Minecraft.getInstance().getTextureManager().getTexture(Malga.id("textures/entity/malga.png")).getId());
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
    private void links(Vec3 start,Vec3 end,boolean big){
        Vec3 axis=end.subtract(start).normalize();
        Vec3 side=axis.cross(Math.abs(axis.y)>.999?new Vec3(1,0,0):UP).normalize(),up=axis.cross(side);
        double length=start.distanceTo(end);
        int n=Math.min(big?(far?48:96):54,(int)Math.ceil(length/(big?1.28:.41))),m=far?6:10;
        if(n==0)return;
        double size=big?length/n/.43:1;
        double width=big?(far?2.5:2.14):1;
        for(int i=0;i<n;i++){
            Vec3 c=start.lerp(end,(i+.5)/n);
            Vec3 v=side.scale(.72).add(up.scale(i%2==0?.72:-.72));
            Vec3 a=axis.scale(.27*size);
            for(int j=1;j<=m;j++){
                double f=j*Math.PI*2/m;
                Vec3 b=axis.scale(.27*size*Math.cos(f)).add(v.scale(.14*width*Math.sin(f)));
                band(c.add(a),c.add(b),a.normalize().scale(.058*width),b.normalize().scale(.058*width),j%4==1?GOLD:0xbf360b,1,j-1,j);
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
    // Each sector uses a local tangent / radial basis. Interpolate in world units
    // to keep glyphs continuous from the shared apex to the outside border.
    private void sealPoint(Vec3 p,Vec3 local,int color,double alpha,double channel){
        buf.vertex(matrix,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
            .color(color>>16&255,color>>8&255,color&255,(int)(255*alpha))
            .uv((float)local.x,(float)(channel+local.z)).endVertex();
    }
    private void seal(Vec3 o,Vec3 d,double r,int color,double alpha){
        Vec3 side=d.cross(UP);
        Vec3 a=Arena.ray(Math.PI/2-Arena.STEP/2);
        for(int i=1;i<=16;i++){
            Vec3 z=Arena.ray(Math.PI/2+Arena.STEP*(i/16.-.5));
            sealPoint(o,Vec3.ZERO,color,alpha,6);
            sealPoint(o.add(side.scale(a.x*r)).add(d.scale(a.z*r)),a,color,alpha,6);
            sealPoint(o.add(side.scale(z.x*r)).add(d.scale(z.z*r)),z,color,alpha,6);
            sealPoint(o,Vec3.ZERO,color,alpha,6);
            a=z;
        }
    }
    private void script(Vec3 p,double r,double h,int color,double phase,double alpha){
        int n=far?24:48;
        Vec3 a=p.add(Arena.ray(phase).scale(r));
        for(int i=1;i<=n;i++){
            Vec3 z=p.add(Arena.ray(phase+Math.PI*2*i/n).scale(r));
            double u=(i-1.)/n,v=i/(double)n;
            sealPoint(a,new Vec3(u,0,0),color,alpha,9);
            sealPoint(z,new Vec3(v,0,0),color,alpha,9);
            sealPoint(z.add(0,h,0),new Vec3(v,0,1),color,alpha,9);
            sealPoint(a.add(0,h,0),new Vec3(u,0,1),color,alpha,9);
            a=z;
        }
    }
    private void drops(Vec3 p,double phase,double width,double alpha){
        Vec3 side=eye.subtract(p).cross(UP).normalize().scale(width);
        if(p.distanceToSqr(eye)<4)return;
        Vec3 top=p.add(0,width*5,0);
        band(p,top,side,Vec3.ZERO,phase>.5?0xff4a06:0xffb121,alpha,0,1);
        band(p.add(0,-width*2,0),p,Vec3.ZERO,side,GOLD,alpha,0,1);
    }
    private void pillars(CompoundTag t,double age){
        if(age>=112)return;
        Vec3 o=vec(t,"center").add(0,.065,0);
        double r=t.getDouble("r");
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
                boolean ghost=(i&1)==0;
                double size=ghost?2.7:5.85;
                double y=(ghost?3:5)+rise*3+surge*2;
                script(p.add(0,y,0),size,ghost?3:4,color,age*.032*(ghost?1:-1),rise);
                int count=far?6:12;
                for(int k=0;k<count;k++){
                    double f=(k/(double)count+age*.035)%1;
                    Vec3 line=Arena.ray(k*2*Math.PI/count+age*.025);
                    Vec3 low=p.add(line.scale(size)).add(0,ghost?2:1,0);
                    band(low,low.add(0,y+3,0),line.cross(UP).scale(.11),Vec3.ZERO,color,.68*rise,0,5);
                    if(!safe)drops(low.add(0,f*14,0),f,.14,Math.sin(f*Math.PI)*rise);
                }
                if(ghost){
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
            seal(o,d,r,color,flash);
            arc(o,d,r,22.5,.24,0,color,.99);
            for(int side:new int[]{-1,1}){
                Vec3 edge=d.yRot((float)(side*Arena.STEP*.5)),w=edge.cross(UP).scale(.096);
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
                for(int j=0;j<(far?6:14);j++){
                    Vec3 at=o.add(d.yRot((rng.nextFloat()-.5f)*.67f).scale(r*(.16+.76*rng.nextDouble())));
                    double distance=flat(eye.subtract(at)).length();
                    double clear=Mth.clamp((distance-1.7)/6,0,1);
                    double width=.32+.66*rng.nextDouble(),height=.86+4.25*rng.nextDouble();
                    if(clear>0)drops(at.add(0,2*height*surge,0),j%2,width*.21,clear*surge);
                    if(clear>0)spire(at,width,height*surge*(.42+.58*clear),j%3==0?GOLD:RED,.84*surge*clear);
                }
                arc(o.add(0,.35,0),d,r*dt/8,22,.55,.36,GOLD,.93);
            }
        }
    }
    private void star(Duke b,CompoundTag t,float time){
        var rock=new StarMesh(t,time,matrix,eye);
        Vec3 c=vec(t,"center").add(0,.072,0),d=vec(t,"d");
        double r=t.getDouble("r"),radius=rock.radius;
        far=crowded||eye.distanceTo(c)>48;
        if(time<72){
            ring(c,r,.23,RED,.94);
            ring(c,r*(1-time/72),.15,GOLD,.85);
            for(int i=0;i<8;i++){
                Vec3 anchor=vec(t,"pillar"+i).add(0,.1,0);
                if(t.getBoolean("court")){
                    if((i&1)==1){

                        Vec3 cover=Arena.ledge(c,anchor);
                        if(Inferno.sheltered(Minecraft.getInstance().level,t,cover)){
                            ring(anchor.add(0,5,0),5.7,.26,GOLD,.92);
                            ring(cover,.48,.14,GOLD,1);
                            script(anchor.add(0,6,0),5.7,3,GOLD,time*.035,.9);
                        }
                    }
                    continue;
                }
                ring(anchor,t.getDouble("width"),.13,t.getBoolean("physical")?GOLD:RED,.67);
            }
            if(time>54){
                double alpha=Math.min(1,(time-54)/5)*.38;
                if(!crowded)for(int i=0;i<8;i++)seal(c,Arena.ray(i*Arena.STEP),radius*1.4,RED,alpha);
                ring(c,r*(72-time)/18,.56,GOLD,.92);
                ring(c,2.6,.24,RED,.65+.3*Math.sin(time*2.5));
            }
        }
        if(time>=12&&time<88){
            var pose=DukeClient.pose(b);
            for(int k=0;k<4;k++){
                Vec3 start=pose.anchor(b,2+k,null);
                // Bones are world positions, validated relative to their owner, not the distant arena anchor.
                if(start==null||start.distanceToSqr(b.position())>64)start=b.position().add(0,k<2?4.2:2.6,0).add(d.cross(UP).scale(k%2==0?1.45:-1.45));
                Vec3 hook=rock.hook(d,k);
                double fraction=Math.min(StarMesh.clamp((time-12)/13),StarMesh.clamp((88-time)/10));
                Vec3 end=start.lerp(hook,fraction);
                links(start,end,true);
                if(time>=25&&time<78){
                    ring(hook,1.47,.25,GOLD,.98);
                    script(hook.add(0,-.64,0),1.22,1.28,GOLD,time*.08,.9);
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
            if(hit<14){
                for(int i=0;i<24;i+=far?2:1){
                    Vec3 axis=Arena.ray(i*Math.PI/12);
                    Vec3 side=axis.cross(UP);
                    double pulse=Math.sin(Math.PI*hit/14);
                    Vec3 foot=c.add(axis.scale(radius*.8));
                    Vec3 tip=foot.add(axis.scale((4+i%4)*pulse)).add(0,(5+i%5)*pulse,0);
                    if(eye.distanceToSqr(foot)>16)
                        band(foot,tip,side.scale(1.35*pulse),Vec3.ZERO,i%3==0?GOLD:RED,.91*pulse,0,5);
                }
                for(int i=0;i<(far?32:96);i++){
                    double f=hit/14;
                    Vec3 at=c.add(Arena.ray(i*2.39996).scale(Math.min(r,front)*(.49+.5*(i%7)/6.)));
                    drops(at.add(0,.25+(3+i%10)*4*f*(1-f),0),i%2,.11+.05*(i%4),1-f);
                }
                script(c.add(0,.22,0),Math.max(.1,front),3.4*fade,GOLD,hit*.04,.79*fade);
            }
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
                Vec3 p=c.add(v.scale(hit+radius*.78)).add(0,hit*(.5+.44*rng.nextDouble()-.045*hit),0);
                if(p.y>c.y)spire(p,.36,1.2,COAL,fade);
            }
        }
    }
    private void actor(Duke b){
        var t=b.cast();Art a=of(t);
        far=crowded||b.distanceToSqr(eye)>1024;
        clock=(b.now()%200+sub)*.21f;
        if(a==QUAKE||a==BLAST)return;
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
    }
    // Roll around the optical axis keeps the crosshair ray and player rotations unchanged.
    private static final double STRENGTH=Mth.clamp(Integer.getInteger("malga.shakePercent",100),0,100)/100.;
    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles e){
        var w=Minecraft.getInstance().level;
        if(w==null||STRENGTH==0)return;
        Vec3 eye=e.getCamera().getPosition();
        double best=0;
        for(Duke b:w.getEntitiesOfClass(Duke.class,new AABB(eye,eye).inflate(128))){
            var tag=b.cast();
            Art a=of(tag);
            double age=b.age()+e.getPartialTick(), time=age-a.hit;
            double amp,range,life;
            Vec3 source=vec(tag,"o");
            switch(a){
                case A1,A2 -> {amp=a==A1?.24:-.3;life=4;range=12;}
                case CHAIN -> {
                    int i=tag.getBoolean("caught0")?0:1;
                    if(!tag.getBoolean("caught"+i))continue;
                    var target=w.getEntity(tag.getInt("id"+i));
                    if(target==null)continue;
                    source=target.position();amp=.32;life=4;range=8;
                }
                case RUSH -> {source=vec(tag,"center");amp=.78;life=7;range=16;}
                case A3 -> {amp=.38;life=5;range=15;}
                case QUAKE -> {source=vec(tag,"center");amp=.70;life=7;range=20;}
                case BLAST -> {amp=.65;life=6;range=14;}
                case PILLARS -> {
                    if(age<32||age>=112)continue;
                    time=(age-32)%24;source=vec(tag,"center");amp=.68;life=6;range=tag.getDouble("r");
                }
                case STAR -> {
                    source=vec(tag,"center");
                    int hit=Inferno.hit(tag);
                    if(age<hit){time=age-hit*.75;amp=.36;life=6;}
                    else{time=age-hit;amp=1.48;life=11;}
                    range=tag.getDouble("r");
                }
                default -> {continue;}
            }
            if(time<0||time>=life||range<=0)continue;
            double gain=Mth.clamp((range-eye.distanceTo(source))/(range*.75),0,1);
            double angle=amp*gain*Math.sin(time*2.28)*Math.pow(1-time/life,1.45);
            if(Math.abs(angle)>Math.abs(best))best=angle;
        }
        if(best!=0)e.setRoll(e.getRoll()+(float)(best*STRENGTH));
    }
}
