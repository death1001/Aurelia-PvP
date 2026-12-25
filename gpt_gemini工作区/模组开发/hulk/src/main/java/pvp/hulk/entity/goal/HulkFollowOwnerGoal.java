package pvp.hulk.entity.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import pvp.hulk.entity.HulkEntity;

import java.util.EnumSet;

/** 已驯服浩克跟随主人（距离过远时自动传送回主人身旁）。 */
public final class HulkFollowOwnerGoal extends Goal {
    private final HulkEntity hulk;
    private final double speed;
    private final float stopDist;
    private final float startDist;
    private LivingEntity owner;
    private int recalcTicks;

    public HulkFollowOwnerGoal(HulkEntity hulk, double speed, float stopDist, float startDist) {
        this.hulk = hulk;
        this.speed = speed;
        this.stopDist = stopDist;
        this.startDist = startDist;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!hulk.isTamed() || hulk.getTarget() != null) return false;
        LivingEntity o = hulk.getOwnerLiving();
        if (o == null || o.isSpectator()) return false;
        if (hulk.distanceToSqr(o) < (double) (startDist * startDist)) return false;
        this.owner = o;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!hulk.isTamed() || hulk.getTarget() != null || owner == null || !owner.isAlive()) return false;
        return hulk.distanceToSqr(owner) > (double) (stopDist * stopDist);
    }

    @Override
    public void start() {
        recalcTicks = 0;
    }

    @Override
    public void stop() {
        owner = null;
        hulk.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (owner == null) return;
        hulk.getLookControl().setLookAt(owner, 15.0F, hulk.getMaxHeadXRot());
        if (--recalcTicks <= 0) {
            recalcTicks = 10;
            if (hulk.distanceToSqr(owner) >= 24.0D * 24.0D) {
                hulk.teleportTo(owner.getX() + 1.5D, owner.getY(), owner.getZ() + 1.5D);
                hulk.getNavigation().stop();
            } else {
                hulk.getNavigation().moveTo(owner, speed);
            }
        }
    }
}
