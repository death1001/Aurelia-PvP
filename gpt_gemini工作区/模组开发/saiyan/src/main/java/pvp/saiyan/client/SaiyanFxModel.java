package pvp.saiyan.client;

import net.minecraft.resources.ResourceLocation;
import pvp.saiyan.SaiyanAction;
import pvp.saiyan.SaiyanMod;
import software.bernie.geckolib.model.GeoModel;

/**
 * 附加 FX 骨骼层模型（遵循 runtime_manifest.json 独立图集与动画映射）。
 */
public final class SaiyanFxModel extends GeoModel<SaiyanFxAnimatable> {
    private static final ResourceLocation GEO_PALM   = SaiyanMod.rl("geo/fx_palm_sun.geo.json");
    private static final ResourceLocation GEO_RADIAL = SaiyanMod.rl("geo/fx_ssj2_radial_burst.geo.json");
    private static final ResourceLocation GEO_VOLLEY = SaiyanMod.rl("geo/fx_azure_volley.geo.json");

    private static final ResourceLocation TEX_PALM   = SaiyanMod.rl("textures/entity/big_bang_reference.png");
    private static final ResourceLocation TEX_SSJ2   = SaiyanMod.rl("textures/entity/ssj2.png");

    private static final ResourceLocation ANIM_PALM   = SaiyanMod.rl("animations/fx_palm_sun.animation.json");
    private static final ResourceLocation ANIM_RADIAL = SaiyanMod.rl("animations/fx_ssj2_radial_burst.animation.json");
    private static final ResourceLocation ANIM_VOLLEY = SaiyanMod.rl("animations/fx_azure_volley.animation.json");

    @Override
    public void setCustomAnimations(SaiyanFxAnimatable a, long id,
            software.bernie.geckolib.core.animation.AnimationState<SaiyanFxAnimatable> state) {
        super.setCustomAnimations(a, id, state);
        if (a.getActiveFxLayer() != SaiyanAction.FX_AZURE_VOLLEY) return;
        var volley = getAnimationProcessor().getBone("AzureVolley");
        if (volley != null) {
            for (var child : volley.getChildBones()) {
                if (!"SurgeMantle".equals(child.getName())) {
                    child.setHidden(true);
                    child.setChildrenHidden(true);
                }
            }
        }
    }

    @Override
    public ResourceLocation getModelResource(SaiyanFxAnimatable a) {
        return switch (a.getActiveFxLayer()) {
            case SaiyanAction.FX_SSJ2_RADIAL_BURST -> GEO_RADIAL;
            case SaiyanAction.FX_AZURE_VOLLEY      -> GEO_VOLLEY;
            default                                -> GEO_PALM;
        };
    }

    @Override
    public ResourceLocation getTextureResource(SaiyanFxAnimatable a) {
        return a.getActiveFxLayer() == SaiyanAction.FX_PALM_SUN ? TEX_PALM : TEX_SSJ2;
    }

    @Override
    public ResourceLocation getAnimationResource(SaiyanFxAnimatable a) {
        return switch (a.getActiveFxLayer()) {
            case SaiyanAction.FX_SSJ2_RADIAL_BURST -> ANIM_RADIAL;
            case SaiyanAction.FX_AZURE_VOLLEY      -> ANIM_VOLLEY;
            default                                -> ANIM_PALM;
        };
    }
}
