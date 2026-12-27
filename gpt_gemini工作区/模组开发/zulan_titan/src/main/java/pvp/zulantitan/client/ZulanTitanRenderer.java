package pvp.zulantitan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import pvp.zulantitan.entity.ZulanTitanEntity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * 祖蓝泰坦渲染器：
 * - 野生 Boss 1.0x 原尺寸（6 格高）；友方微型泰坦自动按 0.55x（约 3.3 格高）缩放并缩小脚底阴影；
 * - 附加独立高饱和自发光层（蓝 / 红 / 琥珀 *_glowmask.png）；
 * - 死亡停机动画保留跪姿倒下，不叠加原版 90 度侧翻。
 */
public final class ZulanTitanRenderer extends GeoEntityRenderer<ZulanTitanEntity> {
    public ZulanTitanRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ZulanTitanModel());
        this.shadowRadius = 1.9F;
        this.addRenderLayer(new ZulanGlowLayer(this));
    }

    @Override
    public void preRender(PoseStack poseStack, ZulanTitanEntity animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        float sc = animatable.getRenderScale();
        this.shadowRadius = 1.9F * sc;
        if (!isReRender && Math.abs(sc - 1.0F) > 1.0e-3F) {
            poseStack.scale(sc, sc, sc);
        }
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
            partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    protected float getDeathMaxRotation(ZulanTitanEntity entity) {
        return 0.0F;
    }

    @Override
    public RenderType getRenderType(ZulanTitanEntity animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    private static final class ZulanGlowLayer extends GeoRenderLayer<ZulanTitanEntity> {
        ZulanGlowLayer(GeoRenderer<ZulanTitanEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, ZulanTitanEntity entity, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            if (entity.isDeadOrDying() && entity.getBodyElapsed() >= 54) {
                return;
            }
            ResourceLocation glowTex = ZulanTitanModel.getGlowTexture(entity, partialTick);
            RenderType glowType = RenderType.entityTranslucentEmissive(glowTex);
            getRenderer().reRender(
                bakedModel,
                poseStack,
                bufferSource,
                entity,
                glowType,
                bufferSource.getBuffer(glowType),
                partialTick,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                1.0F, 1.0F, 1.0F, 1.0F
            );
        }
    }
}
