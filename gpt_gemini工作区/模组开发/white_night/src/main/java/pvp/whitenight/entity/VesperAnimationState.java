package pvp.whitenight.entity;

/**
 * 白夜·圣骸骑士（Vesper Cantor）动作通道契约、六剑槽位状态机与二阶段规则（纯 Java，可脱离 MC 单测）。
 * 严格对齐：
 * - docs/events/locomotion.events.json
 * - docs/events/melee.events.json
 * - docs/events/swords.events.json
 * - docs/events/phase.events.json
 */
public final class VesperAnimationState {
    private VesperAnimationState() {}

    /**
     * 主体（locomotion / melee / phase）动作表。
     * 注意：除 PHASE_TRANSITION 与 PHASE2_IDLE 外，其余动作均不写入 orbit_l1..r3，
     * 因此二阶段可与独立悬剑层安全并发，零骨骼冲突。
     */
    public enum BodyClip {
        DORMANT_IDLE(0, "animation.vesper_cantor.dormant_idle", 72, true, false),
        IDLE(1, "animation.vesper_cantor.idle", 56, true, false),
        WAKE_ALERT(2, "animation.vesper_cantor.wake_alert", 32, false, false),
        WALK(3, "animation.vesper_cantor.walk", 28, true, false),
        RUN(4, "animation.vesper_cantor.run", 18, true, false),
        TURN_LEFT(5, "animation.vesper_cantor.turn_left", 20, false, false),
        TURN_RIGHT(6, "animation.vesper_cantor.turn_right", 20, false, false),
        HIT_REACT(7, "animation.vesper_cantor.hit_react", 12, false, false),
        STAGGER(8, "animation.vesper_cantor.stagger", 28, false, false),
        DEATH(9, "animation.vesper_cantor.death", 47, false, true),
        SWORD_ATTACK(10, "animation.vesper_cantor.sword_attack", 18, false, false),
        HOLY_VERDICT(11, "animation.vesper_cantor.holy_verdict", 42, false, false),
        GUARD_START(12, "animation.vesper_cantor.guard_start", 4, false, false),
        GUARD_HOLD(13, "animation.vesper_cantor.guard_hold", 8, true, false),
        GUARD_COUNTER(14, "animation.vesper_cantor.guard_counter", 18, false, false),
        GUARD_FAIL(15, "animation.vesper_cantor.guard_fail", 16, false, false),
        PHASE_TRANSITION(16, "animation.vesper_cantor.phase_transition", 64, false, false),
        PHASE2_IDLE(17, "animation.vesper_cantor.phase2_idle", 80, true, false),
        RIFT(18,"animation.vesper_cantor.rift",17,false,false),
        STEP(19,"animation.vesper_cantor.step",19,false,false),
        ARRAY(20,"animation.vesper_cantor.array",66,false,false),
        LANCE(21,"animation.vesper_cantor.lance",60,false,false),
        FLASH(22,"animation.vesper_cantor.flash",151,false,false);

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

        public boolean isMeleeSkill() {
            return id>=18 || this == SWORD_ATTACK || this == HOLY_VERDICT
                || this == GUARD_START || this == GUARD_HOLD
                || this == GUARD_COUNTER || this == GUARD_FAIL;
        }

        public boolean isLocomotionOrIdle() {
            return this == DORMANT_IDLE || this == IDLE || this == WALK || this == RUN
                || this == TURN_LEFT || this == TURN_RIGHT || this == PHASE2_IDLE;
        }

        public boolean blocksNewAction() {
            return this == DEATH || this == PHASE_TRANSITION || this == WAKE_ALERT
                || this == STAGGER || isMeleeSkill();
        }

        public static BodyClip byId(int id) {
            BodyClip[] vals = values();
            return (id >= 0 && id < vals.length) ? vals[id] : DORMANT_IDLE;
        }
    }

    /**
     * 独立悬剑层动作（仅写入 orbit_l1..r3）。
     */
    public enum SwordSkill {
        NONE(0, "", 0),
        SWORD_PRISON(1, "animation.vesper_cantor.sword_prison", 96),
        SWORD_HUNT(2, "animation.vesper_cantor.sword_hunt", 68),
        SWORD_CONVERGENCE(3, "animation.vesper_cantor.sword_convergence", 108);

        public final int id;
        public final String clipName;
        public final int durationTicks;

        SwordSkill(int id, String clipName, int durationTicks) {
            this.id = id;
            this.clipName = clipName;
            this.durationTicks = durationTicks;
        }

        public static SwordSkill byId(int id) {
            SwordSkill[] vals = values();
            return (id >= 0 && id < vals.length) ? vals[id] : NONE;
        }
    }

    /**
     * 六柄悬剑权威槽位状态。
     */
    public enum SlotState {
        ATTACHED,
        PREPARE,
        DETACHED,
        RETURN,
        COOLDOWN
    }

