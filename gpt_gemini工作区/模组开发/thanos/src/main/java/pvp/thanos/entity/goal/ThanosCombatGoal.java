package pvp.thanos.entity.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import pvp.thanos.entity.ThanosEntity;

import java.util.EnumSet;

/**
 * 灭霸 Boss / 召唤物战斗 AI：
 *  - 锁敌追击：run 状态（walk 的 1.6 倍速），超 48 格或目标死亡脱离
 *  - 近战攻击：3.5 格距离、1.2s（24 tick）间隔、基础 12 伤 + 轻微击退
 *  - 六宝石射线：目标 4~20 格且 8s CD 就绪时 25% 概率触发，穿透最多 3 目标各 8 伤
 *  - 闪现：血量 < 40% 或距目标 > 10 格且 5s CD 就绪时，朝目标方向固定 10 格（最多 5 次回退）
 *  - 力量宝石增伤：10s CD，下一击前 0.5s（10 tick）紫光蓄力，下一击（近战/射线同享）伤害 ×150%
 */
public final class ThanosCombatGoal extends Goal {
    private static final double CHASE_SPEED = 1.6D;
    private static final double MELEE_RANGE = 3.5D;
    private static final int MELEE_INTERVAL = 24;   // 1.2s
    private static final int ATTACK_DURATION = 10;
    private static final int ATTACK_HIT_TICK = 4;

    private static final int BEAM_DURATION = 16;
    private static final int BEAM_FIRE_TICK = 6;
    private static final int BEAM_COOLDOWN = 160;   // 8s

    private static final int BLINK_COOLDOWN = 100;  // 5s
    private static final int POWER_COOLDOWN = 200;  // 10s
    private static final int POWER_WINDUP = 10;     // 0.5s 蓄力姿态

    private final ThanosEntity thanos;
    private int attackCooldown = 0;
    private int beamCooldown = 80;
    private int blinkCooldown = 40;
    private int powerCooldown = 80;
    private int powerWindupTimer = 0;
    private int repathTimer = 0;
    private int beamCheckTimer = 0;

    private int activeSkill = ThanosEntity.ACT_NONE;
    private int skillElapsed = 0;
    private boolean skillTriggered = false;

    public ThanosCombatGoal(ThanosEntity thanos) {
        this.thanos = thanos;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (thanos.isDyingSnap() || thanos.isOrderedToSit()) return false;
        LivingEntity target = thanos.getTarget();
        return target != null && target.isAlive() && thanos.canAttack(target)
                && thanos.distanceToSqr(target) <= 32.0D * 32.0D;
    }

    @Override
    public boolean canContinueToUse() {
        if (thanos.isDyingSnap() || thanos.isOrderedToSit()) return false;
        if (activeSkill != ThanosEntity.ACT_NONE) return true;
        LivingEntity target = thanos.getTarget();
        return target != null && target.isAlive() && thanos.canAttack(target)
                && thanos.distanceToSqr(target) <= 48.0D * 48.0D;
    }

    @Override
    public void start() {
        thanos.setRunningMode(true);
        repathTimer = 0;
    }

    @Override
    public void stop() {
        activeSkill = ThanosEntity.ACT_NONE;
        skillElapsed = 0;
        skillTriggered = false;
        powerWindupTimer = 0;
        thanos.setRunningMode(false);
        thanos.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (attackCooldown > 0) attackCooldown--;
        if (beamCooldown > 0) beamCooldown--;
        if (blinkCooldown > 0) blinkCooldown--;
        if (powerCooldown > 0 && !thanos.isPowerCharged()) powerCooldown--;

        LivingEntity target = thanos.getTarget();
        if (target != null && target.isAlive()) {
            thanos.getLookControl().setLookAt(target, 35.0F, 35.0F);
        }

        // 执行中的攻击或射线动作
        if (activeSkill != ThanosEntity.ACT_NONE) {
            skillElapsed++;
            if (activeSkill == ThanosEntity.ACT_BEAM) {
                thanos.getNavigation().stop();
                if (!skillTriggered && skillElapsed >= BEAM_FIRE_TICK) {
                    skillTriggered = true;
                    if (target != null && target.isAlive()) {
                        thanos.executeSixStoneBeam(target);
                    }
                }
                if (skillElapsed >= BEAM_DURATION) {
                    activeSkill = ThanosEntity.ACT_NONE;
                }
            } else if (activeSkill == ThanosEntity.ACT_ATTACK) {
                if (!skillTriggered && skillElapsed >= ATTACK_HIT_TICK) {
                    skillTriggered = true;
                    if (target != null && target.isAlive() && isInMeleeRange(target)) {
                        thanos.executeMeleePunch(target);
                    }
                }
                if (skillElapsed >= ATTACK_DURATION) {
                    activeSkill = ThanosEntity.ACT_NONE;
                }
            }
            return;
        }

        if (target == null || !target.isAlive()) return;

        double dist = thanos.distanceTo(target);
        thanos.setRunningMode(true);

        // 力量宝石增伤：冷却就绪且即将交战时进入 0.5 秒蓄力姿态
        if (powerWindupTimer > 0) {
            powerWindupTimer--;
            thanos.getNavigation().stop();
            return;
        }
        if (powerCooldown <= 0 && !thanos.isPowerCharged() && dist <= 18.0D) {
            thanos.setPowerCharged(true);
            powerCooldown = POWER_COOLDOWN;
            powerWindupTimer = POWER_WINDUP;
            thanos.getNavigation().stop();
            return;
        }

        // 闪现：血量低于 40% 或距离超过 10 格且 5 秒冷却就绪
        boolean lowHp = thanos.getHealth() < thanos.getMaxHealth() * 0.40F;
        if (blinkCooldown <= 0 && (lowHp || dist > 10.0D)) {
            if (thanos.executeBlinkToward(target)) {
                blinkCooldown = BLINK_COOLDOWN;
                repathTimer = 2;
                return;
            }
            blinkCooldown = 20; // 找落点失败短暂退避防每 tick 重试
        }

        // 追击寻路
        if (--repathTimer <= 0) {
            repathTimer = 4 + thanos.getRandom().nextInt(4);
            thanos.getNavigation().moveTo(target, CHASE_SPEED);
        }

        // 六宝石射线：目标 4~20 格且 8 秒冷却就绪时，25% 概率触发
        if (beamCooldown <= 0 && dist >= 4.0D && dist <= 20.0D && thanos.hasLineOfSight(target)) {
            if (--beamCheckTimer <= 0) {
                beamCheckTimer = 10; // 每 0.5 秒检定一次 25% 触发概率
                if (thanos.getRandom().nextFloat() < 0.25F) {
                    beginSkill(ThanosEntity.ACT_BEAM, BEAM_DURATION);
                    beamCooldown = BEAM_COOLDOWN;
                    return;
                }
            }
        }

        // 近战挥拳：3.5 格距离，1.2 秒间隔
        if (attackCooldown <= 0 && isInMeleeRange(target)) {
            beginSkill(ThanosEntity.ACT_ATTACK, ATTACK_DURATION);
            attackCooldown = MELEE_INTERVAL;
        }
    }

    private void beginSkill(int action, int durationTicks) {
        activeSkill = action;
        skillElapsed = 0;
        skillTriggered = false;
        thanos.startAction(action, durationTicks);
    }

    private boolean isInMeleeRange(LivingEntity target) {
        double edgeDist = thanos.distanceTo(target) - (thanos.getBbWidth() + target.getBbWidth()) * 0.35D;
        return edgeDist <= MELEE_RANGE;
    }
}
