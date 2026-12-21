package pvp.banquet67.domain;

/**
 * 纯 Java 规则与数值常量（无 Minecraft 运行时依赖，供服务端逻辑与 RuleChecks 共用）。
 */
public final class BanquetRules {
    public static final double DEFAULT_RADIUS = 24.0D;
    public static final double MIN_Y_OFFSET = -4.0D;
    public static final double MAX_Y_OFFSET = 12.0D;
    public static final int DURATION_TICKS = 28 * 20;           // 28 秒
    public static final int FINISHER_DURATION_TICKS = 3 * 20;   // 3 秒终结演出
    public static final double FUSION_RANGE = 16.0D;            // 同队双人共振最大距离
    public static final int INVITATION_COOLDOWN_TICKS = 90 * 20;// 邀请函冷却 90 秒

    public static final float CORE_MAX_HP = 80.0F;
    public static final double SHELL_BREAK_DIST = 2.0D;         // 北极贝命中核心判定半径
    public static final int SHELL_SPAWN_DELAY_TICKS = 6 * 20;   // 开域第 6 秒刷北极贝

    public static final int HUNGER_TICK_INTERVAL = 20;          // 每秒扣 1 点饥饿
    public static final int TORMENT_FOOD_THRESHOLD = 6;         // 饥饿 < 6 触发折磨
    public static final float TORMENT_DAMAGE = 2.0F;            // 每秒 1 颗心

    public static final int CLONE_SPAWN_INTERVAL = 40;          // 每 2 秒尝试刷分身
    public static final int CLONE_MAX_ACTIVE = 4;               // 常规上限 4 个
    public static final int CLONE_LIFETIME_TICKS = 5 * 20;      // 存活 5 秒
    public static final int FINISHER_CLONE_COUNT = 6;           // 必杀冲锋分身数
    public static final int FINISHER_SAUSAGE_COUNT = 16;        // 必杀高空红肠数

    public static final float MILK_DAMAGE = 1.0F;
    public static final float SAUSAGE_DAMAGE = 3.0F;
    public static final int PROJECTILE_SLOW_TICKS = 3 * 20;

    public static final float FINISHER_FULL_DAMAGE = 12.0F;
    public static final float FINISHER_FINISHED_MULTIPLIER = 0.30F;

    public static final int TOTAL_TICKS = DURATION_TICKS + FINISHER_DURATION_TICKS;
    public static final int VIEW_DISTANCE = 128;

    public enum Phase { OPENING, WELCOME, FEAST, LAST_CALL, FINISHER, CLOSED }

    public static int coreStage(float hp) {
        return hp > 60 ? 0 : hp > 40 ? 1 : hp > 20 ? 2 : 3;
    }

    public static Phase phaseAt(long age) {
        if (age < 40) return Phase.OPENING;
        if (age < SHELL_SPAWN_DELAY_TICKS) return Phase.WELCOME;
        if (age < DURATION_TICKS - 60) return Phase.FEAST;
        if (age < DURATION_TICKS) return Phase.LAST_CALL;
        return age < TOTAL_TICKS ? Phase.FINISHER : Phase.CLOSED;
    }

    public static int team(java.util.Set<String> tags) {
        for (int i = 1; i <= 4; i++) if (tags.contains("al_t" + i)) return i;
        return 0;
    }

    public static boolean allies(int a, int b, java.util.function.BooleanSupplier fallback) {
        if (a != 0 || b != 0) return a != 0 && a == b;
        return fallback.getAsBoolean();
    }

    public static boolean matches(java.util.UUID domain, java.util.UUID item) {
        return domain != null && domain.equals(item);
    }

    private BanquetRules() {}

    /** 是否满足圆柱体领域范围判定（含垂直高度限制，防立体地图穿楼）。 */
    public static boolean isInsideDomain(double cx, double cy, double cz, double radius,
                                         double tx, double ty, double tz) {
        double dx = tx - cx;
        double dz = tz - cz;
        if (dx * dx + dz * dz > radius * radius) return false;
        double dy = ty - cy;
        return dy >= MIN_Y_OFFSET && dy <= MAX_Y_OFFSET;
    }

    /** 同队双人 C 技能是否满足共振融合条件。 */
    public static boolean canFuse(boolean sameTeam, boolean partnerDomainActive,
                                  boolean partnerOtherRoleTransformed, double dist) {
        return sameTeam && partnerDomainActive && partnerOtherRoleTransformed && dist <= FUSION_RANGE;
    }

    /** 计算合体必杀伤害：吃完拌面减免 70%（仅承受 30%）。 */
    public static float computeFinisherDamage(boolean banquetFinished) {
        return scaleDamage(FINISHER_FULL_DAMAGE, true, banquetFinished);
    }

    public static float scaleDamage(float base, boolean finale, boolean fed) {
        return finale && fed ? base * FINISHER_FINISHED_MULTIPLIER : base;
    }

    public static boolean hungerDue(long elapsed) {
        return elapsed > 0 && elapsed <= DURATION_TICKS && elapsed % HUNGER_TICK_INTERVAL == 0;
    }

    public static boolean restrictMaster(long elapsed, boolean fed) {
        return fed && elapsed < DURATION_TICKS;
    }

    /** 饥饿值低于阈值且未吃面时激活折磨状态。 */
    public static boolean shouldActivateTorment(boolean inField, boolean banquetFinished, int foodLevel) {
        return inField && !banquetFinished && foodLevel < TORMENT_FOOD_THRESHOLD;
    }

    /** 竞技反制规则：任一联合施法者阵亡/离线/切维度即触发溃散。 */
    public static boolean shouldCollapseOnCasterLoss(boolean isCasterOfDomain) {
        return isCasterOfDomain;
    }

    /** 计算未吃面目标的水平向心拉扯系数（靠近边界显著增强）。 */
    public static double computePullStrength(double horizontalDist, double radius, boolean banquetFinished) {
        if (banquetFinished) return 0.0D;
        if (horizontalDist <= 4.0D) return horizontalDist * .015D;
        if (horizontalDist >= radius - 2.5D) return 0.36D;
        double ratio = Math.min(1.0D, (horizontalDist - 4.0D) / Math.max(1.0D, radius - 6.5D));
        return 0.06D + ratio * 0.14D;
    }

    /** 计算客户端边缘暗角强度 [0, 1]。 */
    public static float computeEdgeProximity(double horizontalDist, double radius) {
        if (radius <= 0.0D) return 0.0F;
        return (float) Math.max(0.0D, Math.min(1.0D, horizontalDist / radius));
    }
}
