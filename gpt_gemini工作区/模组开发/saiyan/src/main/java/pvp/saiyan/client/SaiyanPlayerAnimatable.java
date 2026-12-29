package pvp.saiyan.client;

import net.minecraft.client.player.AbstractClientPlayer;
import pvp.saiyan.SaiyanAction;
import pvp.saiyan.SaiyanForm;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * 赛亚人五形态统一 GeckoLib 动画状态机代理：
 *  - 严格采用单一主动全身控制器互斥切换动作，防止 idle 的零缩放骨骼与技能动作混合覆盖
 *  - 根据 runtime_manifest.json 准确设置 loop / hold_on_last_frame / play_once
 */
public final class SaiyanPlayerAnimatable implements GeoAnimatable {
    private static final Map<String, RawAnimation> CLIP_CACHE = new HashMap<>();

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private AbstractClientPlayer boundPlayer;
    private ClientSaiyanState.Entry boundState;
    private float partialTick;
    private int lastSeq = -1;
    private SaiyanForm lastForm = SaiyanForm.NORMAL;
    private boolean wasAirborne = false;

    public void bind(AbstractClientPlayer player, ClientSaiyanState.Entry state, float partialTick) {
        this.boundPlayer = player;
        this.boundState = state;
        this.partialTick = partialTick;
    }

    public AbstractClientPlayer getBoundPlayer() { return boundPlayer; }
    public ClientSaiyanState.Entry getBoundState() { return boundState; }
    public float getPartialTick() { return partialTick; }

    public SaiyanForm activeVisualForm() {
        if (boundState == null) return SaiyanForm.BASE;
        if (boundState.renderForm.isTransformed()) return boundState.renderForm;
        return boundState.form.isTransformed() ? boundState.form : SaiyanForm.BASE;
    }

    public boolean isPlayingSkillOrCombo() {
        if (boundState == null || boundPlayer == null) return false;
        long now = boundPlayer.level().getGameTime();
        return boundState.action != SaiyanAction.IDLE && now < boundState.endTick;
    }

    private static RawAnimation getRawAnimation(String clip) {
        return CLIP_CACHE.computeIfAbsent(clip, name -> {
            if (name.equals(SaiyanAction.CLIP_IDLE)
                    || name.equals(SaiyanAction.CLIP_KI_BARRAGE)
                    || name.equals(SaiyanAction.CLIP_THUNDER_IDLE)) {
                return RawAnimation.begin().thenLoop(name);
            }
            if (name.equals(SaiyanAction.CLIP_JUMP)
                    || name.equals(SaiyanAction.CLIP_SSJ_THRESHOLD)
                    || name.equals(SaiyanAction.CLIP_PALM_SUN)
                    || name.equals(SaiyanAction.CLIP_SUPER_KAMEHAMEHA)
                    || name.equals(SaiyanAction.CLIP_SSJ2_RADIAL_BURST)) {
                return RawAnimation.begin().thenPlayAndHold(name);
            }
            return RawAnimation.begin().thenPlay(name);
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        AnimationController<SaiyanPlayerAnimatable> controller = new SkillPoseController<>(this, "main", 0, state -> {
            AbstractClientPlayer p = boundPlayer;
            ClientSaiyanState.Entry s = boundState;
            if (p == null || s == null) {
                return state.setAndContinue(getRawAnimation(SaiyanAction.CLIP_IDLE));
            }

            SaiyanForm visualForm = activeVisualForm();
            if (visualForm != lastForm) {
                lastForm = visualForm;
                state.getController().forceAnimationReset();
            }

            long now = p.level().getGameTime();
            boolean activeForced = s.action != SaiyanAction.IDLE
                    && s.action != SaiyanAction.FLY
                    && now < s.endTick;

            if (activeForced) {
                if (s.seq != lastSeq) {
                    lastSeq = s.seq;
                    state.getController().forceAnimationReset();
                }
                String clip = (s.animClip == null || s.animClip.isEmpty())
                        ? SaiyanAction.CLIP_IDLE : s.animClip;
                return state.setAndContinue(getRawAnimation(clip));
            }

            boolean airborne = s.isFlying() || (!p.onGround() && !p.isInWater());
            if (airborne && !wasAirborne) {
                state.getController().forceAnimationReset();
            }
            wasAirborne = airborne;

            if (airborne) {
                return state.setAndContinue(getRawAnimation(SaiyanAction.CLIP_JUMP));
            }
            return state.setAndContinue(getRawAnimation(SaiyanAction.CLIP_IDLE));
        }, () -> boundState == null || boundPlayer == null ? -1 : boundState.sampleClip(boundPlayer.level().getGameTime(), partialTick));

        registrar.add(controller);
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
