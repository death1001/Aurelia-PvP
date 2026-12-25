package pvp.thanos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import pvp.thanos.entity.ThanosIllusionEntity;
import pvp.thanos.entity.ThanosIllusionModel;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import javax.annotation.Nullable;

/** 现实宝石虚影渲染器：略带猩红半透明幻影质感，与真身清晰区分但保持威慑。 */
public final class ThanosIllusionRenderer extends GeoEntityRenderer<ThanosIllusionEntity> {
    public ThanosIllusionRenderer(EntityRendererProvider.Context context) {
        super(context, new ThanosIllusionModel());
        this.withScale(ThanosPlayerRenderer.THANOS_SCALE, ThanosPlayerRenderer.THANOS_SCALE);
        this.shadowRadius = 0.65F;
    }

    @Override
    public RenderType getRenderType(ThanosIllusionEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    public void actuallyRender(PoseStack poseStack, ThanosIllusionEntity animatable, BakedGeoModel model,
                               RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                               boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay,
                red * 1.0F, green * 0.62F, blue * 0.72F, alpha * 0.68F);
    }
}
