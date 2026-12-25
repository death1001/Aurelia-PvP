package pvp.hulk.entity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import pvp.hulk.HulkMod;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

public final class HulkModel extends GeoModel<HulkEntity> {
    public static final ResourceLocation GEO = HulkMod.rl("geo/entity/hulk.geo.json");
    public static final ResourceLocation TEX = HulkMod.rl("textures/entity/hulk.png");
    public static final ResourceLocation ANIM = HulkMod.rl("animations/entity/hulk.animation.json");

    @Override
    public ResourceLocation getModelResource(HulkEntity animatable) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(HulkEntity animatable) {
        return TEX;
    }

    @Override
    public ResourceLocation getAnimationResource(HulkEntity animatable) {
        return ANIM;
    }

    @Override
    public void setCustomAnimations(HulkEntity animatable, long instanceId, AnimationState<HulkEntity> state) {
        super.setCustomAnimations(animatable, instanceId, state);

        CoreGeoBone shockwave = getAnimationProcessor().getBone("shockwave");
        if (shockwave != null) {
            shockwave.setHidden(animatable.getAction() != HulkEntity.ACT_ROAR);
        }

        if (animatable.getAction() == HulkEntity.ACT_NONE) {
            CoreGeoBone head = getAnimationProcessor().getBone("head");
            EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
            if (head != null && data != null) {
                head.setRotX(head.getRotX() + Mth.clamp(data.headPitch(), -35F, 35F) * Mth.DEG_TO_RAD);
                head.setRotY(head.getRotY() + Mth.clamp(data.netHeadYaw(), -45F, 45F) * Mth.DEG_TO_RAD);
            }
        }
    }
}
