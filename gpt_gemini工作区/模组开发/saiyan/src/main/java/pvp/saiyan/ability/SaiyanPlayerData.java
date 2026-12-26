package pvp.saiyan.ability;

import net.minecraft.world.phys.Vec3;
import pvp.saiyan.SaiyanAction;
import pvp.saiyan.SaiyanForm;
import pvp.saiyan.SaiyanSkillId;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 单个玩家在服务端的权威赛亚人运行时状态。
 */
public final class SaiyanPlayerData {
    public SaiyanForm form = SaiyanForm.NORMAL;
    public SaiyanForm pendingTargetForm = null; // 进阶/初次变身目标形态
    public SaiyanAction action = SaiyanAction.IDLE;
    public String animClip = SaiyanAction.CLIP_IDLE;
    public int fxLayer = SaiyanAction.FX_NONE;

    public int seq = 0;
    public long actionStartTick = 0L;
    public long actionEndTick = 0L;
    public long ascendProtectEndTick = 0L;

    // 怒气（0..200 半点整数）与脱战衰减
    public int rageHalf = 0;
    public long lastCombatTick = 0L;
    public long lastDecayTick = 0L;

    // 装备锁死会话
    public UUID sessionToken = null;
    public int lockedSlot = -1;

    // 飞行状态
    public boolean flying = false;
    public int flyTicksRemain = 0;
    public boolean flyRecharged = true; // 仅实心方块 onGround 后重新充能
    public boolean jumpHeld = false;

    // 普攻三连状态（5t / 13t / 22t）
    public int comboStage = 0;       // 0=无, 1/2/3=当前段
    public boolean comboQueued = false;
    public long comboStartTick = 0L;
    public boolean comboHit1Done, comboHit2Done, comboHit3Done;

    // 增益状态（界王拳 / 超三爆气 / 超四极限爆发互斥）
    public long kaiokenEndTick = 0L;
    public int kaiokenDrainInterval = 60; // 基础 60t(3s) / 超一 20t(1s)
    public long kaiokenNextDrainTick = 0L;
    public long ssj3BoostEndTick = 0L;
    public long ssj4LimitEndTick = 0L;
    public boolean ssj4LimitUsedThisForm = false;

    // 冷却表：绝对 world gameTime 结束时刻（按 skillId 和按共享 family 双查）
    public final Map<String, Long> skillCooldownEnds = new HashMap<>();
    public final Map<String, Long> familyCooldownEnds = new HashMap<>();

    // 当前活跃技能 / 组合连招执行上下文
    public ActiveCast activeCast = null;

    // 连发按键按住标记
    public boolean barrageHeld = false;

    public boolean isTransformed() {
        return form.isTransformed();
    }

    public boolean isLocked() {
        return isTransformed() || action == SaiyanAction.TRANSFORM || action == SaiyanAction.UNTRANSFORM;
    }

    public boolean isKaiokenActive(long now) {
        return now < kaiokenEndTick;
    }

    public boolean isSsj3BoostActive(long now) {
        return now < ssj3BoostEndTick;
    }

    public boolean isSsj4LimitActive(long now) {
        return now < ssj4LimitEndTick;
    }

    public double activeBoostDamageMult(long now) {
        if (isKaiokenActive(now)) return 1.40D;
        if (isSsj4LimitActive(now)) return 1.20D;
        if (isSsj3BoostActive(now)) return 1.15D;
        return 1.00D;
    }

    public double activeBoostSpeedBonus(long now) {
        if (isKaiokenActive(now)) return 0.25D;
        if (isSsj4LimitActive(now)) return 0.10D;
        if (isSsj3BoostActive(now)) return 0.10D;
        return 0.00D;
    }

    public double activeBoostDamageReduction(long now) {
        return isKaiokenActive(now) ? 0.30D : 0.00D;
    }

    public void clearAllBuffs() {
        kaiokenEndTick = 0L;
        ssj3BoostEndTick = 0L;
        ssj4LimitEndTick = 0L;
    }

