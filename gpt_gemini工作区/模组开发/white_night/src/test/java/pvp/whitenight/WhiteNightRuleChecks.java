package pvp.whitenight;

import pvp.whitenight.entity.VesperAnimationState;
import pvp.whitenight.entity.SwordTiming;
import pvp.whitenight.entity.VesperAnimationState.BodyClip;
import pvp.whitenight.entity.VesperAnimationState.SlotState;
import pvp.whitenight.entity.VesperAnimationState.SwordSkill;
import pvp.whitenight.entity.VesperAnimationState.SwordSlot;
import pvp.whitenight.entity.VesperBladeTrajectory;
import pvp.whitenight.entity.VesperBladeTrajectory.Anchors;
import pvp.whitenight.entity.VesperBladeTrajectory.Pose;
import pvp.whitenight.entity.VesperBladeTrajectory.Vec3d;

/**
 * 白夜·圣骸骑士核心规则、21 条动画契约、六剑原子交棒、二阶段锁存与轨迹数学单测（脱离 MC 运行）。
 */
public final class WhiteNightRuleChecks {
    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("WhiteNightRuleChecks failed: " + msg);
    }

    private static void checkNear(double a, double b, double eps, String msg) {
        if (Math.abs(a - b) > eps) {
            throw new AssertionError("WhiteNightRuleChecks failed (" + msg + "): expected " + b + " got " + a);
        }
    }

    public static void main(String[] args) {
        int seen=0;
        for(int i=0;i<6;i++) {
            int n=SwordTiming.node(i);
            check(n>=0 && n<6 && (seen&(1<<n))==0,"six unique nodes");
            seen|=1<<n;
        }
        for(int t=-1;t<=60;t++) {
            int detached=0;
            for(int i=0;i<6;i++) if(SwordTiming.detached(t,i)) detached++;
            check(!SwordTiming.detached(t,5) && detached<=2,"reserve sixth sword, cap simultaneous flights");
            if(t<0 || t>=58) check(detached==0,"all blades docked");
        }
        for(BodyClip clip:BodyClip.values()) {
            check(BodyClip.byId(clip.id)==clip,"wire id "+clip);
            if(clip.id>=18) check(clip.blocksNewAction() && !clip.looping,"exclusive choreography");
        }
        check(BodyClip.FLASH.durationTicks-111==40,"flash recovery");
        check(BodyClip.LANCE.durationTicks-33==27,"lance recovery");
        check(VesperAnimationState.shouldTriggerPhase2Threshold(500,1000,.5,false),"50% phase");
        var slot = new pvp.whitenight.entity.KnightRound();
        check(slot.begin(1), "first match");
        var first = slot.id();
        check(slot.accepts(first) && !slot.begin(1), "reload and duplicate start");
        slot.defeated(java.util.UUID.randomUUID());
        check(slot.accepts(first), "unrelated death");
        slot.defeated(first);
        check(!slot.accepts(first) && !slot.begin(1), "no same-round respawn");
        check(slot.begin(2) && !slot.accepts(first), "reject previous match");
        var second = slot.id();
        check(slot.accepts(second), "new boss");
        slot.end();
        check(!slot.accepts(second) && !slot.begin(1), "stop and stale start");
        // 1. 校验 18 条主体 + 3 条悬剑动作时长与循环属性对齐 qa/animation_manifest.json
        check(BodyClip.DORMANT_IDLE.durationTicks == 72 && BodyClip.DORMANT_IDLE.looping, "dormant_idle");
        check(BodyClip.IDLE.durationTicks == 56 && BodyClip.IDLE.looping, "idle");
        check(BodyClip.WAKE_ALERT.durationTicks == 32 && !BodyClip.WAKE_ALERT.looping, "wake_alert");
        check(BodyClip.WALK.durationTicks == 28 && BodyClip.WALK.looping, "walk");
        check(BodyClip.RUN.durationTicks == 18 && BodyClip.RUN.looping, "run");
        check(BodyClip.TURN_LEFT.durationTicks == 20 && BodyClip.TURN_RIGHT.durationTicks == 20, "turn");
        check(BodyClip.HIT_REACT.durationTicks == 12 && BodyClip.STAGGER.durationTicks == 28, "hit/stagger");
        check(BodyClip.DEATH.durationTicks == 47 && BodyClip.DEATH.holdOnLastFrame, "death");
        check(BodyClip.SWORD_ATTACK.durationTicks == 18, "sword_attack");
        check(BodyClip.HOLY_VERDICT.durationTicks == 42, "holy_verdict");
        check(BodyClip.GUARD_START.durationTicks == 4 && BodyClip.GUARD_HOLD.durationTicks == 8, "guard start/hold");
        check(BodyClip.GUARD_COUNTER.durationTicks == 18 && BodyClip.GUARD_FAIL.durationTicks == 16, "guard counter/fail");
        check(BodyClip.PHASE_TRANSITION.durationTicks == 64 && !BodyClip.PHASE_TRANSITION.looping, "phase_transition");
        check(BodyClip.PHASE2_IDLE.durationTicks == 80 && BodyClip.PHASE2_IDLE.looping, "phase2_idle");

        check(SwordSkill.SWORD_PRISON.durationTicks == 96, "sword_prison");
        check(SwordSkill.SWORD_HUNT.durationTicks == 68, "sword_hunt");
        check(SwordSkill.SWORD_CONVERGENCE.durationTicks == 108, "sword_convergence");

        // 2. 校验二阶段 40% 阈值锁存、回血不回退、第 20t 切贴图、死亡不转阶
        check(!VesperAnimationState.shouldTriggerPhase2Threshold(401.0, 1000.0, 0.40, false), "above 40%");
        check(VesperAnimationState.shouldTriggerPhase2Threshold(400.0, 1000.0, 0.40, false), "at 40%");
        check(!VesperAnimationState.shouldTriggerPhase2Threshold(350.0, 1000.0, 0.40, true), "already latched");
        check(!VesperAnimationState.shouldTriggerPhase2Threshold(0.0, 1000.0, 0.40, false), "dead never transitions");

        check(!VesperAnimationState.shouldUsePhase2Texture(1, BodyClip.PHASE_TRANSITION, 19.9F), "t<20 phase1 tex");
        check(VesperAnimationState.shouldUsePhase2Texture(1, BodyClip.PHASE_TRANSITION, 20.0F), "t=20 phase2 tex");
        check(VesperAnimationState.shouldUsePhase2Texture(2, BodyClip.IDLE, 0.0F), "phase2 persistent tex");

        // phase2_idle 无骨骼冲突判定
        check(VesperAnimationState.canPlayPhase2Idle(2, BodyClip.IDLE, SwordSkill.NONE), "phase2 idle allowed when idle+no swords");
        check(!VesperAnimationState.canPlayPhase2Idle(2, BodyClip.IDLE, SwordSkill.SWORD_HUNT), "phase2 idle blocked during sword skill");
        check(!VesperAnimationState.canPlayPhase2Idle(2, BodyClip.HOLY_VERDICT, SwordSkill.NONE), "phase2 idle blocked during melee");
        check(!VesperAnimationState.canOverlapMeleeAndSword(1) && VesperAnimationState.canOverlapMeleeAndSword(2), "phase1 serial / phase2 concurrent");

        // 3. 校验六剑原子离体掩码与槽位状态机（剑牢 / 巡猎 / 归一）
        check(VesperAnimationState.computeDetachedMask(SwordSkill.SWORD_PRISON, SwordSlot.ALL_MASK, 11.9F) == 0, "prison before detach");
        check(VesperAnimationState.computeDetachedMask(SwordSkill.SWORD_PRISON, SwordSlot.ALL_MASK, 12.0F) == (SwordSlot.L1.bit | SwordSlot.R1.bit), "prison t=12 l1+r1");
        check(VesperAnimationState.computeDetachedMask(SwordSkill.SWORD_PRISON, SwordSlot.ALL_MASK, 16.0F) == SwordSlot.ALL_MASK, "prison t=16 all 6");
        check(VesperAnimationState.computeDetachedMask(SwordSkill.SWORD_PRISON, SwordSlot.ALL_MASK, 88.0F) == 0, "prison t=88 all docked");

        // 巡猎仅激活 l1 时，r2/l3 与留守三剑永不离体
        int onlyL1 = SwordSlot.L1.bit;
        check(VesperAnimationState.computeDetachedMask(SwordSkill.SWORD_HUNT, onlyL1, 20.0F) == onlyL1, "hunt single target only l1");
        check(VesperAnimationState.computeDetachedMask(SwordSkill.SWORD_HUNT, onlyL1, 42.0F) == 0, "hunt l1 docked at 42");
        check(VesperAnimationState.computeSlotState(SwordSkill.SWORD_HUNT, SwordSlot.R2, onlyL1, 25.0F) == SlotState.ATTACHED, "inactive hunt slot attached");
        check(VesperAnimationState.computeSlotState(SwordSkill.SWORD_HUNT, SwordSlot.L1, onlyL1, 35.0F) == SlotState.RETURN, "hunt l1 return");

        // 4. 校验轨迹插值器：离体/归背端点连续性 + 剑尖插入地面精确 0.12 格
        Vec3d origin = new Vec3d(10.0, 64.0, 20.0);
        Vec3d[] hex = VesperBladeTrajectory.computePrisonHexVertices(origin, 0.0, 3.5);
        Anchors prisonAnchors = new Anchors(origin, 0.0, hex, new Vec3d[3], new Vec3d[3], new boolean[3]);
        Pose rel = VesperBladeTrajectory.estimateSocketPose(new Vec3d(5.0, 64.0, 20.0), 0.0F, SwordSlot.L1);
        Pose live = VesperBladeTrajectory.estimateSocketPose(new Vec3d(6.0, 64.0, 20.0), 0.0F, SwordSlot.L1);

        Pose pStart = VesperBladeTrajectory.sample(SwordSkill.SWORD_PRISON, SwordSlot.L1, 12.0, SwordSlot.ALL_MASK, prisonAnchors, rel, live);
        check(pStart != null && pStart.pos().sub(rel.pos()).length() < 1e-6, "prison start matches release socket");
        Pose pPlant = VesperBladeTrajectory.sample(SwordSkill.SWORD_PRISON, SwordSlot.L1, 40.0, SwordSlot.ALL_MASK, prisonAnchors, rel, live);
        check(pPlant != null, "prison planted non-null");
        Vec3d tip = pPlant.tipPosition(SwordSlot.L1.tipOffsetBlocks);
        checkNear(tip.y(), 64.0 - 0.12, 1e-4, "prison sword tip penetrates floor by exactly 0.12 blocks");
        Pose pDock = VesperBladeTrajectory.sample(SwordSkill.SWORD_PRISON, SwordSlot.L1, 84.0, SwordSlot.ALL_MASK, prisonAnchors, rel, live);
        check(pDock != null && pDock.pos().sub(live.pos()).length() < 1e-6, "prison dock matches live socket");

        // 六剑归一落点校验
        Anchors convAnchors = new Anchors(origin, 0.0, new Vec3d[6], new Vec3d[3], new Vec3d[3], new boolean[3]);
        Pose convLand = VesperBladeTrajectory.sample(SwordSkill.SWORD_CONVERGENCE, SwordSlot.R3, 75.0, SwordSlot.ALL_MASK, convAnchors, rel, live);
        check(convLand != null, "convergence landed non-null");
        checkNear(convLand.tipPosition(SwordSlot.R3.tipOffsetBlocks).y(), 64.0 - 0.12, 1e-4, "convergence tip 0.12 blocks into floor");

        // 御剑巡猎单目标校验
        Vec3d[] huntPts = new Vec3d[] { new Vec3d(15.0, 65.0, 20.0), null, null };
        Anchors huntAnchors = new Anchors(origin, 0.0, new Vec3d[6], huntPts, new Vec3d[3], new boolean[3]);
        Pose huntMid = VesperBladeTrajectory.sample(SwordSkill.SWORD_HUNT, SwordSlot.L1, 28.0, onlyL1, huntAnchors, rel, live);
        check(huntMid != null, "hunt l1 strike non-null");
        check(VesperBladeTrajectory.sample(SwordSkill.SWORD_HUNT, SwordSlot.R2, 28.0, onlyL1, huntAnchors, rel, live) == null, "hunt inactive r2 returns null");

        System.out.println("[OK] All WhiteNightRuleChecks passed!");
    }
}
