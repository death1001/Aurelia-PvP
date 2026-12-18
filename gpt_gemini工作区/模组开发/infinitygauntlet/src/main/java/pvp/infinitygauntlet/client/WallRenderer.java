package pvp.infinitygauntlet.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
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
        var out=buffers.getBuffer(RenderType.entityTranslucent(TEX));var m=pose.last();
        float r=RealityWall.WIDTH/2,h=RealityWall.HEIGHT;
        emit(out,m,-r,0,0,1); emit(out,m,r,0,1,1); emit(out,m,r,h,1,0); emit(out,m,-r,h,0,0);
        pose.popPose();
    }
    private static void emit(VertexConsumer v,PoseStack.Pose m,float x,float y,float u,float t){
        v.vertex(m.pose(),x,y,0).color(255,255,255,225).uv(u,t).overlayCoords(OverlayTexture.NO_OVERLAY)
         .uv2(15728880).normal(m.normal(),0,0,1).endVertex();
    }
}
