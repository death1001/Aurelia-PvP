package pvp.captainamerica.entity.goal;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import pvp.captainamerica.AllyCheck;
import pvp.captainamerica.entity.CaptainAmericaEntity;

import java.util.EnumSet;

/**
 * 狗的护主逻辑（原版 Wolf 的 OwnerHurtTargetGoal + OwnerHurtByTargetGoal 合并版）：
 *  - 主人攻击了某个生物 → 钢铁侠立刻把那个生物当作目标，跟主人一起打；
 *  - 某个生物攻击了主人 → 钢铁侠把攻击者当作目标，保护主人；
 *  - 主人切换目标时，钢铁侠也跟着切换；
 *  - 只对已招募（tamed）且非影子实体的钢铁侠生效；主人潜行（让狗坐下待命）时不出击。
 * 未招募的野生钢铁侠不会主动攻击任何生物，只有自己被打时由 HurtByTargetGoal 反击。
 */
public class OwnerAssistTargetGoal extends Goal {

    /** 只响应主人最近 5 秒内攻击 / 受击的目标，避免战斗结束后还追着旧目标跑。 */
    private static final int RECENT_TICKS = 5 * 20;
    private static final double MAX_ACQUIRE_DIST_SQ = 32.0D * 32.0D;
    private static final double MAX_CHASE_DIST_SQ = 40.0D * 40.0D;

    private final CaptainAmericaEntity mob;
    private ServerPlayer owner;
    private LivingEntity target;

    public OwnerAssistTargetGoal(CaptainAmericaEntity mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!mob.isTamed() || mob.isPlayerControlled() || mob.isFleeing()) return false;
        if (!(mob.getOwnerLiving() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) return false;
        // 主人潜行 = 让狗原地待命，跟随 AI 同样停住，这里也不主动开打
        if (p.isCrouching()) return false;
        LivingEntity found = pickTarget(p);
        if (found == null) return false;
        this.owner = p;
        this.target = found;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!mob.isTamed() || mob.isPlayerControlled() || mob.isFleeing()) return false;
        if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.isCrouching()) return false;
        LivingEntity cur = mob.getTarget();
        if (cur == null || !cur.isAlive()) return false;
        if (mob.distanceToSqr(cur) > MAX_CHASE_DIST_SQ) return false;
        return !AllyCheck.isFriendly(owner, cur) && mob.canAttack(cur);
    }

    @Override
    public void start() {
        mob.setTarget(target);
    }

    @Override
    public void tick() {
        // 主人换了攻击对象时同步切换，保证"主人打谁它打谁"
        if (owner == null) return;
        LivingEntity desired = pickTarget(owner);
        if (desired != null && desired != mob.getTarget()) {
            target = desired;
            mob.setTarget(desired);
        }
    }

    @Override
    public void stop() {
        if (mob.getTarget() == target) {
            mob.setTarget(null);
        }
        target = null;
        owner = null;
    }

    /** 优先选主人正在攻击的目标，其次选正在攻击主人的目标；都必须是最近 5 秒内发生且可攻击。 */
    private LivingEntity pickTarget(ServerPlayer p) {
        int now = p.tickCount;
        LivingEntity attacked = p.getLastHurtMob();
        if (attacked != null && now - p.getLastHurtMobTimestamp() <= RECENT_TICKS && isValidTarget(p, attacked)) {
            return attacked;
        }
        LivingEntity attacker = p.getLastHurtByMob();
        if (attacker != null && now - p.getLastHurtByMobTimestamp() <= RECENT_TICKS && isValidTarget(p, attacker)) {
            return attacker;
        }
        return null;
    }

    private boolean isValidTarget(ServerPlayer p, LivingEntity candidate) {
        if (candidate == null || candidate == mob || candidate == p || !candidate.isAlive()) return false;
        if (candidate.isSpectator()) return false;
        if (mob.distanceToSqr(candidate) > MAX_ACQUIRE_DIST_SQ) return false;
        if (AllyCheck.isFriendly(p, candidate)) return false;
        return mob.canAttack(candidate);
    }
}
