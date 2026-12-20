package pvp.infinitygauntlet.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.core.particles.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.infinitygauntlet.*;

@Mod.EventBusSubscriber(modid=Gauntlet.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class WallRenderer extends EntityRenderer<RealityWall> {
    private static final ResourceLocation TEX=Gauntlet.id("textures/entity/reality_wall.png");
    public WallRenderer(EntityRendererProvider.Context c){super(c);}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(Gauntlet.WALL.get(),WallRenderer::new);}
    @Override public ResourceLocation getTextureLocation(RealityWall w){return TEX;}
    @Override public void render(RealityWall w,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        pose.pushPose();if(!w.alongX())pose.mulPose(Axis.YP.rotationDegrees(90));
        var out=buffers.getBuffer(RenderType.entityTranslucentEmissive(TEX));
        float t=w.tickCount+partial, r=RealityWall.WIDTH/2, h=RealityWall.HEIGHT;
        int opacity=(int)(w.remaining()<=20?165+80*Math.sin(t*1.2):225+20*Math.sin(t*.2));
        // No culling on this render type. Keep the full collision outline visible during deployment.
        float top=h*Math.min(1,t/5);
        if(top<h)quad(out,pose.last(),r,0,h,0,1,95);
        quad(out,pose.last(),r,0,top,0,1,opacity);
        float scan=(t%32)/32*top;
        quad(out,pose.last(),r,scan,Math.min(top,scan+.055f),0,.016f,opacity);
        pose.popPose();
    }
    private static void quad(VertexConsumer v,PoseStack.Pose m,float r,float bottom,float top,float u,float end,int alpha){
        emit(v,m,-r,bottom,0,end,alpha);emit(v,m,r,bottom,1,end,alpha);
        emit(v,m,r,top,1,u,alpha);emit(v,m,-r,top,0,u,alpha);
    }
    private static void emit(VertexConsumer v,PoseStack.Pose m,float x,float y,float u,float t,int alpha){
        v.vertex(m.pose(),x,y,0).color(255,255,255,alpha).uv(u,t).overlayCoords(OverlayTexture.NO_OVERLAY)
         .uv2(LightTexture.FULL_BRIGHT).normal(m.normal(),0,0,1).endVertex();
    }
}
