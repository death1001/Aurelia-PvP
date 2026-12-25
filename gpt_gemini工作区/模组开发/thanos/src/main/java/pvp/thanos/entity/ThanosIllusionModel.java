package pvp.thanos.entity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public final class ThanosIllusionModel extends GeoModel<ThanosIllusionEntity> {
    @Override
    public ResourceLocation getModelResource(ThanosIllusionEntity animatable) { return ThanosModel.GEO; }

    @Override
    public ResourceLocation getTextureResource(ThanosIllusionEntity animatable) { return ThanosModel.TEX; }

    @Override
    public ResourceLocation getAnimationResource(ThanosIllusionEntity animatable) { return ThanosModel.ANIM; }

    @Override
    public void setCustomAnimations(ThanosIllusionEntity animatable, long instanceId,
                                    AnimationState<ThanosIllusionEntity> state) {
        super.setCustomAnimations(animatable, instanceId, state);
        CoreGeoBone star = getAnimationProcessor().getBone("StarShield");
        if (star != null) star.setHidden(true);
    }
}
