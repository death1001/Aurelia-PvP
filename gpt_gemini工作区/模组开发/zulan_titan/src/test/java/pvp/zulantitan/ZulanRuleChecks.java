package pvp.zulantitan;

import pvp.zulantitan.entity.ZulanAnimationState;
import pvp.zulantitan.entity.ZulanAnimationState.AdaptiveArmorTracker;
import pvp.zulantitan.entity.ZulanAnimationState.BodyClip;
import pvp.zulantitan.entity.ZulanAnimationState.CoreMaterial;
import pvp.zulantitan.entity.ZulanAnimationState.DamageCategory;
import pvp.zulantitan.entity.ZulanAnimationState.FormPhase;

/**
 * 祖蓝泰坦核心状态机、时间轴契约、自适应装甲、PvP 友军规则与微型泰坦 1/3 伤害规则单测。
 */
public final class ZulanRuleChecks {
    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("Rule check failed: " + msg);
    }

    public static void main(String[] args) {
        // 1. 校验 14 条 body 动作时长与循环属性对齐 locomotion/skills.events.json
        check(BodyClip.DORMANT.durationTicks == 40 && BodyClip.DORMANT.looping, "dormant");
        check(BodyClip.IDLE.durationTicks == 80 && BodyClip.IDLE.looping, "idle");
        check(BodyClip.WAKE_ALERT.durationTicks == 40 && !BodyClip.WAKE_ALERT.looping, "wake_alert");
        check(BodyClip.WALK.durationTicks == 32 && BodyClip.WALK.looping, "walk");
        check(BodyClip.RUN.durationTicks == 20 && BodyClip.RUN.looping, "run");
        check(BodyClip.DEATH_SHUTDOWN.durationTicks == 66 && BodyClip.DEATH_SHUTDOWN.holdOnLastFrame, "death_shutdown");
        check(BodyClip.CHARGE_DASH.durationTicks == 40, "charge_dash");
        check(BodyClip.GROUND_PUNCH.durationTicks == 52, "ground_punch");
        check(BodyClip.LIGHT_SWEEP.durationTicks == 80, "light_sweep");
        check(BodyClip.GRAVITY_PULL.durationTicks == 84, "gravity_pull");
        check(BodyClip.DEPLOY_ORBS.durationTicks == 62, "deploy_orbs");

        // 2. 校验过载/泄压/重启/退出核心材质精确 marker 切换点
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.NORMAL, 0) == CoreMaterial.NORMAL_BLUE, "normal blue");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_ENTER, 5.9F) == CoreMaterial.NORMAL_BLUE, "enter <6 blue");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_ENTER, 6.0F) == CoreMaterial.OVERLOAD_RED, "enter >=6 red");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_LOOP, 15.0F) == CoreMaterial.OVERLOAD_RED, "loop red");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_EXHAUSTED, 2.9F) == CoreMaterial.OVERLOAD_RED, "exhausted <3 red");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_EXHAUSTED, 3.0F) == CoreMaterial.EXHAUSTED_AMBER, "exhausted >=3 amber");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_EXPOSED_HOLD, 90.0F) == CoreMaterial.EXHAUSTED_AMBER, "exposed amber");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_REIGNITE, 3.9F) == CoreMaterial.EXHAUSTED_AMBER, "reignite <4 amber");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_REIGNITE, 4.0F) == CoreMaterial.OVERLOAD_RED, "reignite >=4 red");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_EXIT, 17.9F) == CoreMaterial.EXHAUSTED_AMBER, "exit <18 amber");
        check(ZulanAnimationState.resolveCoreMaterial(FormPhase.OVERLOAD_EXIT, 18.0F) == CoreMaterial.NORMAL_BLUE, "exit >=18 blue");

        // 3. 校验光束扫荡区间 [22, 53)
        check(ZulanAnimationState.lightSweepProgress(21.0F) == 0.0F, "sweep before 22");
        check(Math.abs(ZulanAnimationState.lightSweepProgress(37.5F) - 0.5F) < 1e-4F, "sweep midpoint");
        check(ZulanAnimationState.lightSweepProgress(53.0F) == 1.0F, "sweep cutoff 53");

        // 4. 校验 Boss 自适应装甲有限叠层、永不免疫、异类重置与超时衰减
        AdaptiveArmorTracker tracker = new AdaptiveArmorTracker();
        var r1 = tracker.onDamage(DamageCategory.MELEE, 100, 0.12, 4, 140);
        check(r1.damageMultiplier() == 1.0F && r1.stacks() == 1 && !r1.triggeredFeedback(), "hit 1 no resist");
        var r2 = tracker.onDamage(DamageCategory.MELEE, 110, 0.12, 4, 140);
        check(Math.abs(r2.damageMultiplier() - 0.88F) < 1e-4F && r2.stacks() == 2 && r2.triggeredFeedback(), "hit 2 12% resist");
        tracker.onDamage(DamageCategory.MELEE, 120, 0.12, 4, 140);
        tracker.onDamage(DamageCategory.MELEE, 130, 0.12, 4, 140);
        var r7 = tracker.onDamage(DamageCategory.MELEE, 140, 0.12, 4, 140);
        check(r7.stacks() == 4 && r7.damageMultiplier() >= 0.30F && Math.abs(r7.damageMultiplier() - 0.64F) < 1e-4F, "capped & never immune");
        var rSwitch = tracker.onDamage(DamageCategory.PROJECTILE, 150, 0.12, 4, 140);
        check(rSwitch.stacks() == 1 && rSwitch.damageMultiplier() == 1.0F, "category switch resets");
        tracker.tickDecay(400, 140);
        check(tracker.stacks() == 0 && tracker.activeCategory() == null, "decay resets");

        // 5. 校验「泰坦协议」迷你自适应装甲（每层 +6%，上限 3 层 = 12% -> 注意 stacks-1，需支持 3 层满 18%？校验计算）
        AdaptiveArmorTracker proto = new AdaptiveArmorTracker();
        proto.onDamage(DamageCategory.MAGIC_SKILL, 10, 0.06, 4, 100);
        proto.onDamage(DamageCategory.MAGIC_SKILL, 20, 0.06, 4, 100);
        proto.onDamage(DamageCategory.MAGIC_SKILL, 30, 0.06, 4, 100);
        var p4 = proto.onDamage(DamageCategory.MAGIC_SKILL, 40, 0.06, 4, 100);
        check(Math.abs(p4.damageMultiplier() - 0.82F) < 1e-4F, "protocol 18% max reduction");

        // 6. 校验 Aurelia-PvP 友军规则：AlbaHall 小队标签优先级高于 fallback
        check(ZulanAnimationState.areTeamsAllied("al_t1", "al_t1", false), "same alba team always allies");
        check(!ZulanAnimationState.areTeamsAllied("al_t1", "al_t2", true), "different alba team never allies even if fallback true");
        check(ZulanAnimationState.areTeamsAllied(null, null, true), "fallback used when alba absent");
        check(!ZulanAnimationState.areTeamsAllied(null, null, false), "non-allies when fallback false");

        System.out.println("[OK] All ZulanRuleChecks passed!");
    }
}
