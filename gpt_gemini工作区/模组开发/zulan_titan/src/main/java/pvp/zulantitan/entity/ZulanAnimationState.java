package pvp.zulantitan.entity;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;

/**
 * 祖蓝泰坦三通道动画契约、核心材质状态推导与自适应装甲纯逻辑规则（可直接脱离 MC 单元测试）。
 * 严格对齐：locomotion.events.json / skills.events.json / overload_timing.json。
 */
public final class ZulanAnimationState {
    private ZulanAnimationState() {}

    public enum BodyClip {
        DORMANT(0, "animation.zulan_titan.dormant", 40, true, false),
        IDLE(1, "animation.zulan_titan.idle", 80, true, false),
        WAKE_ALERT(2, "animation.zulan_titan.wake_alert", 40, false, false),
        WALK(3, "animation.zulan_titan.walk", 32, true, false),
        RUN(4, "animation.zulan_titan.run", 20, true, false),
        TURN_LEFT(5, "animation.zulan_titan.turn_left", 22, false, false),
        TURN_RIGHT(6, "animation.zulan_titan.turn_right", 22, false, false),
        HIT_REACT(7, "animation.zulan_titan.hit_react", 18, false, false),
        DEATH_SHUTDOWN(8, "animation.zulan_titan.death_shutdown", 66, false, true),
        CHARGE_DASH(9, "animation.zulan_titan.charge_dash", 40, false, false),
        GROUND_PUNCH(10, "animation.zulan_titan.ground_punch", 52, false, false),
        LIGHT_SWEEP(11, "animation.zulan_titan.light_sweep", 80, false, false),
        GRAVITY_PULL(12, "animation.zulan_titan.gravity_pull", 84, false, false),
        DEPLOY_ORBS(13, "animation.zulan_titan.deploy_orbs", 62, false, false);

        public final int id;
        public final String clipName;
        public final int durationTicks;
        public final boolean looping;
        public final boolean holdOnLastFrame;

        BodyClip(int id, String clipName, int durationTicks, boolean looping, boolean holdOnLastFrame) {
            this.id = id;
            this.clipName = clipName;
            this.durationTicks = durationTicks;
            this.looping = looping;
            this.holdOnLastFrame = holdOnLastFrame;
        }

        public boolean isSkill() {
            return this == CHARGE_DASH || this == GROUND_PUNCH || this == LIGHT_SWEEP
                || this == GRAVITY_PULL || this == DEPLOY_ORBS;
        }

        public static BodyClip byId(int id) {
            BodyClip[] all = values();
            return (id >= 0 && id < all.length) ? all[id] : DORMANT;
        }
    }

    public enum FormPhase {
        NORMAL(0, "", 0, false),
        OVERLOAD_ENTER(1, "animation.zulan_titan.overload_enter", 24, false),
        OVERLOAD_LOOP(2, "animation.zulan_titan.overload_loop", 32, true),
        OVERLOAD_EXHAUSTED(3, "animation.zulan_titan.overload_exhausted", 22, false),
        OVERLOAD_EXPOSED_HOLD(4, "animation.zulan_titan.overload_exposed_hold", 30, true),
        OVERLOAD_REIGNITE(5, "animation.zulan_titan.overload_reignite", 16, false),
        OVERLOAD_EXIT(6, "animation.zulan_titan.overload_exit", 26, false);

        public final int id;
        public final String clipName;
        public final int durationTicks;
        public final boolean looping;

        FormPhase(int id, String clipName, int durationTicks, boolean looping) {
            this.id = id;
            this.clipName = clipName;
            this.durationTicks = durationTicks;
            this.looping = looping;
        }

        public boolean isOverloadedCombat() {
            return this == OVERLOAD_ENTER || this == OVERLOAD_LOOP || this == OVERLOAD_REIGNITE;
        }

        public boolean isExposedVulnerable() {
            return this == OVERLOAD_EXHAUSTED || this == OVERLOAD_EXPOSED_HOLD;
        }

        public static FormPhase byId(int id) {
            FormPhase[] all = values();
            return (id >= 0 && id < all.length) ? all[id] : NORMAL;
        }
    }

    public enum CoreMaterial {
        NORMAL_BLUE,
        OVERLOAD_RED,
        EXHAUSTED_AMBER
    }