    /**
     * 六柄悬剑固定槽位元数据（直接对齐 swords.events.json 与 vesper_cantor.geo.json）。
     * 位序 0..5 依次为 l1, l2, l3, r1, r2, r3。
     */
    public enum SwordSlot {
        L1(0, "l1", "orbit_l1", -27.0, 1.612670, -12.1 / 16.0, 34.6 / 16.0, 13.8 / 16.0),
        L2(1, "l2", "orbit_l2", -51.0, 1.800169, -18.0 / 16.0, 25.0 / 16.0, 16.6 / 16.0),
        L3(2, "l3", "orbit_l3", -73.0, 1.862670, -20.7 / 16.0, 14.5 / 16.0, 19.4 / 16.0),
        R1(3, "r1", "orbit_r1", 27.0, 1.612670, 12.1 / 16.0, 34.6 / 16.0, 13.8 / 16.0),
        R2(4, "r2", "orbit_r2", 51.0, 1.800169, 18.0 / 16.0, 25.0 / 16.0, 16.6 / 16.0),
        R3(5, "r3", "orbit_r3", 73.0, 1.862670, 20.7 / 16.0, 14.5 / 16.0, 19.4 / 16.0);

        public final int index;
        public final int bit;
        public final String id;
        public final String socketBone;
        public final double nativeBladeZDeg;
        public final double tipOffsetBlocks;
        public final double bindPivotX;
        public final double bindPivotY;
        public final double bindPivotZ;

        SwordSlot(int index, String id, String socketBone, double nativeBladeZDeg,
                  double tipOffsetBlocks, double bindPivotX, double bindPivotY, double bindPivotZ) {
            this.index = index;
            this.bit = 1 << index;
            this.id = id;
            this.socketBone = socketBone;
            this.nativeBladeZDeg = nativeBladeZDeg;
            this.tipOffsetBlocks = tipOffsetBlocks;
            this.bindPivotX = bindPivotX;
            this.bindPivotY = bindPivotY;
            this.bindPivotZ = bindPivotZ;
        }

        public static final int ALL_MASK = 0b111111;
        public static final SwordSlot[] HUNT_SLOTS = { L1, R2, L3 };
        public static final SwordSlot[] PRISON_VERTEX_ORDER = { L1, R1, L2, R2, L3, R3 };

        public int pairTier() {
            return index % 3;
        }

        /** 御剑巡猎顺序索引：L1=0, R2=1, L3=2；留守三剑返回 -1。 */
        public int huntOrderIndex() {
            return switch (this) {
                case L1 -> 0;
                case R2 -> 1;
                case L3 -> 2;
                default -> -1;
            };
        }

        public boolean participatesIn(SwordSkill skill) {
            return switch (skill) {
                case SWORD_PRISON, SWORD_CONVERGENCE -> true;
                case SWORD_HUNT -> huntOrderIndex() >= 0;
                case NONE -> false;
            };
        }

        /** 该槽位在指定技能中的离体时刻（tick）；未参与返回 -1。 */
        public int detachTick(SwordSkill skill) {
            return switch (skill) {
                case SWORD_PRISON -> 12 + 2 * pairTier();
                case SWORD_CONVERGENCE -> 18 + 2 * pairTier();
                case SWORD_HUNT -> {
                    int h = huntOrderIndex();
                    yield h >= 0 ? (12 + 8 * h) : -1;
                }
                case NONE -> -1;
            };
        }

        /** 该槽位在指定技能中的归背对接时刻（tick）；未参与返回 -1。 */
        public int dockTick(SwordSkill skill) {
            return switch (skill) {
                case SWORD_PRISON -> 84 + 2 * pairTier();
                case SWORD_CONVERGENCE -> 94 + 2 * pairTier();
                case SWORD_HUNT -> {
                    int h = huntOrderIndex();
                    yield h >= 0 ? (42 + 8 * h) : -1;
                }
                case NONE -> -1;
            };
        }

        /** 该槽位开始召回飞向骑士插槽的时刻（tick）；未参与返回 -1。 */
        public int recallTick(SwordSkill skill) {
            return switch (skill) {
                case SWORD_PRISON -> 70 + 2 * pairTier();
                case SWORD_CONVERGENCE -> 80 + 2 * pairTier();
                case SWORD_HUNT -> {
                    int h = huntOrderIndex();
                    yield h >= 0 ? (30 + 8 * h) : -1;
                }
                case NONE -> -1;
            };
        }

        /** 御剑巡猎的单次修正时刻（+8t）。 */
        public int huntReacquireTick() {
            int d = detachTick(SwordSkill.SWORD_HUNT);
            return d >= 0 ? d + 8 : -1;
        }

        /** 御剑巡猎的掠过命中判定时刻（+16t）。 */
        public int huntStrikeTick() {
            int d = detachTick(SwordSkill.SWORD_HUNT);
            return d >= 0 ? d + 16 : -1;
        }

        /** 剑牢的入地时刻（+16t: 28/30/32）。 */
        public int prisonPlantTick() {
            return detachTick(SwordSkill.SWORD_PRISON) + 16;
        }

