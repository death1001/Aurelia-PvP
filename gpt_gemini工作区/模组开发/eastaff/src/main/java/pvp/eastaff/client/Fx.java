package pvp.eastaff.client;
import java.util.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.*;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eastaff.*;

@Mod.EventBusSubscriber(modid=Ea.ID,value=Dist.CLIENT)
public final class Fx {
    static final String[] LAYERS={"gate","warning","blade","chain","rift"};
    static final RenderType[] MAT=Arrays.stream(LAYERS).map(n->RenderType.entityTranslucent(new ResourceLocation("eastaff","textures/effect/"+n+".png"))).toArray(RenderType[]::new);
    static final MultiBufferSource.BufferSource batch=MultiBufferSource.immediate(new BufferBuilder(32000));
    static final Vec3 X=new Vec3(1,0,0),Y=new Vec3(0,1,0),Z=new Vec3(0,0,1);
    static ClientLevel world;
    static final Map<Long,Scene> scenes=new LinkedHashMap<>();
    static final Map<Integer,Link> links=new LinkedHashMap<>();
    static final Map<Integer,Net.Motion> motions=new HashMap<>();
    static final List<Net.Rift> rifts=new ArrayList<>();
    record Link(long start,Net.Bind b){}
    static final class Scene{
        Net.Crown c;Vec3[] tops;Map<Integer,Net.Wave> waves=new HashMap<>();
        Scene(Net.Crown c){this.c=c;tops=new Vec3[c.count()];for(int i=0;i<tops.length;i++)tops[i]=Magic.gate(c,i);}
    }
    static float phase(net.minecraft.world.entity.LivingEntity wielder){
        if(wielder==null||world==null)return 0;long t=world.getGameTime();
        for(var r:rifts)if(r.caster()==wielder.getId()&&t>=r.start()&&t-r.start()<26)return (float)(((t-r.start())%3)*.1+.001);
        return 0;
    }
    static void clear(){world=null;motions.clear();scenes.clear();links.clear();rifts.clear();}
    static void tick(){var w=Minecraft.getInstance().level;if(world!=w){clear();world=w;}if(w==null)return;long t=w.getGameTime();
        motions.values().removeIf(m->t-m.start()>32);
        scenes.values().removeIf(s->t>s.c.start()+(s.c.waves()-1)*s.c.period()+s.c.warning()+s.c.period()+8);
        links.values().removeIf(l->t>=l.start+40);rifts.removeIf(r->t>r.start()+26);
    }
    static void receive(Object msg){tick();if(world==null)return;
        if(msg instanceof Net.Motion m)motions.put(m.caster(),m);
        else if(msg instanceof Net.Rift r)rifts.add(r);
        else if(msg instanceof Net.Chains c)for(var b:c.list())links.put(b.entity(),new Link(c.start(),b));
        else if(msg instanceof Net.Crown c)scenes.computeIfAbsent(c.id(),id->new Scene(c));
        else if(msg instanceof Net.Wave v){var s=scenes.get(v.id());if(s!=null)s.waves.put(v.n(),v);}
        else if(msg instanceof Net.End e)scenes.remove(e.id());
    }
    public static void quad(VertexConsumer out,PoseStack.Pose pose,Vec3 eye,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,float alpha){
        vert(out,pose,eye,a,0,1,rgb,alpha);vert(out,pose,eye,b,1,1,rgb,alpha);vert(out,pose,eye,c,1,0,rgb,alpha);vert(out,pose,eye,d,0,0,rgb,alpha);
    }
    static void vert(VertexConsumer v,PoseStack.Pose pose,Vec3 eye,Vec3 p,float u,float w,int k,float a){
        v.vertex(pose.pose(),(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z)).color((k>>16)&255,(k>>8)&255,k&255,(int)(255*Math.max(0,Math.min(1,a)))).uv(u,w)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(),0,1,0).endVertex();
    }
    record Draw(VertexConsumer out,PoseStack.Pose pose,Vec3 eye){
        void sprite(Vec3 p,Vec3 right,Vec3 up,int color,float a){quad(out,pose,eye,p.subtract(right).subtract(up),p.add(right).subtract(up),p.add(right).add(up),p.subtract(right).add(up),color,a);}
        void ring(Vec3 p,double r,double t,int color,float a){double x=Math.cos(t)*r,z=Math.sin(t)*r;sprite(p,new Vec3(x,0,z),new Vec3(-z,0,x),color,a);}
        void beam(Vec3 from,Vec3 to,double width,int color,float a){var f=to.subtract(from);if(f.lengthSqr()<1e-8)return;var u=f.normalize().cross(eye.subtract(from).normalize());if(u.lengthSqr()<.01)u=X;u=u.normalize().scale(width);quad(out,pose,eye,from.subtract(u),from.add(u),to.add(u),to.subtract(u),color,a);}
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||world==null||world!=Minecraft.getInstance().level)return;
        if(scenes.isEmpty()&&links.isEmpty()&&rifts.isEmpty())return;
        var eye=e.getCamera().getPosition();double t=world.getGameTime()+e.getPartialTick();boolean low=Minecraft.getInstance().options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL;
        for(int m=0;m<MAT.length;m++){
            var d=new Draw(batch.getBuffer(MAT[m]),e.getPoseStack().last(),eye);
            if(m==0){
                for(var link:links.values()){
                    double age=t-link.start;
                    Vec3 p=link.b.at().add(0,.055,0);
                    if(age<0||age>=40||eye.distanceToSqr(p)>80*80)continue;
                    float alpha=(float)Math.min(1,(40-age)/6);
                    d.ring(p,1.7-.46*Math.min(1,age/7),age*.055,0xffdb88,.92f*alpha);
                    if(!low)d.ring(p.add(0,.035,0),.84,-age*.08,0xff8862,.74f*alpha);
                }
                for(var r:rifts){
                    double age=t-r.start();
                    if(age<0||age>=26)continue;
                    Vec3 v=r.direction(),side=v.cross(Y).normalize();
                    if(side.lengthSqr()<.01)side=X;
                    Vec3 up=side.cross(v);
                    for(int k=0;k<(low?1:3);k++){
                        double u=(age-k*3)/18;
                        if(u<0||u>=1)continue;
                        double a=age*.11*(k==1?-1:1),size=.6+3.7*u;
                        Vec3 point=r.pos().add(v.scale(2+11*u));
                        d.sprite(point,side.scale(Math.cos(a)*size).add(up.scale(Math.sin(a)*size)),
                            up.scale(Math.cos(a)*size).subtract(side.scale(Math.sin(a)*size)),
                            k==1?0xffdf96:0xff4852,(float)(.58*Math.sin(Math.PI*u)));
                    }
                }
            }
            if(m<3)for(var s:scenes.values()){
                var c=s.c;double age=t-c.start();if(age<0||Math.hypot(eye.x-c.pos().x,eye.z-c.pos().z)>192)continue;
                if(m==0){
                    for(int i=0;i<c.count();i++){
                        double offset=(Pattern.jitter(c.seed(),i)-0.5)*c.period()*1.15;
                        int wave=i%c.waves();
                        double lead=wave*c.period()+offset-age;
                        if(lead>20||lead< -c.warning()-6)continue;
                        double f=Math.min(1,Math.min((age+1)/4,(20-lead)/5));if(f<=0)continue;
                        double until=age-wave*c.period()-c.warning()-offset;if(until>6)continue;
                        float a=(float)(until>0?1-until/6:.85);
                        d.ring(s.tops[i],(low?1.20:1.50)*f,t*.018+i*.3,0xffdb8a,a);
                    }
                    // Broad ornamental cartouches make the vault readable even 128 m above the player.
                    if(!low){double scale=Math.min(1,(age+1)/5.0);
                        for(int tier=0;tier<3;tier++){
                            double y=Pattern.top(c.pos().y,c.height(),tier*2-2,c.limit());
                            var pole=new Vec3(c.pos().x,y+.06,c.pos().z);
                            d.ring(pole,(c.radius()+1.8+tier*1.2)*scale,t*(tier==1?-.011:.009),0xffc56c,.10f);
                        }
                    }
                }else for(var v:s.waves.values()){
                    double local=age-v.n()*c.period();if(local<-c.period()||local>c.warning()+c.period()+6)continue;
                    for(var col:v.cols()){
                        double jitter=Pattern.jitter(c.seed(),col.i());
                        double offset=(jitter-0.5)*c.period()*1.15;
                        double impactAt=c.warning()+offset;
                        double speed=0.85+0.35*Pattern.jitter(c.seed()^0x517cc1b727220a95L,col.i());
                        double fallDur=Math.max(1.8,c.warning()*0.42)/speed;
                        var top=s.tops[col.i()];var floor=new Vec3(top.x,col.y()+.05,top.z);
                        if(m==1){
                            if(local>=Math.max(0,offset)&&local<=impactAt+2.5)d.ring(floor,c.blade(),t*.08+jitter*6.28,local<impactAt-1.5?0xffcf77:0xffffff,(float)(.72+.23*Math.sin(local+jitter*6.28)));
                        }else{
                            double u=(local-(impactAt-fallDur))/fallDur;
                            if(u<=0||local>impactAt+3.5)continue;
                            double q=Math.min(1.0,Math.pow(u,1.35));
                            var tip=top.lerp(floor,q);double len=Math.min(18,Math.max(.01,top.y-tip.y));
                            float a=(float)Math.min(1,(impactAt+3.5-local)/3.0);d.beam(tip.add(0,len,0),tip,.34,0xffe398,a);
                        }
                    }
                }
            }else if(m==3){
                for(var l:links.values()){
                    var p=l.b.at().add(0,.86,0);
                    double age=t-l.start,dist=eye.distanceToSqr(p);
                    if(dist>128*128||age<0||age>=40)continue;
                    float fade=(float)Math.min(1,(40-age)/6);
                    double tighten=Math.min(1,age/7);
                    for(int j=0;j<4;j++){
                        double a=j*Math.PI*.5+.6+.35*tighten;
                        Vec3 radial=new Vec3(Math.cos(a),0,Math.sin(a));
                        Vec3 anchor=p.add(radial.scale(2.1-.55*tighten)).add(0,j%2==0?1.25:-.73,0);
                        Vec3 lock=p.add(radial.scale(.24)).add(0,.12*Math.sin(age*.25+j),0);
                        d.beam(anchor,lock,.135,0xffe093,fade);
                        if(low||dist>48*48)continue;
                        Vec3 spark=anchor.lerp(lock,(age*.09+j*.23)%1);
                        d.beam(spark.add(0,-.19,0),spark.add(0,.19,0),.08,0xffffff,fade);
                    }
                    if(low||dist>48*48)continue;
                    for(int k=0;k<2;k++){
                        Vec3 prev=null;
                        for(int i=0;i<=10;i++){
                            double a=i*.77+k*Math.PI+age*.058;
                            double radius=.84-.39*tighten+.045*Math.sin(age*.46);
                            Vec3 next=p.add(radius*Math.cos(a),i*.13-.58,radius*Math.sin(a));
                            if(prev!=null)d.beam(prev,next,.061,k==0?0xffedaf:0xffae54,fade);
                            prev=next;
                        }
                    }
                }
            }else for(var r:rifts){
                double age=t-r.start();
                if(age<0||age>=26)continue;
                Vec3 v=r.direction().normalize(),side=v.cross(Y).normalize();
                if(side.lengthSqr()<.01)side=X;
                Vec3 up=side.cross(v),origin=r.pos().add(v.scale(1.1));
                float fade=(float)Math.min(1,(26-age)/13);
                double half=Math.toRadians(r.half()),reach=15-.8*Math.exp(-age);
                d.beam(origin,r.pos().add(v.scale(reach)),.52,0xff334b,.86f*fade);
                d.beam(origin,r.pos().add(v.scale(reach)),.18,0xfff1ad,fade);
                for(int j=-4;j<=4;j++){
                    if(j==0)continue;
                    double a=half*j/4;
                    Vec3 ray=v.scale(Math.cos(a)).add(side.scale(Math.sin(a)));
                    d.beam(origin,r.pos().add(ray.scale(reach)),.135,Math.abs(j)==4?0xffdb86:0xff4057,fade);
                }
                if(low)continue;
                for(int k=0;k<3;k++){
                    double u=(age-3*k)/19;
                    if(u<0||u>1)continue;
                    Vec3 prev=null;
                    for(int i=0;i<=24;i++){
                        double a=half*(i/12.0-1),radius=2+13*(1-Math.pow(1-u,2));
                        Vec3 next=r.pos().add(v.scale(Math.cos(a)*radius)).add(side.scale(Math.sin(a)*radius))
                            .add(up.scale(.24*Math.sin(i*.84+age*.44)+.5*(k-1)));
                        if(prev!=null)d.beam(prev,next,.115,k==1?0xffedaa:0xff3049,(float)Math.sin(Math.PI*u));
                        prev=next;
                    }
                }
            }
            // Sky gate ink is emissive: ordinary camera fog would extinguish every rune
            // on a four-chunk client. Keep depth testing for terrain and restore fog immediately.
            if(m==0){
                float oldStart=com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart(),oldEnd=com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd();
                try{com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(2048);com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd(4096);batch.endBatch(MAT[m]);}
                finally{com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(oldStart);com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd(oldEnd);}
            }else batch.endBatch(MAT[m]);
        }
    }
    private Fx(){}
}
