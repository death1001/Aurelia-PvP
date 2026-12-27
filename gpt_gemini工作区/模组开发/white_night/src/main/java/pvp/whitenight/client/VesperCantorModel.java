package pvp.whitenight.client;

import net.minecraft.resources.ResourceLocation;
import pvp.whitenight.WhiteNightMod;
import pvp.whitenight.entity.VesperCantorEntity;
import software.bernie.geckolib.model.GeoModel;

/**
 * 白夜·圣骸骑士 GeckoLib 4 模型与双阶段材质切换（不覆盖一相原贴图，零额外几何）。
 */
public final class VesperCantorModel extends GeoModel<VesperCantorEntity> {
    private static final ResourceLocation GEO =
        new ResourceLocation(WhiteNightMod.MOD_ID, "geo/vesper_cantor.geo.json");
    private static final ResourceLocation ANIM =
        new ResourceLocation(WhiteNightMod.MOD_ID, "animations/vesper_cantor.animation.json");

    public static final ResourceLocation TEX_PHASE1 =
        new ResourceLocation(WhiteNightMod.MOD_ID, "textures/entity/vesper_cantor.png");
    public static final ResourceLocation TEX_PHASE2 =
        new ResourceLocation(WhiteNightMod.MOD_ID, "textures/entity/vesper_cantor_phase2.png");

    public static final ResourceLocation GLOW_PHASE1 =
        new ResourceLocation(WhiteNightMod.MOD_ID, "textures/entity/vesper_cantor_glowmask.png");
    public static final ResourceLocation GLOW_PHASE2 =
        new ResourceLocation(WhiteNightMod.MOD_ID, "textures/entity/vesper_cantor_phase2_glowmask.png");

    @Override
    public ResourceLocation getModelResource(VesperCantorEntity entity) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(VesperCantorEntity entity) {
        return entity.isPhase2Visual(0.0F) ? TEX_PHASE2 : TEX_PHASE1;
    }

    public static ResourceLocation getGlowTexture(VesperCantorEntity entity, float partialTick) {
        return entity.isPhase2Visual(partialTick) ? GLOW_PHASE2 : GLOW_PHASE1;
    }

    public static ResourceLocation getDiffuseTexture(VesperCantorEntity entity, float partialTick) {
        return entity.isPhase2Visual(partialTick) ? TEX_PHASE2 : TEX_PHASE1;
    }

    @Override
    public ResourceLocation getAnimationResource(VesperCantorEntity entity) {
        return ANIM;
    }
}
