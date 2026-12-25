package pvp.thanos.entity.goal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import pvp.thanos.entity.ThanosEntity;

import java.util.EnumSet;

/** 驯服灭霸跟随主人（跟随半径 20 格，守家/坐下或正在战斗时不抢占）。 */
public final class ThanosFollowOwnerGoal extends Goal {
    private final ThanosEntity thanos;
    private final double speedModifier;
    private final float startDistance;
    private final float maxFollowRadius;
    private LivingEntity owner;
    private int recalcTimer;

    public ThanosFollowOwnerGoal(ThanosEntity thanos, double speedModifier, float startDistance, float maxFollowRadius) {
        this.thanos = thanos;
        this.speedModifier = speedModifier;
        this.startDistance = startDistance;
        this.maxFollowRadius = maxFollowRadius;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!thanos.isTamed() || thanos.isOrderedToSit() || thanos.isDyingSnap()) return false;
        if (thanos.getTarget() != null && thanos.getTarget().isAlive()) return false;
        LivingEntity o = thanos.getOwnerLiving();
        if (o == null || o.isSpectator() || o.level() != thanos.level()) return false;
        double dSq = thanos.distanceToSqr(o);
        if (dSq < startDistance * startDistance) return false;
        this.owner = o;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!thanos.isTamed() || thanos.isOrderedToSit() || thanos.isDyingSnap()) return false;
        if (thanos.getTarget() != null && thanos.getTarget().isAlive()) return false;
        if (owner == null || !owner.isAlive() || owner.isSpectator()) return false;
        return thanos.distanceToSqr(owner) > 3.0D * 3.0D;
    }

    @Override
    public void start() {
        recalcTimer = 0;
    }

    @Override
    public void stop() {
        owner = null;
        thanos.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (owner == null) return;
        thanos.getLookControl().setLookAt(owner, 15.0F, thanos.getMaxHeadXRot());
        if (--recalcTimer <= 0) {
            recalcTimer = 10;
            double dSq = thanos.distanceToSqr(owner);
            if (dSq > maxFollowRadius * maxFollowRadius) {
                teleportNearOwner();
            } else {
                thanos.getNavigation().moveTo(owner, speedModifier);
            }
        }
    }

    private void teleportNearOwner() {
        BlockPos base = owner.blockPosition();
        for (int i = 0; i < 10; i++) {
            int dx = thanos.getRandom().nextInt(7) - 3;
            int dz = thanos.getRandom().nextInt(7) - 3;
            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue;
            BlockPos pos = base.offset(dx, 0, dz);
            if (thanos.level().getBlockState(pos.below()).isSolidRender(thanos.level(), pos.below())
                    && thanos.level().isEmptyBlock(pos)
                    && thanos.level().isEmptyBlock(pos.above())
                    && thanos.level().isEmptyBlock(pos.above(2))) {
                thanos.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, thanos.getYRot(), thanos.getXRot());
                thanos.getNavigation().stop();
                return;
            }
        }
    }
}
