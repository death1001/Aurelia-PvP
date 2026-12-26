package pvp.zulantitan.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import pvp.zulantitan.ZulanTitanMod;
import pvp.zulantitan.entity.ZulanSatelliteEntity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public final class ZulanSatelliteRenderer extends GeoEntityRenderer<ZulanSatelliteEntity> {
    private static final ResourceLocation GEO =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "geo/zulan_satellite.geo.json");
    private static final ResourceLocation ANIM =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "animations/zulan_satellite.animation.json");
    private static final ResourceLocation TEX =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "textures/entity/zulan_satellite.png");
    private static final ResourceLocation GLOW =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "textures/entity/zulan_satellite_glowmask.png");

    public ZulanSatelliteRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<>() {
            @Override public ResourceLocation getModelResource(ZulanSatelliteEntity e) { return GEO; }
            @Override public ResourceLocation getTextureResource(ZulanSatelliteEntity e) { return TEX; }
            @Override public ResourceLocation getAnimationResource(ZulanSatelliteEntity e) { return ANIM; }
        });
        this.shadowRadius = 0.45F;
        this.addRenderLayer(new SatelliteGlowLayer(this));
    }

    @Override
    public RenderType getRenderType(ZulanSatelliteEntity animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    private static final class SatelliteGlowLayer extends GeoRenderLayer<ZulanSatelliteEntity> {
        SatelliteGlowLayer(GeoRenderer<ZulanSatelliteEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, ZulanSatelliteEntity entity, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowType = RenderType.entityTranslucentEmissive(GLOW);
            boolean red = entity.isOverloaded();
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
                red ? 1.0F : 1.0F,
                red ? 0.25F : 1.0F,
                red ? 0.22F : 1.0F,
                1.0F
            );
        }
    }
}
