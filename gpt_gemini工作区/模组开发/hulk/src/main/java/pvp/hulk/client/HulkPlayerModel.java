package pvp.hulk.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import pvp.hulk.entity.HulkModel;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/** 玩家变身浩克所用的 GeckoLib 模型（复用 3 格全骨骼资产，支持非怒吼隐藏声波环与实时头部视线追踪）。 */
public final class HulkPlayerModel extends GeoModel<HulkPlayerAnimatable> {

    @Override
    public ResourceLocation getModelResource(HulkPlayerAnimatable animatable) {
        return HulkModel.GEO;
    }

    @Override
    public ResourceLocation getTextureResource(HulkPlayerAnimatable animatable) {
        return HulkModel.TEX;
    }

    @Override
    public ResourceLocation getAnimationResource(HulkPlayerAnimatable animatable) {
        return HulkModel.ANIM;
    }

    @Override
    public void setCustomAnimations(HulkPlayerAnimatable animatable, long instanceId,
                                    AnimationState<HulkPlayerAnimatable> state) {
        super.setCustomAnimations(animatable, instanceId, state);

        CoreGeoBone shockwave = getAnimationProcessor().getBone("shockwave");
        if (shockwave != null) {
            shockwave.setHidden(!animatable.isPlayingRoar());
        }

        AbstractClientPlayer player = animatable.getBoundPlayer();
        if (player != null && !animatable.isPlayingExclusiveSkill()) {
            CoreGeoBone head = getAnimationProcessor().getBone("head");
            if (head != null) {
                float pt = animatable.getPartialTick();
                float bodyYaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
                float headYaw = Mth.rotLerp(pt, player.yHeadRotO, player.yHeadRot);
                float netYaw = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -55.0F, 55.0F);
                float pitch = Mth.clamp(Mth.lerp(pt, player.xRotO, player.getXRot()), -40.0F, 40.0F);
                head.setRotY(head.getRotY() - netYaw * Mth.DEG_TO_RAD);
                head.setRotX(head.getRotX() - pitch * Mth.DEG_TO_RAD);
            }
        }
    }
}
