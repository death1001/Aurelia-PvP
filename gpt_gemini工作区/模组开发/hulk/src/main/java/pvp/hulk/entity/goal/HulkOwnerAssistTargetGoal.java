package pvp.hulk.entity.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import pvp.hulk.entity.HulkEntity;

import java.util.EnumSet;

/** 已驯服浩克护主逻辑：主人攻击谁就打谁，谁攻击主人就反击谁（经 canAttack/AllyCheck 过滤友方）。 */
public final class HulkOwnerAssistTargetGoal extends TargetGoal {
    private final HulkEntity hulk;
    private LivingEntity pendingTarget;
    private int lastOwnerHurtByTime;
    private int lastOwnerAttackTime;

    public HulkOwnerAssistTargetGoal(HulkEntity hulk) {
        super(hulk, false);
        this.hulk = hulk;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!hulk.isTamed()) return false;
        LivingEntity owner = hulk.getOwnerLiving();
        if (owner == null || !owner.isAlive()) return false;

        int hurtByTime = owner.getLastHurtByMobTimestamp();
        LivingEntity attacker = owner.getLastHurtByMob();
        if (hurtByTime != lastOwnerHurtByTime && attacker != null && hulk.canAttack(attacker)) {
            lastOwnerHurtByTime = hurtByTime;
            pendingTarget = attacker;
            return true;
        }

        int attackTime = owner.getLastHurtMobTimestamp();
        LivingEntity victim = owner.getLastHurtMob();
        if (attackTime != lastOwnerAttackTime && victim != null && hulk.canAttack(victim)) {
            lastOwnerAttackTime = attackTime;
            pendingTarget = victim;
            return true;
        }
        return false;
    }

    @Override
    public void start() {
        hulk.setTarget(pendingTarget);
        super.start();
    }
}
