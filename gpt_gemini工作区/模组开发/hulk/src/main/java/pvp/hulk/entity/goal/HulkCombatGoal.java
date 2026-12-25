package pvp.hulk.entity.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import pvp.hulk.entity.HulkEntity;

import java.util.EnumSet;

/**
 * 野生成体浩克战斗 AI：
 *  - 锁敌后高速奔跑（run）逼近敌人
 *  - 接触目标优先普攻（attack），打击帧精准结算
 *  - 战斗过程中按概率 + 独立冷却触发 smash（重击狂暴增益）与 roar（范围高伤 + 强力击飞数十格）
 */
public final class HulkCombatGoal extends Goal {
    private static final double CHASE_SPEED = 1.55D;
    private static final int SMASH_DURATION = 30; // 1.52s
    private static final int SMASH_HIT_TICK = 14;
    private static final int ROAR_DURATION  = 43; // 2.16s
    private static final int ROAR_HIT_TICK  = 12; // 0.60s 对齐 pulse_1 展开瞬间
    private static final int ATTACK_DURATION = 18; // 0.88s
    private static final int ATTACK_HIT_TICK = 7;

    private final HulkEntity hulk;
    private int attackCooldown = 0;
    private int smashCooldown = 100;
    private int roarCooldown = 160;
    private int repathTimer = 0;

    private int activeSkill = HulkEntity.ACT_NONE;
    private int skillElapsed = 0;
    private boolean skillTriggered = false;

    public HulkCombatGoal(HulkEntity hulk) {
        this.hulk = hulk;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = hulk.getTarget();
        return target != null && target.isAlive() && hulk.canAttack(target);
    }

    @Override
    public boolean canContinueToUse() {
        if (activeSkill != HulkEntity.ACT_NONE) return true;
        LivingEntity target = hulk.getTarget();
        return target != null && target.isAlive() && hulk.canAttack(target);
    }

    @Override
    public void start() {
        hulk.setRunningMode(true);
        repathTimer = 0;
    }

    @Override
    public void stop() {
        activeSkill = HulkEntity.ACT_NONE;
        skillElapsed = 0;
        skillTriggered = false;
        hulk.setRunningMode(false);
        hulk.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (attackCooldown > 0) attackCooldown--;
        if (smashCooldown > 0) smashCooldown--;
        if (roarCooldown > 0) roarCooldown--;

        LivingEntity target = hulk.getTarget();
        if (target != null && target.isAlive()) {
            hulk.getLookControl().setLookAt(target, 35.0F, 35.0F);
        }

        // 处理正在执行的动作（普攻 / 重击 / 怒吼）
        if (activeSkill != HulkEntity.ACT_NONE) {
            skillElapsed++;
            if (activeSkill == HulkEntity.ACT_SMASH || activeSkill == HulkEntity.ACT_ROAR) {
                hulk.getNavigation().stop();
            }
            if (activeSkill == HulkEntity.ACT_ATTACK) {
                int hitTick = hulk.isEnraged() ? 5 : ATTACK_HIT_TICK;
                int dur = hulk.isEnraged() ? 12 : ATTACK_DURATION;
                if (!skillTriggered && skillElapsed >= hitTick) {
                    skillTriggered = true;
                    if (target != null && target.isAlive() && isInMeleeRange(target)) {
                        hulk.doHurtTarget(target);
                    }
                }
                if (skillElapsed >= dur) {
                    activeSkill = HulkEntity.ACT_NONE;
                }
            } else if (activeSkill == HulkEntity.ACT_SMASH) {
                if (!skillTriggered && skillElapsed >= SMASH_HIT_TICK) {
                    skillTriggered = true;
                    hulk.executeSmashImpact();
                }
                if (skillElapsed >= SMASH_DURATION) {
                    activeSkill = HulkEntity.ACT_NONE;
                }
            } else if (activeSkill == HulkEntity.ACT_ROAR) {
                if (!skillTriggered && skillElapsed >= ROAR_HIT_TICK) {
                    skillTriggered = true;
                    hulk.executeRoarBurst();
                }
                if (skillElapsed >= ROAR_DURATION) {
                    activeSkill = HulkEntity.ACT_NONE;
                }
            }
            return;
        }

        if (target == null || !target.isAlive()) return;

        double distSq = hulk.distanceToSqr(target);
        hulk.setRunningMode(true);

        if (--repathTimer <= 0) {
            repathTimer = 4 + hulk.getRandom().nextInt(4);
            double speed = hulk.isEnraged() ? CHASE_SPEED * 1.15D : CHASE_SPEED;
            hulk.getNavigation().moveTo(target, speed);
        }

        // 中近距离概率触发 roar（怒吼）
        if (roarCooldown <= 0 && distSq <= 10.0D * 10.0D && hulk.getRandom().nextFloat() < 0.08F) {
            beginSkill(HulkEntity.ACT_ROAR, ROAR_DURATION);
            roarCooldown = 22 * 20;
            return;
        }

        // 接触或近距离概率触发 smash（重击狂暴）
        if (smashCooldown <= 0 && !hulk.isEnraged() && distSq <= 6.5D * 6.5D && hulk.getRandom().nextFloat() < 0.12F) {
            beginSkill(HulkEntity.ACT_SMASH, SMASH_DURATION);
            smashCooldown = 16 * 20;
            return;
        }

        // 贴身优先普攻（attack）
        if (attackCooldown <= 0 && isInMeleeRange(target)) {
            int dur = hulk.isEnraged() ? 12 : ATTACK_DURATION;
            beginSkill(HulkEntity.ACT_ATTACK, dur);
            attackCooldown = hulk.isEnraged() ? 13 : 20;
        }
    }

    private void beginSkill(int action, int durationTicks) {
        activeSkill = action;
        skillElapsed = 0;
        skillTriggered = false;
        hulk.startAction(action, durationTicks);
    }

    private boolean isInMeleeRange(LivingEntity target) {
        double reach = hulk.getBbWidth() * 1.6D + target.getBbWidth() + 1.2D;
        return hulk.distanceToSqr(target) <= reach * reach;
    }
}
