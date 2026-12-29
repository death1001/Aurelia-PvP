package pvp.saiyan;

/**
 * 纯函数规则与数值结算工具（无 Minecraft 运行时依赖，供离线 RuleChecks 单测直接验证）：
 *  - 怒气半点整数存储（0..200 对应 0..100%，规避 1.5 / 0.5 浮点累计误差）
 *  - 形态与增幅倍率封顶（总伤倍率上限 1.8，专属减伤上限 35%）
 *  - 聚合技能单目标总伤上限裁剪
 *  - 瞬间移动正后方坐标推导
 */
public final class SaiyanMath {
    public static final int RAGE_MAX_HALF = 200;
    public static final int RAGE_HIT_CAP_HALF = 40;     // 单次受击/命中最高 +20 怒气（40 半点）
    public static final int RAGE_KILL_BONUS_HALF = 30;  // 击杀有效目标 +15 怒气（30 半点）
    public static final int RAGE_DECAY_DELAY_TICKS = 1200; // 60 秒脱战开始衰减
    public static final int RAGE_DECAY_PER_SEC_HALF = 1;   // 每秒降 0.5 怒气（1 半点）

    private SaiyanMath() {}

    /** Compress only the lead-in, rounding up to a whole server tick. */
    public static int windup(int oldTicks) {
        return oldTicks <= 0 ? 0 : (oldTicks / 2) + (oldTicks & 1);
    }

    /** One change at the outgoing Saiyan damage boundary, after per-target caps / form buffs. */
    public static float outgoing(float balancedDamage) { return balancedDamage * 2.0F; }

    /** 受击实际扣血 -> 半点怒气增量（每 1 伤 +2 怒气 = 4 半点，单次上限 20 怒气 = 40 半点）。 */
    public static int rageGainFromDamageTaken(double actualDamage) {
        if (actualDamage <= 0.0D || !Double.isFinite(actualDamage)) return 0;
        int half = (int) Math.round(actualDamage * 4.0D);
        return Math.min(RAGE_HIT_CAP_HALF, Math.max(0, half));
    }

    /** 有效造成伤害 -> 半点怒气增量（每 1 伤 +1.5 怒气 = 3 半点，单次上限 20 怒气 = 40 半点）。 */
    public static int rageGainFromDamageDealt(double actualDamage) {
        if (actualDamage <= 0.0D || !Double.isFinite(actualDamage)) return 0;
        int half = (int) Math.round(actualDamage * 3.0D);
        return Math.min(RAGE_HIT_CAP_HALF, Math.max(0, half));
    }

    public static int clampRageHalf(int rageHalf) {
        return Math.max(0, Math.min(RAGE_MAX_HALF, rageHalf));
    }

    /** 半点怒气转显示百分比整数（0..100）。 */
    public static int rageDisplayPercent(int rageHalf) {
        return clampRageHalf(rageHalf) / 2;
    }

    /** 计算最终总伤害倍率（形态倍率 × 增益倍率，封顶 maxCap 默认 1.8）。 */
    public static double computeTotalDamageMult(SaiyanForm form, double boostMult, double maxCap) {
        double base = form == null ? 1.0D : form.defaultDamageMult;
        double raw = base * Math.max(1.0D, boostMult);
        return Math.min(maxCap, Math.max(1.0D, raw));
    }

    /** 计算最终专属减伤比例（形态减伤 + 界王拳减伤，封顶 maxCap 默认 0.35）。 */
    public static double computeDamageReduction(SaiyanForm form, double extraDr, double maxCap) {
        double base = form == null ? 0.0D : form.defaultDamageReduction;
        return Math.min(maxCap, Math.max(0.0D, base + Math.max(0.0D, extraDr)));
    }

    /** 单目标累计原始伤害上限裁剪：返回本次允许追加的原始伤害。 */
    public static double clampRawAccumulatedDamage(double alreadyDealtRaw, double incomingRaw, double rawCap) {
        if (incomingRaw <= 0.0D || rawCap <= 0.0D) return 0.0D;
        double rem = rawCap - Math.max(0.0D, alreadyDealtRaw);
        if (rem <= 0.0D) return 0.0D;
        return Math.min(incomingRaw, rem);
    }

    /** 范围衰减伤害（中心 centerDmg 到半径 radius 处线性衰减到 edgeDmg）。 */
    public static double radialFalloffDamage(double dist, double radius, double centerDmg, double edgeDmg) {
        if (radius <= 0.0D || dist > radius) return 0.0D;
        double t = Math.max(0.0D, Math.min(1.0D, dist / radius));
        return centerDmg + (edgeDmg - centerDmg) * t;
    }

    /** 根据目标水平朝向 yawDeg，计算其正后方 offset 格处的水平位移 (dx, dz)。 */
    public static double[] behindOffsetXZ(float targetYawDeg, double offset) {
        double rad = Math.toRadians(targetYawDeg);
        // Minecraft 水平前向向量为 (-sin(yaw), cos(yaw))，故正后方为 (+sin(yaw), -cos(yaw))
        double dx = Math.sin(rad) * offset;
        double dz = -Math.cos(rad) * offset;
        return new double[] { dx, dz };
    }

    /** 面向目标点的水平偏航角 yawDeg（MC 实体朝向约定）。 */
    public static float yawFacing(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        return (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
    }
}
