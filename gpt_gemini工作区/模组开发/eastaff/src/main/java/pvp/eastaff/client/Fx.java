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
    static final List<Net.Rift> rifts=new ArrayList<>();
    record Link(long start,Net.Bind b){}
    static final class Scene{
        Net.Crown c;Vec3[] tops;Map<Integer,Net.Wave> waves=new HashMap<>();
        Scene(Net.Crown c){this.c=c;tops=new Vec3[c.count()];for(int i=0;i<tops.length;i++)tops[i]=Magic.gate(c,i);}
    }
    static float phase(net.minecraft.world.entity.LivingEntity wielder){
        if(wielder==null||world==null)return 0;long t=world.getGameTime();
        for(var r:rifts)if(r.caster()==wielder.getId()&&t>=r.start()&&t-r.start()<8)return (float)(((t-r.start())%3)*.1+.001);
        return 0;
    }
    static void clear(){world=null;scenes.clear();links.clear();rifts.clear();}
    static void tick(){var w=Minecraft.getInstance().level;if(world!=w){clear();world=w;}if(w==null)return;long t=w.getGameTime();
        scenes.values().removeIf(s->t>s.c.start()+(s.c.waves()-1)*s.c.period()+s.c.warning()+6);
        links.values().removeIf(l->t>=l.start+40);rifts.removeIf(r->t>r.start()+8);
    }
    static void receive(Object msg){tick();if(world==null)return;
        if(msg instanceof Net.Rift r)rifts.add(r);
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
            if(m<3)for(var s:scenes.values()){
                var c=s.c;double age=t-c.start();if(age<0||Math.hypot(eye.x-c.pos().x,eye.z-c.pos().z)>192)continue;
                if(m==0){
                    for(int i=0;i<c.count();i++){
                        double f=Math.min(1,Math.max(0,(age-(i%3)*1.3+.25)/3));if(f==0)continue;
                        int wave=i%c.waves();double until=age-wave*c.period()-c.warning();if(until>6)continue;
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
                    double local=age-v.n()*c.period();if(local<0||local>c.warning()+5)continue;
                    for(var col:v.cols()){
                        var top=s.tops[col.i()];var floor=new Vec3(top.x,col.y()+.05,top.z);
                        if(m==1){
                            if(local<=c.warning()+3)d.ring(floor,c.blade(),t*.08,local<c.warning()-2?0xffcf77:0xffffff,(float)(.72+.23*Math.sin(local)));
                        }else{
                            double q=Math.max(0,Math.min(1,(local-c.warning()*.30)/(c.warning()*.70)));
                            if(q<=0)continue;var tip=top.lerp(floor,q);double len=Math.min(10,Math.max(.01,top.y-tip.y));
                            float a=(float)Math.min(1,(c.warning()+5-local)/4);d.beam(tip.add(0,len,0),tip,.34,0xffe398,a);
                        }
                    }
                }
            }else if(m==3){for(var l:links.values()){
                var p=l.b.at().add(0,.8,0);if(eye.distanceToSqr(p)>128*128)continue;double t0=t-l.start;
                for(int j=0;j<4;j++){double a=j*Math.PI*.5+.6;Vec3 f=p.add(Math.cos(a)*1.45,.4+(j%2)*.65,Math.sin(a)*1.45);
                    d.beam(f,p.add(Math.sin(a)*.22,.18*Math.cos(t0*.09+j),Math.cos(a)*.22),.10,0xffd877,.94f);}
            }}else for(var r:rifts){double age=t-r.start();if(age<0||age>8)continue;Vec3 v=r.direction().normalize(),side=v.cross(Y).normalize();if(side.lengthSqr()<.01)side=X;float f=(float)(1-age/8);
                for(int j=-4;j<=4;j++){double a=Math.toRadians(r.half()*j/4.0);Vec3 end=r.pos().add(v.scale(15*Math.cos(a))).add(side.scale(15*Math.sin(a)));
                    d.beam(r.pos().add(v.scale(.8)),end,j==0?.25:.09,j==0?0xffcf73:0xe52a43,f);}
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
