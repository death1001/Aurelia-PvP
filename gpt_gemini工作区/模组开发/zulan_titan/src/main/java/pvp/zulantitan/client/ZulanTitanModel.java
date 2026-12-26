package pvp.zulantitan.client;

import net.minecraft.resources.ResourceLocation;
import pvp.zulantitan.ZulanTitanMod;
import pvp.zulantitan.entity.ZulanAnimationState.CoreMaterial;
import pvp.zulantitan.entity.ZulanTitanEntity;
import software.bernie.geckolib.model.GeoModel;

public final class ZulanTitanModel extends GeoModel<ZulanTitanEntity> {
    private static final ResourceLocation GEO =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "geo/zulan_titan.geo.json");
    private static final ResourceLocation ANIM =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "animations/zulan_titan.animation.json");

    public static final ResourceLocation TEX_NORMAL =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "textures/entity/zulan_titan.png");
    public static final ResourceLocation TEX_OVERLOAD =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "textures/entity/zulan_titan_overload.png");
    public static final ResourceLocation TEX_EXHAUSTED =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "textures/entity/zulan_titan_exhausted.png");

    public static final ResourceLocation GLOW_NORMAL =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "textures/entity/zulan_titan_glowmask.png");
    public static final ResourceLocation GLOW_OVERLOAD =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "textures/entity/zulan_titan_overload_glowmask.png");
    public static final ResourceLocation GLOW_EXHAUSTED =
        new ResourceLocation(ZulanTitanMod.MOD_ID, "textures/entity/zulan_titan_exhausted_glowmask.png");

    @Override
    public ResourceLocation getModelResource(ZulanTitanEntity entity) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(ZulanTitanEntity entity) {
        CoreMaterial mat = entity.getCoreMaterial(0.0F);
        return switch (mat) {
            case OVERLOAD_RED -> TEX_OVERLOAD;
            case EXHAUSTED_AMBER -> TEX_EXHAUSTED;
            case NORMAL_BLUE -> TEX_NORMAL;
        };
    }

    public static ResourceLocation getGlowTexture(ZulanTitanEntity entity, float partialTick) {
        CoreMaterial mat = entity.getCoreMaterial(partialTick);
        return switch (mat) {
            case OVERLOAD_RED -> GLOW_OVERLOAD;
            case EXHAUSTED_AMBER -> GLOW_EXHAUSTED;
            case NORMAL_BLUE -> GLOW_NORMAL;
        };
    }

    @Override
    public ResourceLocation getAnimationResource(ZulanTitanEntity entity) {
        return ANIM;
    }
}
