package pvp.thanos.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import pvp.thanos.entity.ThanosModel;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public final class ThanosPlayerModel extends GeoModel<ThanosPlayerAnimatable> {

    @Override
    public ResourceLocation getModelResource(ThanosPlayerAnimatable animatable) { return ThanosModel.GEO; }

    @Override
    public ResourceLocation getTextureResource(ThanosPlayerAnimatable animatable) { return ThanosModel.TEX; }

    @Override
    public ResourceLocation getAnimationResource(ThanosPlayerAnimatable animatable) { return ThanosModel.ANIM; }

    @Override
    public void setCustomAnimations(ThanosPlayerAnimatable animatable, long instanceId,
                                    AnimationState<ThanosPlayerAnimatable> state) {
        super.setCustomAnimations(animatable, instanceId, state);

        CoreGeoBone star = getAnimationProcessor().getBone("StarShield");
        if (star != null) {
            star.setHidden(!animatable.shouldShowStarShield());
        }

        AbstractClientPlayer player = animatable.getBoundPlayer();
        if (player != null && !player.getMainHandItem().isEmpty() && !player.getMainHandItem().is(pvp.thanos.ThanosMod.MORPHER.get())
            && !animatable.usesGemPose() && net.minecraftforge.fml.ModList.get().isLoaded("epicfight")
            && NativeWeaponPose.apply(this,player,animatable.getPartialTick())) return;
        if (player != null && !animatable.isPlayingLockHeadSkill()) {
            CoreGeoBone head = getAnimationProcessor().getBone("AllHead");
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
