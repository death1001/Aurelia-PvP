package pvp.thanos.entity.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import pvp.thanos.entity.ThanosEntity;

import java.util.EnumSet;
import java.util.List;

/** 驯服灭霸护主目标选择：优先打击伤害主人、被主人攻击或正锁定主人的敌对生物（32 格内）。 */
public final class ThanosOwnerAssistTargetGoal extends TargetGoal {
    private final ThanosEntity thanos;
    private LivingEntity chosen;
    private int lastOwnerHurtTs;
    private int lastOwnerAtkTs;

    public ThanosOwnerAssistTargetGoal(ThanosEntity thanos) {
        super(thanos, false);
        this.thanos = thanos;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!thanos.isTamed() || thanos.isOrderedToSit() || thanos.isDyingSnap()) return false;
        LivingEntity owner = thanos.getOwnerLiving();
        if (owner == null || !owner.isAlive()) return false;

        LivingEntity hurtBy = owner.getLastHurtByMob();
        if (hurtBy != null && hurtBy.isAlive() && owner.getLastHurtByMobTimestamp() != lastOwnerHurtTs
                && thanos.canAttack(hurtBy) && thanos.distanceToSqr(hurtBy) <= 32.0D * 32.0D) {
            chosen = hurtBy;
            lastOwnerHurtTs = owner.getLastHurtByMobTimestamp();
            return true;
        }

        LivingEntity attacked = owner.getLastHurtMob();
        if (attacked != null && attacked.isAlive() && owner.getLastHurtMobTimestamp() != lastOwnerAtkTs
                && thanos.canAttack(attacked) && thanos.distanceToSqr(attacked) <= 32.0D * 32.0D) {
            chosen = attacked;
            lastOwnerAtkTs = owner.getLastHurtMobTimestamp();
            return true;
        }

        // 主动攻击 24 格内正在以主人为目标的敌对生物
        List<Mob> hostiles = thanos.level().getEntitiesOfClass(Mob.class,
                owner.getBoundingBox().inflate(24.0D, 8.0D, 24.0D),
                m -> m != thanos && m.isAlive() && m.getTarget() == owner && thanos.canAttack(m));
        if (!hostiles.isEmpty()) {
            chosen = hostiles.get(0);
            return true;
        }
        return false;
    }

    @Override
    public void start() {
        this.mob.setTarget(chosen);
        super.start();
    }
}
