package pvp.guandao.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.ParticleStatus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pvp.guandao.*;
import pvp.guandao.client.Dragon.V;
import static java.lang.Math.*;

@Mod.EventBusSubscriber(modid=Saber.ID,value=Dist.CLIENT)
public final class BladeEffects {
    static final ResourceLocation ATLAS=new ResourceLocation("guandao","textures/effect/ink.png");
    static final RenderType LAYER=RenderType.entityTranslucentEmissive(ATLAS);
    static final MultiBufferSource.BufferSource batch=MultiBufferSource.immediate(new BufferBuilder(262144));
    static final boolean epic=ModList.get().getModContainerById("epicfight")
        .map(m->"20.14.17".equals(m.getModInfo().getVersion().toString())).orElse(false);
    static long clock;
    static int shake;
    static boolean capturing;
    static final Matrix4f inverse=new Matrix4f();
    static final class State {
        int stacks;
        long changed=-100,awake=-100,sweep=-100,horse=-100,rear=-100;
        float yaw;
        boolean strong;
        final Deque<Sample> path=new ArrayDeque<>();
        final Deque<Sample> view=new ArrayDeque<>();
        void reset(){
            path.clear();view.clear();
            sweep=horse=rear=awake=-100;
        }
    }
    record Sample(double t,V heel,V tip){}
    record Burst(int id,int kind,Vec3 at,float yaw,boolean heavy,long start){}
    static final Map<Integer,State> states=new HashMap<>();
    static final Deque<Burst> bursts=new ArrayDeque<>();
    static final Minecraft mc=Minecraft.getInstance();
    static State state(int id){return states.computeIfAbsent(id,k->new State());}
    static void clear(){states.clear();bursts.clear();clock=shake=0;capturing=false;}
    static void depart(int id){Echoes.depart(id);states.remove(id);bursts.removeIf(q->q.id==id);}
    static void burst(Burst b){
        while(bursts.size()>=48)bursts.removeFirst();
        bursts.addLast(b);
    }
    static void receive(Object msg){
        if(mc.level==null)return;
        if(msg instanceof Net.Power p){
            State s=state(p.id());
            if(s.stacks!=p.stacks())s.changed=clock;
            s.stacks=p.stacks();
            if(s.stacks<3)s.awake=-100;
            if(p.burst()){
                s.awake=clock;

            }
        }else if(msg instanceof Net.Strike hit){
            float angle=(float)-toRadians(hit.yaw());
            var samples=state(hit.id()).path;
            if(samples.size()>1&&clock-samples.getLast().t<2){
                var it=samples.descendingIterator();
                V tangent=it.next().tip.sub(it.next().tip);
                if(tangent.len()>.04)angle=(float)atan2(-tangent.z(),tangent.x());
            }
            burst(new Burst(hit.id(),-1,hit.center(),angle,hit.heavy(),clock));
            if(hit.heavy()&&mc.player!=null&&hit.id()==mc.player.getId())shake=3;
        }else if(msg instanceof Net.Flight f){
            State s=state(f.id());
            if(f.kind()==0){
                s.reset();
                bursts.removeIf(b->b.id==f.id()&&b.kind>0);
            }else if(f.kind()==8||f.kind()==9){
                burst(new Burst(f.id(),f.kind(),f.origin(),f.yaw(),f.empowered(),clock));
            }else if(f.kind()==1){
                s.sweep=clock;s.strong=f.empowered();s.yaw=f.yaw();
            }else if(f.kind()==2&&f.empowered()){
                s.horse=clock;s.rear=-100;s.yaw=f.yaw();
            }else if(f.kind()==5&&f.empowered()&&clock-s.horse<18){
                s.rear=clock;
            }
        }
    }
    static void tick(){
        if(mc.level==null){clear();return;}
        if(mc.isPaused())return;
        clock++;
        if(shake>0)shake--;
        bursts.removeIf(b->clock-b.start>=12);
        states.entrySet().removeIf(e->{
            var entity=mc.level.getEntity(e.getKey());
            State s=e.getValue();
            if(!(entity instanceof Player p)||!p.isAlive())return true;
            if(!Saber.holding(p)){
                s.reset();
                return s.stacks==0;
            }
            return false;
        });
    }
    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e){
        if(shake<=0||!Saber.SHAKE.get())return;
        double k=max(0,shake-e.getPartialTick());
        e.setRoll(e.getRoll()+(float)(.15*k*sin(k*3)));
    }
    static int quality(double dist){
        if(dist>64)return 0;
        int q=dist>32?1:dist>16?2:3;
        ParticleStatus setting=mc.options.particles().get();
        if(Saber.QUALITY.get()!=0)return min(q,Saber.QUALITY.get());
        return min(q,setting==ParticleStatus.MINIMAL?1:setting==ParticleStatus.DECREASED?2:3);
    }
    static final class Painter implements Ink.Canvas {
        final VertexConsumer out;
        final Matrix4f mat;
        final boolean world;
        Painter(VertexConsumer out,Matrix4f mat,boolean world){this.out=out;this.mat=mat;this.world=world;}
        void point(V p,int rgb,int alpha,float u,float v){
            float x=(float)p.x(),y=(float)p.y(),z=(float)p.z();
            if(world){
                float a=mat.m00()*x+mat.m10()*y+mat.m20()*z+mat.m30();
                float b=mat.m01()*x+mat.m11()*y+mat.m21()*z+mat.m31();
                float c=mat.m02()*x+mat.m12()*y+mat.m22()*z+mat.m32();
                alpha=(int)(alpha*min(1,max(0,(a*a+b*b+c*c-.24)*.87)));
            }
            out.vertex(mat,x,y,z).color((rgb>>16)&255,(rgb>>8)&255,rgb&255,alpha)
                .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0,1,0).endVertex();
        }
        public void quad(V a,V b,V c,V d,int color,double opacity,int tile){
            if(opacity<.009)return;
            int alpha=(int)(min(1,opacity)*255);
            float u=(tile%4)*.25f+.002f,v=(tile/4)*.25f+.002f;
            point(a,color,alpha,u,v);point(b,color,alpha,u+.246f,v);
            point(c,color,alpha,u+.246f,v+.246f);point(d,color,alpha,u,v+.246f);
        }
    }
    static V transform(Matrix4f mat,V v,Vec3 eye){
        Vector3f a=mat.transformPosition(new Vector3f((float)v.x(),(float)v.y(),(float)v.z()));
        return new V(a.x+eye.x,a.y+eye.y,a.z+eye.z);
    }
    static void sample(Deque<Sample> samples,Matrix4f mat,Vec3 eye,double t,boolean live){
        V heel=transform(mat,Profile.EDGE[1],eye);
        V tip=transform(mat,Profile.EDGE[Profile.EDGE.length-1],eye);
        Sample last=samples.peekLast();
        if(last!=null){
            if(t-last.t<.075)return;
            if(t-last.t>1.7||last.tip.sub(tip).len()>3.7)samples.clear();
        }
        if(live)samples.addLast(new Sample(t,heel,tip));
        while(samples.size()>32||!samples.isEmpty()&&t-samples.getFirst().t>4)samples.removeFirst();
    }
    static void ribbon(Painter c,Deque<Sample> samples,double t,int stacks,int quality,Vec3 eye){
        Sample prev=null;
        V offset=new V(eye.x,eye.y,eye.z);
        for(Sample cur:samples){
            if(prev!=null){
                double speed=cur.tip.sub(prev.tip).len()/max(.075,cur.t-prev.t);
                double opacity=Dragon.sat((speed-.025)*3.8)*Dragon.sat(1-(t-cur.t)/4);
                if(opacity>.01)Ink.trail(c,prev.heel.sub(offset),prev.tip.sub(offset),
                    cur.heel.sub(offset),cur.tip.sub(offset),opacity,stacks,quality);
            }
            prev=cur;
        }
    }
    /** Receives the live hand matrix after the vanilla or Epic Fight wrist transform. */
    public static void hand(LivingEntity owner,ItemStack stack,ItemDisplayContext ctx,boolean left,PoseStack pose,MultiBufferSource buffers){
        if(!(owner instanceof Player p)||!stack.is(Saber.SWORD.get())||!Saber.holding(p)||(stack!=p.getMainHandItem()&&left!=(p.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT))||mc.level==null||mc.player==null)return;
        boolean first=ctx==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||ctx==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        if(!first&&ctx!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND&&ctx!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)return;
        if(!first&&!capturing)return;
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        int q=quality(eye.distanceTo(p.position()));
        if(q==0||p.isInvisibleTo(mc.player))return;
        var s=state(p.getId());
        double t=clock+mc.getFrameTime();
        boolean live=p.swinging||t-s.sweep<(s.strong?18:10)||Echoes.active(p.getId())||epic&&pvp.guandao.compat.EpicRender.attacking(p);
        pose.pushPose();
        try{
            // Reapply the exact display transform of the held variant (Forge separate_transforms).
            float h=left?-1:1;
            pose.translate(first?h/16.:0,1/16.,first?-.25:0);
            pose.mulPose(Axis.YP.rotationDegrees((first?-76:-90)*h));
            if(first)pose.mulPose(Axis.ZP.rotationDegrees(16*h));
            float size=first?.77f:1.09f;
            pose.scale(size,size,size);
            var mat=pose.last().pose();
            var out=buffers.getBuffer(LAYER);
            Ink.blade(new Painter(out,mat,false),t,s.stacks,t-s.changed,q);
            if(first){
                sample(s.view,mat,Vec3.ZERO,t,live);
                ribbon(new Painter(out,new Matrix4f(),false),s.view,t,s.stacks,q,Vec3.ZERO);
            }else{
                sample(s.path,new Matrix4f(inverse).mul(mat),eye,t,live);
            }
        }finally{pose.popPose();}
    }
    static Painter canvas(Matrix4f view,Vec3 d,float yaw){
        return new Painter(batch.getBuffer(LAYER),new Matrix4f(view)
            .translate((float)d.x,(float)d.y,(float)d.z).rotateY(yaw),true);
    }
    @SubscribeEvent public static void stage(RenderLevelStageEvent e){
        if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS){
            inverse.set(e.getPoseStack().last().pose()).invert();
            capturing=true;
        }else if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)capturing=false;
        if(!Echoes.stage(e)||mc.level==null||mc.player==null)return;
        var view=e.getPoseStack().last().pose();
        var eye=e.getCamera().getPosition();
        double t=clock+e.getPartialTick();
        int rich=0;
        try{
            Echoes.draw(view,eye,t,e.getPartialTick());
            for(var entry:states.entrySet()){
                if(!(mc.level.getEntity(entry.getKey()) instanceof Player p)||!Saber.holding(p)||p.isInvisibleTo(mc.player))continue;
                State s=entry.getValue();
                Vec3 d=p.getPosition(e.getPartialTick()).subtract(eye);
                int q=quality(d.length());
                if(q==0)continue;
                if(!s.path.isEmpty()&&t-s.path.getLast().t<4&&!(p==mc.player&&mc.options.getCameraType().isFirstPerson()))
                    ribbon(canvas(view,Vec3.ZERO,0),s.path,t,s.stacks,q,eye);
                float yaw=(float)-toRadians(p.yBodyRot);
                if(t-s.awake<15)Ink.awakening(canvas(view,d,yaw),t-s.awake);
                if(s.stacks==3&&q>=2)Ink.cloud(canvas(view,d,yaw),t);
                double z=t-s.sweep;
                if(z<5)Ink.charge(canvas(view,d,s.yaw),z,q);
                else if(s.strong&&z>=8&&z<13)Ink.charge(canvas(view,d,s.yaw),z-8,q);
                double gallop=t-s.horse,lift=t-s.rear;
                if(gallop<20&&(lift<8||s.rear<s.horse&&gallop<14)){
                    var c=canvas(view,d,s.yaw);
                    double rearing=lift<8?Dragon.smooth(lift/4):0;
                    double strength=.69*Dragon.smooth(gallop/1.5)*(lift<8?1-Dragon.smooth((lift-3)/5):1);
                    if(mc.player==p&&mc.options.getCameraType().isFirstPerson())strength*=.33;
                    if(q>1&&rich<6)new RedHare(c.mesh(strength),lift<8?gallop-lift:gallop,rearing,q==3&&rich++<4).draw();
                    else c.stamp(new V(0,1.05,0),Ink.Z.mul(1.63),Dragon.UP.mul(.76),RedHare.FIRE,strength,11);
                    if(lift<8)for(int i=0;i<q*10;i++){
                        V origin=new V(.75*Ink.seed(i)-.38,.47+Ink.seed(i+17)+lift*.13,1.95*Ink.seed(i+23)-.91);
                        c.stamp(origin,Dragon.X.mul(.18),Dragon.UP.mul(.44),i%3==0?Ink.GOLD:RedHare.FIRE,sin(lift*PI/8)*.69,15);
                    }
                }
            }
            for(Burst b:bursts){
                Vec3 d=b.at.subtract(eye);
                int q=quality(d.length());
                if(q==0)continue;
                Painter c=canvas(view,d,b.yaw);
                if(b.kind==-1)Ink.impact(c,t-b.start,b.heavy,q);
                else Ink.sweep(c,t-b.start,b.kind==9,q);
            }
        }finally{batch.endBatch();}
    }
}


