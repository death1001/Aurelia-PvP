package pvp.spiderman.entity.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import pvp.spiderman.entity.SpiderManEntity;

/**
 * 战斗策略：肚子撞人。锁定目标后短暂蓄力，然后朝目标猛冲，命中的瞬间播放拍肚子动作并击退。
 * 冷却较长，作为近战之外的“滑稽重击”。
 */
public class BellyBashGoal extends Goal {
    private final SpiderManEntity mob;
    private final double speed = 1.6;
    private LivingEntity target;
    private int phase = 0;      // 0=蓄力 1=冲锋
    private int timer;
    private int cooldown = 0;

    public BellyBashGoal(SpiderManEntity mob) {
        this.mob = mob;
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) cooldown--;
        if (mob.isPlayerControlled() || cooldown > 0) return false;
        target = mob.getTarget();
        if (target == null) return false;
        double d = mob.distanceTo(target);
        return d > 2.5 && d < 10.0;
    }

    @Override
    public boolean canContinueToUse() {
        return phase == 1 && timer > 0 && target != null && target.isAlive()
                && mob.distanceTo(target) < 14.0;
    }

    @Override
    public void start() {
        phase = 0;
        timer = 12;  // 蓄力 0.6 秒
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        mob.emote("angry");
    }

    @Override
    public void tick() {
        if (target == null) return;
        if (phase == 0) {
            if (--timer <= 0) {
                phase = 1;
                timer = 40;
            }
            mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        } else {
            // 冲锋：朝目标方向给一个持续的前冲速度
            Vec3 dir = target.position().subtract(mob.position()).normalize();
            Vec3 v = mob.getDeltaMovement();
            mob.setDeltaMovement(dir.x * speed, v.y, dir.z * speed);
            mob.getLookControl().setLookAt(target, 30.0F, 30.0F);

            if (mob.distanceTo(target) < 1.8) {
                target.hurt(target.damageSources().mobAttack(mob), 9.0F);
                target.setDeltaMovement(dir.x * 1.5, 0.5, dir.z * 1.5);
                mob.emote("taunt");
                finish();
            }
            if (--timer <= 0) finish();
        }
    }

    private void finish() {
        cooldown = 100 + mob.getRandom().nextInt(80);
        phase = 0;
        timer = 0;
        target = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
