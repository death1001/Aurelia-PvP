package pvp.guandao.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.guandao.Net;
import pvp.guandao.Saber;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid=Saber.ID,value=Dist.CLIENT)
public final class Dragons {
    private record Cue(Net.Flight packet,Dragon model,long start){}
    private static final Map<Integer,Cue> active=new LinkedHashMap<>();
    private static final MultiBufferSource.BufferSource buffer=MultiBufferSource.immediate(new BufferBuilder(262144));
    private static final RenderType layer=RenderType.entityTranslucent(new ResourceLocation("guandao","textures/item/jade.png"));
    private static long clock;
    public static float lockedYaw(int entity,float fallback){
        Cue cue=active.get(entity);
        if(cue==null||cue.packet.kind()!=3&&cue.packet.kind()!=6)return fallback;
        return (float)-Math.toDegrees(cue.packet.yaw());
    }
    static void clear(){active.clear();clock=0;}
    static void receive(Net.Flight f){
        active.remove(f.id());
        if(f.kind()==0||f.kind()==2||f.kind()==4&&!f.empowered())return;
        if(active.size()>=24)active.remove(active.keySet().iterator().next());
        active.put(f.id(),new Cue(f,new Dragon(f.kind(),f.range(),f.empowered()),clock-(f.kind()==6?24:0)));
    }
    static void tick(){
        var mc=Minecraft.getInstance();
        if(mc.level==null){clear();return;}
        if(mc.isPaused())return;
        ++clock;
        active.values().removeIf(c->{
            var e=mc.level.getEntity(c.packet.id());
            return clock-c.start>=c.model.end()||e==null||!e.isAlive()
                ||e instanceof net.minecraft.world.entity.player.Player p&&!Saber.holding(p);
        });
    }
    private static final class Writer implements Dragon.Mesh {
        final VertexConsumer out;
        final Matrix4f mat;
        final double dx,dy,dz,sin,cos;
        final float fade;
        Writer(VertexConsumer out,Matrix4f mat,Vec3 d,float angle,float fade){
            this.out=out;this.mat=mat;dx=d.x;dy=d.y;dz=d.z;
            sin=Math.sin(angle);cos=Math.cos(angle);this.fade=fade;
        }
        void emit(Dragon.V v,int c){
            float x=(float)(dx+v.x()*cos+v.z()*sin),y=(float)(dy+v.y()),z=(float)(dz+v.z()*cos-v.x()*sin);
            int alpha=(int)(fade*Math.min(1,Math.max(0,(x*x+y*y+z*z-.18)*.78)));
            // Sample the ivory swatch of the existing atlas, tint per face.
            out.vertex(mat,x,y,z).color(c>>16&255,c>>8&255,c&255,alpha)
                .uv(42/64f,56/64f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0,1,0).endVertex();
        }
        public void face(Dragon.V a,Dragon.V b,Dragon.V c,Dragon.V d,int color){
            emit(a,color);emit(b,color);emit(c,color);emit(d,color);
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(!Echoes.stage(e)||active.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null)return;
        var eye=e.getCamera().getPosition();
        var pose=e.getPoseStack().last().pose();
        int detailed=0,regular=0;
        try{
            for(var cue:active.values()){
                var f=cue.packet;
                double t=clock-cue.start+e.getPartialTick();
                if(f.kind()==3)t=Math.min(23.98,t);
                Vec3 origin=f.origin();
                if(f.kind()==1||f.kind()==5){
                    var entity=mc.level.getEntity(f.id());
                    if(entity!=null)origin=entity.getPosition(e.getPartialTick());
                }
                Vec3 d=origin.subtract(eye);
                int q=BladeEffects.quality(d.length());
                if(q==0)continue;
                if(q>1&&regular++>=8)q=1;
                boolean full=q==3&&detailed<4;
                if(full)detailed++;
                float fade=(float)(238*Math.min(1,Math.max(0,(cue.model.end()-t)/3)));
                Writer writer=new Writer(buffer.getBuffer(layer),pose,d,f.yaw(),fade);
                if(q==1)cue.model.silhouette(writer,t);
                else cue.model.draw(writer,t,full);
            }
        }finally{buffer.endBatch();}
    }
}