        /** 归一的落地冲击时刻（69/70/71）。 */
        public int convergenceImpactTick() {
            return 69 + pairTier();
        }

        public static SwordSlot byBoneName(String boneName) {
            for (SwordSlot s : values()) {
                if (s.socketBone.equals(boneName)) return s;
            }
            return null;
        }
    }

    /**
     * 权威计算某帧哪些剑槽处于离体状态 [detachTick, dockTick)。
     * 客户端隐藏原骨与绘制独立代理使用同一个掩码，确保同一渲染帧原子交棒、零双显。
     */
    public static int computeDetachedMask(SwordSkill skill, int activeSlotsMask, float elapsedTicks) {
        if (skill == SwordSkill.NONE || activeSlotsMask == 0) return 0;
        int detached = 0;
        for (SwordSlot slot : SwordSlot.values()) {
            if ((activeSlotsMask & slot.bit) == 0) continue;
            int a = slot.detachTick(skill);
            int b = slot.dockTick(skill);
            if (a >= 0 && elapsedTicks >= a && elapsedTicks < b) {
                detached |= slot.bit;
            }
        }
        return detached;
    }

    /**
     * 计算单槽当前权威状态（ATTACHED / PREPARE / DETACHED / RETURN / COOLDOWN）。
     */
    public static SlotState computeSlotState(SwordSkill skill, SwordSlot slot, int activeSlotsMask, float elapsedTicks) {
        if (skill == SwordSkill.NONE || (activeSlotsMask & slot.bit) == 0) {
            return SlotState.ATTACHED;
        }
        int a = slot.detachTick(skill);
        int r = slot.recallTick(skill);
        int b = slot.dockTick(skill);
        if (a < 0) return SlotState.ATTACHED;
        if (elapsedTicks < a) return SlotState.PREPARE;
        if (elapsedTicks < r) return SlotState.DETACHED;
        if (elapsedTicks < b) return SlotState.RETURN;
        return SlotState.ATTACHED;
    }

    /**
     * 为独立飞剑选择 vesper_blade.animation.json 中的子动作名称。
     */
    public static String resolveBladeClip(SwordSkill skill, SwordSlot slot, float elapsedTicks) {
        int r = slot.recallTick(skill);
        if (r >= 0 && elapsedTicks >= r) {
            return "animation.vesper_blade.recall";
        }
        return switch (skill) {
            case SWORD_PRISON -> {
                int plant = slot.prisonPlantTick();
                if (elapsedTicks >= plant && elapsedTicks < plant + 6) {
                    yield "animation.vesper_blade.impact";
                }
                if (elapsedTicks >= plant + 6) {
                    yield "animation.vesper_blade.planted";
                }
                yield "animation.vesper_blade.flight";
            }
            case SWORD_CONVERGENCE -> {
                int impact = slot.convergenceImpactTick();
                if (elapsedTicks >= impact && elapsedTicks < impact + 6) {
                    yield "animation.vesper_blade.impact";
                }
                if (elapsedTicks >= impact + 6) {
                    yield "animation.vesper_blade.planted";
                }
                if (elapsedTicks >= 48.0F && elapsedTicks < 62.0F) {
                    yield "animation.vesper_blade.cross_hold";
                }
                yield "animation.vesper_blade.flight";
            }
            case SWORD_HUNT, NONE -> "animation.vesper_blade.flight";
        };
    }

    /**
     * 二阶段首次阈值判断：currentHealth * 100 <= maxHealth * 40，每生命周期仅锁存一次，回血不回退。
     */
    public static boolean shouldTriggerPhase2Threshold(double currentHealth, double maxHealth,
                                                       double thresholdRatio, boolean alreadyTriggered) {
        if (alreadyTriggered || maxHealth <= 0.0 || currentHealth <= 0.0) return false;
        return currentHealth <= maxHealth * thresholdRatio + 1.0e-6;
    }

    /**
     * 精确判定当前是否应显示二阶段贴图与自发光蒙版：
     * phase >= 2 时常驻生效；phase_transition 动画内从第 20 tick 起切换。
     */
    public static boolean shouldUsePhase2Texture(int phase, BodyClip bodyClip, float bodyElapsed) {
        if (phase >= 2) return true;
        return bodyClip == BodyClip.PHASE_TRANSITION && bodyElapsed >= 20.0F;
    }

    /**
     * 判定是否处于允许播放 phase2_idle 的安全无冲突状态。
     */
    public static boolean canPlayPhase2Idle(int phase, BodyClip bodyClip, SwordSkill swordSkill) {
        return phase >= 2 && bodyClip == BodyClip.IDLE && swordSkill == SwordSkill.NONE;
    }

    /**
     * 第一阶段近战与悬剑严格串行；第二阶段允许 1 项近战技与 1 项悬剑技并行。
     */
    public static boolean canOverlapMeleeAndSword(int phase) {
        return phase >= 2;
    }

    public static boolean isInInclusiveWindow(int tick, int start, int end) {
        return tick >= start && tick <= end;
    }
}
