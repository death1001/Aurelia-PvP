package pvp.thanos.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;
import pvp.thanos.network.ThanosStatePacket;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 玩家变身灭霸全骨骼动画状态机：
 *  - 站立待机 → idle
 *  - 走路 → walk
 *  - 奔跑 → run
 *  - 跳跃 → jump
 *  - 普攻 / 力量宝石（V） → attack
 *  - 空间宝石（B） → blink
 *  - 时间宝石（R） → idle + 绿光残影叠加
 *  - 现实宝石（Z） / 六宝石射线（X） → beam
 *  - 打响指（C） → snap
 *  - 其余无对应动作一律回落 idle，避免卡帧
 */
public final class ThanosPlayerAnimatable implements GeoAnimatable {

    private static final RawAnimation ANIM_IDLE   = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_WALK   = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ANIM_RUN    = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation ANIM_JUMP   = RawAnimation.begin().thenPlay("jump");
    private static final RawAnimation ANIM_ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation ANIM_BEAM   = RawAnimation.begin().thenLoop("beam");
    private static final RawAnimation ANIM_BLINK  = RawAnimation.begin().thenPlay("blink");
    private static final RawAnimation ANIM_SNAP   = RawAnimation.begin().thenPlay("snap");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private AbstractClientPlayer boundPlayer;
    private ClientThanosState.Entry boundState;
    private float partialTick;
    private int lastActionSeq = -1;
    private boolean wasAirborne = false;
    private int currentAction = ThanosStatePacket.ACTION_NONE;

    public void bind(AbstractClientPlayer player, ClientThanosState.Entry state, float partialTick) {
        this.boundPlayer = player;
        this.boundState = state;
        this.partialTick = partialTick;
    }

    public AbstractClientPlayer getBoundPlayer() { return boundPlayer; }
    public float getPartialTick() { return partialTick; }

    boolean usesGemPose(){
        return boundState!=null && (boundState.snapWindup || boundState.beamActive ||
            (boundState.action!=ThanosStatePacket.ACTION_NONE && boundPlayer.level().getGameTime()<boundState.actionEndTick));
    }

    public boolean shouldShowStarShield() {
        return currentAction == ThanosStatePacket.ACTION_SNAP
                || currentAction == ThanosStatePacket.ACTION_BEAM
                || (boundState != null && (boundState.beamActive || boundState.snapWindup));
    }

    public boolean isPlayingLockHeadSkill() {
        return currentAction == ThanosStatePacket.ACTION_SNAP;
    }

    private boolean isMovingHoriz(AbstractClientPlayer p) {
        double dx = p.getX() - p.xo;
        double dz = p.getZ() - p.zo;
        Vec3 v = p.getDeltaMovement();
        return (dx * dx + dz * dz > 0.0005D) || (v.x * v.x + v.z * v.z > 0.0012D);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        AnimationController<ThanosPlayerAnimatable> controller = new AnimationController<>(this, "main", 3, state -> {
            AbstractClientPlayer p = boundPlayer;
            ClientThanosState.Entry s = boundState;
            if (p == null || s == null) {
                currentAction = ThanosStatePacket.ACTION_NONE;
                return state.setAndContinue(ANIM_IDLE);
            }

            long now = p.level().getGameTime();
            // Player-only playback: retain shared NPC animation assets and align the fist peak with tick 3.
            state.getController().setAnimationSpeed(s.action == ThanosStatePacket.ACTION_ATTACK && now < s.actionEndTick ? 1.45D : 1.0D);
            if (s.snapWindup) {
                if (s.actionSeq != lastActionSeq) {
                    lastActionSeq = s.actionSeq;
                    state.getController().forceAnimationReset();
                }
                currentAction = ThanosStatePacket.ACTION_SNAP;
                return state.setAndContinue(ANIM_SNAP);
            }
            if (s.beamActive) {
                currentAction = ThanosStatePacket.ACTION_BEAM;
                return state.setAndContinue(ANIM_BEAM);
            }

            boolean hasForced = s.action != ThanosStatePacket.ACTION_NONE && now < s.actionEndTick;
            if (hasForced && s.actionSeq != lastActionSeq) {
                lastActionSeq = s.actionSeq;
                state.getController().forceAnimationReset();
            }

            if (hasForced) {
                currentAction = s.action;
                return switch (s.action) {
                    case ThanosStatePacket.ACTION_SNAP   -> state.setAndContinue(ANIM_SNAP);
                    case ThanosStatePacket.ACTION_BEAM   -> state.setAndContinue(ANIM_BEAM);
                    case ThanosStatePacket.ACTION_BLINK  -> state.setAndContinue(ANIM_BLINK);
                    case ThanosStatePacket.ACTION_ATTACK -> state.setAndContinue(ANIM_ATTACK);
                    default -> state.setAndContinue(ANIM_IDLE);
                };
            }

            if (p.swinging && p.swingTime < 8) {
                currentAction = ThanosStatePacket.ACTION_ATTACK;
                return state.setAndContinue(ANIM_ATTACK);
            }

            currentAction = ThanosStatePacket.ACTION_NONE;

            boolean airborne = !p.onGround() && !p.isInWater() && !p.getAbilities().flying;
            if (airborne && !wasAirborne) {
                state.getController().forceAnimationReset();
            }
            wasAirborne = airborne;

            if (airborne) {
                return state.setAndContinue(ANIM_JUMP);
            }
            if (isMovingHoriz(p)) {
                return p.isSprinting() ? state.setAndContinue(ANIM_RUN) : state.setAndContinue(ANIM_WALK);
            }
            return state.setAndContinue(ANIM_IDLE);
        });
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
