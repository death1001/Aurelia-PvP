package abyss;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** All quadrilaterals depth-test against the world; neither effect touches the sky or camera. */
final class SigilRenderer {
    static final RenderType EYE=RenderType.entityTranslucentEmissive(new ResourceLocation("thegaze","textures/gui/skill_z.png"));
    static final RenderType RING=RenderType.entityTranslucentEmissive(new ResourceLocation("thegaze","textures/fx/edict_ring.png"));
    static void draw(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || (Sigils.eyes.isEmpty()&&Sigils.pulses.isEmpty()))return;
        var m=Minecraft.getInstance();if(m.level==null)return;
        var bs=m.renderBuffers().bufferSource();var ps=event.getPoseStack();Vec3 cam=event.getCamera().getPosition();float f=event.getPartialTick();
        for(var e:Sigils.eyes.entrySet()){
            var t=m.level.getEntity(e.getKey());if(t==null||!t.isAlive())continue;
            var at=t.getPosition(f).add(0,t.getBbHeight()+.5,0);if(at.distanceToSqr(cam)>1296)continue;
            float elapsed=Sigils.age+f-e.getValue();int a=(int)(240*Mth.clamp(elapsed/4,0,1)*Mth.clamp((80-elapsed)/8,0,1));
            ps.pushPose();ps.translate(at.x-cam.x,at.y-cam.y,at.z-cam.z);ps.mulPose(event.getCamera().rotation());
            ps.scale(1.45f,.95f,1);quad(bs.getBuffer(EYE),ps.last(),a);ps.popPose();
        }
        bs.endBatch(EYE);
        for(var ring:Sigils.pulses){var at=ring.at();if(at.distanceToSqr(cam)>1296)continue;
            float t=Sigils.age+f-ring.born();float u=Mth.clamp(t/14f,0,1),r=1+11*(1-(1-u)*(1-u));
            int a=(int)(244*Mth.clamp((18-t)/5,0,1));ps.pushPose();
            ps.translate(at.x-cam.x,at.y-cam.y+.095,at.z-cam.z);ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
            ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(t*1.1f));ps.scale(2*r,2*r,1);
            quad(bs.getBuffer(RING),ps.last(),a);ps.popPose();
        }bs.endBatch(RING);
    }
    static void quad(VertexConsumer v,PoseStack.Pose mat,int a){vertex(v,mat,-.5f,-.5f,0,1,a);vertex(v,mat,.5f,-.5f,1,1,a);vertex(v,mat,.5f,.5f,1,0,a);vertex(v,mat,-.5f,.5f,0,0,a);}
    static void vertex(VertexConsumer v,PoseStack.Pose m,float x,float y,float u,float w,int a){v.vertex(m.pose(),x,y,0).color(255,255,255,a).uv(u,w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(m.normal(),0,0,1).endVertex();}
}