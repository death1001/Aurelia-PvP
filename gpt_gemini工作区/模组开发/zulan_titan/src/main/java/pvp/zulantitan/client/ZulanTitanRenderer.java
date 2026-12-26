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
 * - 几何本身 96 单位 = 6 格高，严格 1.0x 原尺寸绘制；
 * - 附加独立高饱和自发光层（normal 蓝 / overload 红 / exhausted 琥珀 *_glowmask.png）；
 * - 死亡停机动画完整保留跪姿倒下，不做原版 90 度侧翻。
 */
public final class ZulanTitanRenderer extends GeoEntityRenderer<ZulanTitanEntity> {
    public ZulanTitanRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ZulanTitanModel());
        this.shadowRadius = 1.9F;
        this.addRenderLayer(new ZulanGlowLayer(this));
    }

    @Override
    protected float getDeathMaxRotation(ZulanTitanEntity entity) {
        // death_shutdown 动画本身已包含跪地停机姿态，禁止原版翻倒旋转叠加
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
                // 54 tick optic_off 后熄灭核心发光层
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
