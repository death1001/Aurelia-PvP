package pvp.saiyan.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import pvp.saiyan.SaiyanForm;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * 动态切换五档赛亚人独立几何、图集与动画资源的 GeckoLib 模型：
 *  - base / ssj1 / ssj2 / ssj3 / ssj4 各自独立加载，互不覆盖身体与发型。
 */
public final class SaiyanPlayerModel extends GeoModel<SaiyanPlayerAnimatable> {

    @Override
    public ResourceLocation getModelResource(SaiyanPlayerAnimatable animatable) {
        return animatable.activeVisualForm().geoLocation();
    }

    @Override
    public ResourceLocation getTextureResource(SaiyanPlayerAnimatable animatable) {
        return animatable.activeVisualForm().textureLocation();
    }

    @Override
    public ResourceLocation getAnimationResource(SaiyanPlayerAnimatable animatable) {
        return animatable.activeVisualForm().animationLocation();
    }

    @Override
    public void setCustomAnimations(SaiyanPlayerAnimatable animatable, long instanceId,
                                    AnimationState<SaiyanPlayerAnimatable> state) {
        super.setCustomAnimations(animatable, instanceId, state);
        AbstractClientPlayer player = animatable.getBoundPlayer();
        if (player == null || animatable.isPlayingSkillOrCombo()) return;

        // 非技能动作期间启用自然头部视线追踪
        CoreGeoBone head = getAnimationProcessor().getBone("Head");
        if (head != null) {
            float pt = animatable.getPartialTick();
            float bodyYaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
            float headYaw = Mth.rotLerp(pt, player.yHeadRotO, player.yHeadRot);
            float netYaw = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -50.0F, 50.0F);
            float pitch = Mth.clamp(Mth.lerp(pt, player.xRotO, player.getXRot()), -35.0F, 35.0F);
            head.setRotY(head.getRotY() - netYaw * Mth.DEG_TO_RAD);
            head.setRotX(head.getRotX() - pitch * Mth.DEG_TO_RAD);
        }
    }
}
