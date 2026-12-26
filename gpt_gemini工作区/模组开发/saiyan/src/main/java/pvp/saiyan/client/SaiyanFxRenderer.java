package pvp.saiyan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;

public final class SaiyanFxRenderer extends GeoObjectRenderer<SaiyanFxAnimatable> {
    public static final SaiyanFxRenderer INSTANCE = new SaiyanFxRenderer();

    private SaiyanFxRenderer() {
        super(new SaiyanFxModel());
    }

    @Override
    public void preRender(PoseStack poseStack, SaiyanFxAnimatable animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        this.objectRenderTranslations = new Matrix4f(poseStack.last().pose());
        scaleModelForRender(this.scaleWidth, this.scaleHeight, poseStack, animatable, model,
                isReRender, partialTick, packedLight, packedOverlay);
    }

    public void renderAttached(PoseStack poseStack, SaiyanFxAnimatable animatable,
                               MultiBufferSource buffers, int packedLight) {
        RenderType rt = RenderType.entityTranslucent(getTextureLocation(animatable));
        VertexConsumer consumer = buffers.getBuffer(rt);
        render(poseStack, animatable, buffers, rt, consumer, 0xF000F0);
    }
}
