package pvp.captainamerica.entity.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import pvp.captainamerica.entity.CaptainAmericaEntity;

import java.util.EnumSet;

/**
 * 像游戏里的狗一样跟随主人：
 *  - 跟随已绑定的玩家，走寻路（绕开障碍）
 *  - 距离过远会传送到主人身边（和狗一致）
 *  - 主人坐下(潜行)时原地待命
 */
public class FollowOwnerGoal extends Goal {
    private final CaptainAmericaEntity mob;
    private final double speed;
    private final float startDistanceSq;
    private final float teleportDistanceSq;
    private LivingEntity owner;
    private Path path;
    private int timeToRecalc;
    private int teleportTimer;

    public FollowOwnerGoal(CaptainAmericaEntity mob, double speed, float startDistance, float teleportDistance) {
        this.mob = mob;
        this.speed = speed;
        this.startDistanceSq = startDistance * startDistance;
        this.teleportDistanceSq = teleportDistance * teleportDistance;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.isPlayerControlled() || !mob.isTamed()) return false;
        LivingEntity o = mob.getOwnerLiving();
        if (o == null || !o.isAlive()) return false;
        double d = mob.distanceToSqr(o);
        if (d < startDistanceSq) return false;
        this.owner = o;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (mob.isPlayerControlled() || !mob.isTamed() || owner == null || !owner.isAlive()) return false;
        if (mob.distanceToSqr(owner) < startDistanceSq * 0.6F) return false;
        return true;
    }

    @Override
    public void start() {
        this.timeToRecalc = 0;
        this.teleportTimer = 0;
    }

    @Override
    public void stop() {
        this.owner = null;
        this.path = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (owner == null) return;
        // 主人潜行（相当于狗坐下）时原地待命
        if (owner instanceof Player p && p.isCrouching()) {
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(owner, 10.0F, mob.getMaxHeadXRot());
            return;
        }

        double dist = mob.distanceToSqr(owner);
        mob.getLookControl().setLookAt(owner, 10.0F, mob.getMaxHeadXRot());

        // 距离过远：像狗一样瞬移到主人身边
        if (dist > teleportDistanceSq) {
            if (--teleportTimer <= 0) {
                teleportTimer = 20;
                teleportToOwner();
            }
            return;
        }
        teleportTimer = 0;

        if (--timeToRecalc <= 0) {
            timeToRecalc = 10;
            this.path = mob.getNavigation().createPath(owner, 0);
            if (this.path != null) {
                mob.getNavigation().moveTo(this.path, speed);
            }
        }
    }

    private void teleportToOwner() {
        if (owner == null) return;
        for (int i = 0; i < 10; i++) {
            int ox = net.minecraft.util.Mth.floor(owner.getX() + mob.getRandom().nextInt(3) - 1);
            int oy = net.minecraft.util.Mth.floor(owner.getY() + 1);
            int oz = net.minecraft.util.Mth.floor(owner.getZ() + mob.getRandom().nextInt(3) - 1);
            if (mob.level().getBlockState(new net.minecraft.core.BlockPos(ox, oy - 1, oz))
                    .isSolid() && !mob.level().getBlockState(new net.minecraft.core.BlockPos(ox, oy, oz))
                    .isSolid()) {
                mob.setPos(ox + 0.5, oy, oz + 0.5);
                mob.getNavigation().stop();
                return;
            }
        }
        mob.setPos(owner.getX(), owner.getY(), owner.getZ());
    }
}