    /**
     * 依据 overload_timing.json 精确 marker 时刻，从 (phase, elapsedTicks) 确定当前贴图材质。
     * 中途进入视距/重连的客户端无需回放旧事件，直接按当前经过 tick 恢复准确颜色！
     */
    public static CoreMaterial resolveCoreMaterial(FormPhase phase, float elapsedTicks) {
        return switch (phase) {
            case NORMAL -> CoreMaterial.NORMAL_BLUE;
            case OVERLOAD_ENTER -> elapsedTicks >= 6.0F ? CoreMaterial.OVERLOAD_RED : CoreMaterial.NORMAL_BLUE;
            case OVERLOAD_LOOP -> CoreMaterial.OVERLOAD_RED;
            case OVERLOAD_EXHAUSTED -> elapsedTicks >= 3.0F ? CoreMaterial.EXHAUSTED_AMBER : CoreMaterial.OVERLOAD_RED;
            case OVERLOAD_EXPOSED_HOLD -> CoreMaterial.EXHAUSTED_AMBER;
            case OVERLOAD_REIGNITE -> elapsedTicks >= 4.0F ? CoreMaterial.OVERLOAD_RED : CoreMaterial.EXHAUSTED_AMBER;
            case OVERLOAD_EXIT -> elapsedTicks >= 18.0F ? CoreMaterial.NORMAL_BLUE : CoreMaterial.EXHAUSTED_AMBER;
        };
    }

    /**
     * 计算光束扫荡在 [22, 53) 区间内的归一化扫描进度 [0, 1]（从右向左横扫）。
     */
    public static float lightSweepProgress(float elapsedTicks) {
        if (elapsedTicks < 22.0F) return 0.0F;
        if (elapsedTicks >= 53.0F) return 1.0F;
        return (elapsedTicks - 22.0F) / 31.0F;
    }

    /**
     * 纯规则判断：已知两方的 AlbaHall 小队标签与 fallback 友军函数，判断是否为同队友军。
     */
    public static boolean areTeamsAllied(String albaA, String albaB, boolean fallbackAllied) {
        if (albaA != null && albaB != null) {
            return albaA.equals(albaB);
        }
        return fallbackAllied;
    }

    public enum DamageCategory {
        MELEE,
        PROJECTILE,
        MAGIC_SKILL,
        EXPLOSION_FIRE
    }

    public static DamageCategory classifyDamage(DamageSource source) {
        if (source == null) return DamageCategory.MELEE;
        if (source.is(DamageTypeTags.IS_PROJECTILE)) return DamageCategory.PROJECTILE;
        if (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_LIGHTNING)) {
            return DamageCategory.EXPLOSION_FIRE;
        }
        String msgId = source.getMsgId();
        if (source.is(DamageTypeTags.WITCH_RESISTANT_TO)
            || msgId.contains("magic")
            || msgId.contains("indirect")
            || msgId.contains("sonic")
            || msgId.contains("wither")) {
            return DamageCategory.MAGIC_SKILL;
        }
        return DamageCategory.MELEE;
    }

    /**
     * 被动「自适应装甲」纯状态追踪器：同类连续受击叠加有限抗性，切换类型或超时衰减复位，永不免疫。
     */
    public static final class AdaptiveArmorTracker {
        private DamageCategory activeCategory = null;
        private int stacks = 0;
        private long lastHitTick = Long.MIN_VALUE;

        public record Result(float damageMultiplier, int stacks, boolean triggeredFeedback) {}

        public Result onDamage(DamageCategory category, long gameTick, double resistPerStack, int maxStacks, int decayTicks) {
            if (activeCategory == null || gameTick - lastHitTick > decayTicks) {
                activeCategory = category;
                stacks = 1;
                lastHitTick = gameTick;
                return new Result(1.0F, stacks, false);
            }
            if (activeCategory != category) {
                activeCategory = category;
                stacks = 1;
                lastHitTick = gameTick;
                return new Result(1.0F, stacks, false);
            }
            int prev = stacks;
            stacks = Math.min(maxStacks, stacks + 1);
            lastHitTick = gameTick;
            // 减伤上限硬钳制 <= 0.70，确保永远不会完全免疫
            double resist = Math.min(0.70, (stacks - 1) * resistPerStack);
            float mult = (float) Math.max(0.30, 1.0 - resist);
            return new Result(mult, stacks, stacks >= 2 && stacks >= prev);
        }

        public void tickDecay(long gameTick, int decayTicks) {
            if (activeCategory != null && gameTick - lastHitTick > decayTicks) {
                reset();
            }
        }

        public void reset() {
            activeCategory = null;
            stacks = 0;
            lastHitTick = Long.MIN_VALUE;
        }

        public DamageCategory activeCategory() {
            return activeCategory;
        }

        public int stacks() {
            return stacks;
        }
    }
}
