package pvp.hulk.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;
import pvp.hulk.network.HulkStatePacket;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 玩家变身浩克后的 GeckoLib 骨骼状态机代理：
 *  - 站立 → idle
 *  - 行走 → walk
 *  - 冲刺奔跑 → run
 *  - 跳跃 / 裂地飞跃 → jump
 *  - 基础攻击 → attack
 *  - 粉碎重拳 → smash（并使 移动 / 普攻分别加速 15% / 25%）
 *  - 伽马咆哮 → roar（展开 3D 声波环骨骼）
 */
public final class HulkPlayerAnimatable implements GeoAnimatable {

    private static final RawAnimation ANIM_IDLE   = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_WALK   = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ANIM_RUN    = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation ANIM_JUMP   = RawAnimation.begin().thenPlay("jump");
    private static final RawAnimation ANIM_ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation ANIM_SMASH  = RawAnimation.begin().thenPlay("smash");
    private static final RawAnimation ANIM_ROAR   = RawAnimation.begin().thenPlay("roar");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private AbstractClientPlayer boundPlayer;
    private ClientHulkState.Entry boundState;
    private float partialTick;
    private int lastActionSeq = -1;
    private boolean wasAirborne = false;
    private int currentEffectiveAction = HulkStatePacket.ACTION_NONE;

    public void bind(AbstractClientPlayer player, ClientHulkState.Entry state, float partialTick) {
        this.boundPlayer = player;
        this.boundState = state;
        this.partialTick = partialTick;
    }

    public AbstractClientPlayer getBoundPlayer() {
        return boundPlayer;
    }

    public float getPartialTick() {
        return partialTick;
    }

    public boolean isPlayingRoar() {
        return currentEffectiveAction == HulkStatePacket.ACTION_ROAR;
    }

    public boolean isPlayingExclusiveSkill() {
        return currentEffectiveAction == HulkStatePacket.ACTION_ROAR
                || currentEffectiveAction == HulkStatePacket.ACTION_SMASH;
    }

    public boolean isEnragedNow() {
        if (boundPlayer == null || boundState == null) return false;
        return boundState.isEnraged(boundPlayer.level().getGameTime());
    }

    private boolean isMovingHoriz(AbstractClientPlayer p) {
        double dx = p.getX() - p.xo;
        double dz = p.getZ() - p.zo;
        Vec3 v = p.getDeltaMovement();
        return (dx * dx + dz * dz > 0.0005D) || (v.x * v.x + v.z * v.z > 0.0012D);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        AnimationController<HulkPlayerAnimatable> controller = new AnimationController<>(this, "main", 3, state -> {
            AbstractClientPlayer p = boundPlayer;
            ClientHulkState.Entry s = boundState;
            if (p == null || s == null) {
                currentEffectiveAction = HulkStatePacket.ACTION_NONE;
                return state.setAndContinue(ANIM_IDLE);
            }

            long now = p.level().getGameTime();
            boolean hasForced = s.action != HulkStatePacket.ACTION_NONE && now < s.actionEndTick;
            if (hasForced && s.actionSeq != lastActionSeq) {
                lastActionSeq = s.actionSeq;
                state.getController().forceAnimationReset();
            }

            if (hasForced) {
                currentEffectiveAction = s.action;
                return switch (s.action) {
                    case HulkStatePacket.ACTION_ROAR       -> state.setAndContinue(ANIM_ROAR);
                    case HulkStatePacket.ACTION_SMASH      -> state.setAndContinue(ANIM_SMASH);
                    case HulkStatePacket.ACTION_SUPER_JUMP -> state.setAndContinue(ANIM_JUMP);
                    case 24 -> state.setAndContinue(ANIM_SMASH);
                    case 21,22,23,HulkStatePacket.ACTION_ATTACK -> state.setAndContinue(ANIM_ATTACK);
                    default -> state.setAndContinue(ANIM_IDLE);
                };
            }

            // 兜底：若远程或本地玩家正在挥拳，立即响应 attack
            if (p.swinging && p.swingTime < 10) {
                currentEffectiveAction = HulkStatePacket.ACTION_ATTACK;
                return state.setAndContinue(ANIM_ATTACK);
            }

            currentEffectiveAction = HulkStatePacket.ACTION_NONE;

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

        // 粉碎重拳 Buff：移动 / 普攻分别加速 15% / 25%
        controller.setAnimationSpeedHandler(anim -> {
            if (!anim.isEnragedNow()) return 1.0D;
            int act = anim.currentEffectiveAction;
            return (act == HulkStatePacket.ACTION_ATTACK || act>=21 && act<=23) ? 1.25D : act == HulkStatePacket.ACTION_NONE ? 1.15D : 1.0D;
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
