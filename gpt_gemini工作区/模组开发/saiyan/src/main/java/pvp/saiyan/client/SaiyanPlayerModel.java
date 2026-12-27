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

    // 离线动画中的长射线不随碰撞更新，只保留手部聚能，弹道由实际实体和射线绘制。
    private static final String[] BAKED_TRAILS = {
            "DragonFlight", "PalmSunCore", "PalmSunWaves",
            "WaveBeam", "StreamA", "StreamB", "StreamC", "GoldTorrent", "GoldSlipstream",
            "GoldBreaker1", "GoldBreaker2", "GoldBreaker3", "SolarShot",
            "VolleyA", "VolleyB", "VolleyC", "VolleyD", "VolleyE", "VolleyF",
            "VolleyA2", "VolleyB2", "VolleyC2", "VolleyD2", "VolleyE2", "VolleyF2"
    };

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
        if (player == null) return;
        for (String name : BAKED_TRAILS) {
            CoreGeoBone bone = getAnimationProcessor().getBone(name);
            if (bone != null) {
                bone.setHidden(true);
                bone.setChildrenHidden(true);
            }
        }
        if (animatable.isPlayingSkillOrCombo()) return;

        float partial = animatable.getPartialTick();
        if (player.onGround() && !player.isInWater() && !animatable.getBoundState().isFlying()) {
            float stride = Mth.clamp(player.walkAnimation.speed(partial), 0, 1);
            float phase = player.walkAnimation.position(partial) * 0.6662F;
            float swing = Mth.cos(phase) * stride;
            swingBone("RightLeg", swing * 1.1F);
            swingBone("LeftLeg", -swing * 1.1F);
            swingBone("RightLowerLeg", -Math.max(0, Mth.sin(phase)) * stride * 0.55F);
            swingBone("LeftLowerLeg", -Math.max(0, -Mth.sin(phase)) * stride * 0.55F);
            swingBone("RightArm", -swing * 0.75F);
            swingBone("LeftArm", swing * 0.75F);
        }

        // 非技能动作期间启用自然头部视线追踪
        CoreGeoBone head = getAnimationProcessor().getBone("Head");
        if (head != null) {
            float pt = animatable.getPartialTick();
            float bodyYaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
            float headYaw = Mth.rotLerp(pt, player.yHeadRotO, player.yHeadRot);
            float netYaw = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -50.0F, 50.0F);
            float pitch = Mth.clamp(Mth.lerp(pt, player.xRotO, player.getXRot()), -35.0F, 35.0F);
            head.setRotY(-netYaw * Mth.DEG_TO_RAD);
            head.setRotX(-pitch * Mth.DEG_TO_RAD);
        }
    }

    private void swingBone(String name, float angle) {
        CoreGeoBone bone = getAnimationProcessor().getBone(name);
        if (bone != null) bone.setRotX(angle);
    }
}
