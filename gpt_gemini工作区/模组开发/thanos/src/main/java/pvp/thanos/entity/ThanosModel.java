package pvp.thanos.entity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import pvp.thanos.ThanosMod;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

public final class ThanosModel extends GeoModel<ThanosEntity> {
    public static final ResourceLocation GEO = ThanosMod.rl("geo/entity/thanos.geo.json");
    public static final ResourceLocation TEX = ThanosMod.rl("textures/entity/thanos.png");
    public static final ResourceLocation ANIM = ThanosMod.rl("animations/entity/thanos.animation.json");

    @Override
    public ResourceLocation getModelResource(ThanosEntity animatable) { return GEO; }

    @Override
    public ResourceLocation getTextureResource(ThanosEntity animatable) { return TEX; }

    @Override
    public ResourceLocation getAnimationResource(ThanosEntity animatable) { return ANIM; }

    @Override
    public void setCustomAnimations(ThanosEntity animatable, long instanceId, AnimationState<ThanosEntity> state) {
        super.setCustomAnimations(animatable, instanceId, state);

        int act = animatable.getAction();
        boolean showStar = animatable.isDyingSnap() || act == ThanosEntity.ACT_SNAP || act == ThanosEntity.ACT_BEAM;
        CoreGeoBone star = getAnimationProcessor().getBone("StarShield");
        if (star != null) {
            star.setHidden(!showStar);
        }

        if (act == ThanosEntity.ACT_NONE && !animatable.isDyingSnap()) {
            CoreGeoBone head = getAnimationProcessor().getBone("AllHead");
            EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
            if (head != null && data != null) {
                head.setRotX(head.getRotX() + Mth.clamp(data.headPitch(), -35F, 35F) * Mth.DEG_TO_RAD);
                head.setRotY(head.getRotY() + Mth.clamp(data.netHeadYaw(), -45F, 45F) * Mth.DEG_TO_RAD);
            }
        }
    }
}