    public long cooldownRemain(SaiyanSkillId skill, long now) {
        if (skill == null) return 0L;
        long sEnd = skillCooldownEnds.getOrDefault(skill.id, 0L);
        long fEnd = familyCooldownEnds.getOrDefault(skill.family, 0L);
        return Math.max(0L, Math.max(sEnd, fEnd) - now);
    }

    public long cooldownEnd(SaiyanSkillId skill) {
        if (skill == null) return 0L;
        long sEnd = skillCooldownEnds.getOrDefault(skill.id, 0L);
        long fEnd = familyCooldownEnds.getOrDefault(skill.family, 0L);
        return Math.max(sEnd, fEnd);
    }

    public void startCooldown(SaiyanSkillId skill, long now, int ticks) {
        if (skill == null || ticks <= 0) return;
        long end = now + ticks;
        skillCooldownEnds.merge(skill.id, end, Math::max);
        familyCooldownEnds.merge(skill.family, end, Math::max);
    }

    public void clearActionToIdle(long now) {
        this.action = SaiyanAction.IDLE;
        this.animClip = SaiyanAction.CLIP_IDLE;
        this.fxLayer = SaiyanAction.FX_NONE;
        this.actionStartTick = now;
        this.actionEndTick = now;
        this.pendingTargetForm = null;
        this.activeCast = null;
        this.comboStage = 0;
        this.comboQueued = false;
        this.seq++;
    }

    /** 活跃技能或组合技的段执行上下文（全由服务端 tick 推进）。 */
    public static final class ActiveCast {
        public final SaiyanSkillId rootSkill;
        public final Deque<CastStep> queue = new ArrayDeque<>();
        public CastStep currentStep = null;
        public Vec3 startPos;
        public boolean allowMovement = false;
        public boolean cancelableByHit = true;
        public boolean cancelableByMove = true;

        // 组合技/单技能的每目标累计原始伤害上限（防止乘算或连招爆发超标）
        public double sharedRawCapPerTarget = 999.0D;
        public final Map<UUID, Double> dealtRawByTarget = new HashMap<>();

        // 超三 C / 超四 C 承诺降级标志（首个真实伤害阶段开始后即锁定）
        public boolean damagePhaseCommitted = false;
        public SaiyanForm commitDowngradeForm = null; // SSJ2 或 NORMAL
        public int preDamageInterruptLockTicks = 0;   // 前摇打断防刷锁（30s / 60s）

        public ActiveCast(SaiyanSkillId rootSkill, Vec3 startPos) {
            this.rootSkill = rootSkill;
            this.startPos = startPos;
        }
    }

    public static final class CastStep {
        public enum Kind {
            KI_BLAST,
            KI_BARRAGE,
            KAMEHAMEHA,
            SUPER_KAMEHAMEHA,
            KAME_10X,
            KAME_100X,
            KAIOKEN,
            GENKI_DAMA,
            BIG_BANG,
            RADIAL_BURST,
            AZURE_VOLLEY,
            DRAGON_FIST,
            SSJ3_LIMIT_BURST,
            SSJ4_LIMIT_BREAK
        }

        public final Kind kind;
        public final int chargeTicks;
        public final int activeTicks;
        public final int recoveryTicks;
        public final double perHitRaw;
        public final double targetRawCap;
        public final double beamRange;
        public final double beamRadius;
        public final float damageScale;

        public long stepStartTick = 0L;
        public boolean firedOnce = false;
        public int firedCount = 0;
        public long nextPulseTick = 0L;
        public final Set<UUID> singleHitTargets = new HashSet<>();
        public final Map<UUID, Double> stepRawByTarget = new HashMap<>();

        public CastStep(Kind kind, int chargeTicks, int activeTicks, int recoveryTicks,
                        double perHitRaw, double targetRawCap, double beamRange, double beamRadius, float damageScale) {
            this.kind = kind;
            this.chargeTicks = chargeTicks;
            this.activeTicks = activeTicks;
            this.recoveryTicks = recoveryTicks;
            this.perHitRaw = perHitRaw;
            this.targetRawCap = targetRawCap;
            this.beamRange = beamRange;
            this.beamRadius = beamRadius;
            this.damageScale = damageScale;
        }

        public int totalTicks() {
            return chargeTicks + activeTicks + recoveryTicks;
        }
    }
}
