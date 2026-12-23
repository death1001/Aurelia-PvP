package pvp.captainamerica.entity.goal;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import pvp.captainamerica.entity.CaptainAmericaEntity;

/**
 * 低血逃跑：血量低于 20% 时，钢铁侠脱离玩家（取消跟随/归属），并远离玩家逃窜。
 * 逃跑状态由 CaptainAmericaEntity 的 DATA_FLEEING 控制，逃跑中不再响应招募跟随。
 */
public class FleeOwnerGoal extends Goal {
    private final CaptainAmericaEntity mob;
    private Player fleeFrom;
    private int timer;

    public FleeOwnerGoal(CaptainAmericaEntity mob) {
        this.mob = mob;
    }

    @Override
    public boolean canUse() {
        if (!mob.isFleeing() || mob.isPlayerControlled()) return false;
        this.fleeFrom = mob.getOwnerLiving() instanceof Player p ? p : null;
        return fleeFrom != null && fleeFrom.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return mob.isFleeing() && fleeFrom != null && fleeFrom.isAlive() && timer > 0;
    }

    @Override
    public void start() {
        this.timer = 200; // 逃跑持续约 10 秒
        mob.emote("confused");
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (fleeFrom == null) return;
        timer--;
        // 远离玩家的水平方向
        double dx = mob.getX() - fleeFrom.getX();
        double dz = mob.getZ() - fleeFrom.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len > 0.0001) {
            dx /= len;
            dz /= len;
            var v = mob.getDeltaMovement();
            mob.setDeltaMovement(dx * 0.45D, v.y, dz * 0.45D);
            mob.getLookControl().setLookAt(fleeFrom, 10.0F, mob.getMaxHeadXRot());
        }
    }

    @Override
    public void stop() {
        this.fleeFrom = null;
        // 逃跑结束后清除逃跑标记，避免 timer 归零后立刻重新触发无限逃跑，并允许重新招募
        mob.setFleeing(false);
        this.timer = 0;
    }
}
