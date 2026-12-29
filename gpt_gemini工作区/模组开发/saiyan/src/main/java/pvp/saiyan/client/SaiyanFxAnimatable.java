package pvp.saiyan.client;

import net.minecraft.client.player.AbstractClientPlayer;
import pvp.saiyan.SaiyanAction;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 附加特效骨骼层（fx_palm_sun / fx_ssj2_radial_burst / fx_azure_volley）动画器，
 * 与施法者实体根、朝向和同一起始 tick 严格同步，动作结束或中断立即停播。
 */
public final class SaiyanFxAnimatable implements GeoAnimatable {
    private static final RawAnimation ANIM_PALM   = RawAnimation.begin().thenPlayAndHold(SaiyanAction.CLIP_PALM_SUN);
    private static final RawAnimation ANIM_RADIAL = RawAnimation.begin().thenPlayAndHold(SaiyanAction.CLIP_SSJ2_RADIAL_BURST);
    private static final RawAnimation ANIM_VOLLEY = RawAnimation.begin().thenPlay(SaiyanAction.CLIP_AZURE_VOLLEY);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private AbstractClientPlayer boundPlayer;
    private int activeFxLayer = SaiyanAction.FX_NONE;
    private int lastSeq = -1;
    private float partialTick;

    public void bind(AbstractClientPlayer player, int fxLayer, int seq, float partialTick) {
        this.boundPlayer = player;
        this.activeFxLayer = fxLayer;
        this.partialTick = partialTick;
        if (seq != lastSeq) {
            lastSeq = seq;
            this.resetPending = true;
        }
    }

    private boolean resetPending = false;

    public int getActiveFxLayer() { return activeFxLayer; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new SkillPoseController<>(this, "fx", 0, state -> {
            if (resetPending) {
                resetPending = false;
                state.getController().forceAnimationReset();
            }
            return switch (activeFxLayer) {
                case SaiyanAction.FX_PALM_SUN          -> state.setAndContinue(ANIM_PALM);
                case SaiyanAction.FX_SSJ2_RADIAL_BURST -> state.setAndContinue(ANIM_RADIAL);
                case SaiyanAction.FX_AZURE_VOLLEY      -> state.setAndContinue(ANIM_VOLLEY);
                default -> state.setAndContinue(ANIM_PALM);
            };
        }, () -> {
            if (boundPlayer==null) return -1;
            var entry=ClientSaiyanState.get(boundPlayer.getUUID());
            return entry==null ? -1 : entry.sampleClip(boundPlayer.level().getGameTime(),partialTick);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object o) {
        return boundPlayer != null ? (boundPlayer.tickCount + partialTick) : 0.0D;
    }
}
