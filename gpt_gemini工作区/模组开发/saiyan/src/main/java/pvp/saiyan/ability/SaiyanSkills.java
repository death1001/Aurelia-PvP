package pvp.saiyan.ability;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pvp.saiyan.AllyCheck;
import pvp.saiyan.SaiyanAction;
import pvp.saiyan.SaiyanConfig;
import pvp.saiyan.SaiyanForm;
import pvp.saiyan.SaiyanMath;
import pvp.saiyan.SaiyanSkillId;
import pvp.saiyan.ability.SaiyanPlayerData.ActiveCast;
import pvp.saiyan.ability.SaiyanPlayerData.CastStep;
import pvp.saiyan.ability.SaiyanPlayerData.CastStep.Kind;
import pvp.saiyan.entity.DragonFistEntity;
import pvp.saiyan.entity.KiProjectileEntity;
import pvp.saiyan.network.SaiyanVfxPacket;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * 五档 × 六键（共 30 个技能）完整服务端执行器：
 *  - 统一合法性/冷却/共享族冷却校验（拒绝或无合法目标不扣冷却）
 *  - 串行连招状态机严格按服务器 tick 推进（绝不用客户端回调或 sleep）
 *  - 完整落实超三 C / 超四 C 承诺降级、前摇打断防刷锁与每目标原始伤害封顶
 */
public final class SaiyanSkills {
    private static final Random RNG = new Random();

    private SaiyanSkills() {}

    public static boolean tryCast(ServerPlayer sp, SaiyanPlayerData d, SaiyanSkillId skill) {
        if (skill == null || !d.isTransformed() || skill.form != d.form) {
            sp.displayClientMessage(Component.literal("§c当前形态无法释放该技能"), true);
            return false;
        }
        if (d.action.blocksSkillInput()) {
            sp.displayClientMessage(Component.literal("§e当前动作尚未结束"), true);
            return false;
        }

        long now = sp.level().getGameTime();
        long rem = d.cooldownRemain(skill, now);
        if (rem > 0L) {
            sp.displayClientMessage(Component.literal(String.format("§e【%s】冷却中（剩余 %.1fs）",
                    skill.displayName, rem / 20.0D)), true);
            return false;
        }

        // ── 特殊前置校验（不满足时拒绝且不扣冷却） ──
        if (skill == SaiyanSkillId.BASE_X || skill == SaiyanSkillId.SSJ1_Z) {
            if (d.isKaiokenActive(now)) {
                sp.displayClientMessage(Component.literal("§c界王拳正在生效中，无法叠加"), true);
                return false;
            }
        }
        if (skill == SaiyanSkillId.SSJ3_Z && d.isSsj3BoostActive(now)) {
            sp.displayClientMessage(Component.literal("§c极限蓄力爆气正在生效中"), true);
            return false;
        }
        if (skill == SaiyanSkillId.SSJ4_X) {
            if (d.ssj4LimitUsedThisForm) {
                sp.displayClientMessage(Component.literal("§c每次超级赛亚人 4 仅可发动一次【极限爆发】"), true);
                return false;
            }
            if (d.rageHalf < SaiyanMath.RAGE_MAX_HALF) {
                sp.displayClientMessage(Component.literal("§e发动【极限爆发】需要怒气满 100%！"), true);
                return false;
            }
        }

        // 瞬移类技能前置落点校验：无合法目标/无安全落点一律拒绝且不扣冷却
        boolean isTeleportSkill = (skill == SaiyanSkillId.BASE_Z
                || skill == SaiyanSkillId.SSJ1_R
                || skill == SaiyanSkillId.SSJ2_B
                || skill == SaiyanSkillId.SSJ3_B
                || skill == SaiyanSkillId.SSJ4_V);
        TeleportTarget tpTarget = null;
        if (isTeleportSkill) {
            tpTarget = findSafeTeleportTarget(sp, 20.0D);
            if (tpTarget == null) {
                sp.displayClientMessage(Component.literal("§e范围内无可安全瞬移的敌方目标"), true);
                return false;
            }
        }

        // ── 校验全部通过：扣冷却、执行瞬移或入队动作 ──
        if (skill.cooldownTicks() > 0) {
            d.startCooldown(skill, now, skill.cooldownTicks());
        }

        if (tpTarget != null) {
            executeTeleport(sp, tpTarget);
            if (skill == SaiyanSkillId.BASE_Z) {
                SaiyanManager.syncClassSkills(sp, d);
                SaiyanManager.broadcastSnapshot(sp, false);
                return true;
            }
        }

        if (skill == SaiyanSkillId.SSJ4_X) {
            d.ssj4LimitUsedThisForm = true;
            d.rageHalf = 0; // 满怒发动并清怒
        }

        ActiveCast cast = buildActiveCast(sp, d, skill);
        d.activeCast = cast;
        advanceNextStep(sp, d, now);
        SaiyanManager.syncClassSkills(sp, d);
        return true;
    }

    private static ActiveCast buildActiveCast(ServerPlayer sp, SaiyanPlayerData d, SaiyanSkillId skill) {
        ActiveCast cast = new ActiveCast(skill, sp.position());
        int superCharge = SaiyanConfig.superKameChargeTicks();
        int bigBangCharge = SaiyanConfig.bigBangChargeTicks();
        int genkiCharge = SaiyanConfig.genkiDamaChargeTicks();

        switch (skill) {
            case BASE_V -> {
                cast.allowMovement = true;
                cast.cancelableByMove = false;
                cast.queue.add(new CastStep(Kind.KI_BLAST, 8, 1, 12, 8.0D, 8.0D, 25.0D, 0.35D, 1.0F));
            }
            case BASE_B -> {
                cast.allowMovement = true;
                cast.cancelableByMove = false;
                cast.sharedRawCapPerTarget = 20.0D;
                cast.queue.add(new CastStep(Kind.KI_BARRAGE, 6, 40, 8, 4.0D, 20.0D, 20.0D, 0.28D, 1.0F));
            }
            case SSJ1_V -> {
                cast.allowMovement = true;
                cast.cancelableByMove = false;
                cast.sharedRawCapPerTarget = 28.0D;
                cast.queue.add(new CastStep(Kind.KI_BARRAGE, 6, 40, 8, 4.5D, 28.0D, 22.0D, 0.30D, 1.0F));
            }
            case BASE_R, SSJ1_B, SSJ1_R, SSJ2_V, SSJ2_B -> {
                cast.sharedRawCapPerTarget = 24.0D;
                cast.queue.add(new CastStep(Kind.KAMEHAMEHA, 12, 24, 16, 6.0D, 24.0D, 35.0D, 1.2D, 1.0F));
            }
            case BASE_X -> {
                cast.cancelableByMove = false;
                cast.queue.add(new CastStep(Kind.KAIOKEN, 48, 1, 4, 0.0D, 0.0D, 0.0D, 0.0D, 1.0F));
            }
            case SSJ1_Z -> {
                cast.cancelableByMove = false;
                cast.queue.add(new CastStep(Kind.KAIOKEN, 48, 1, 4, 0.0D, 0.0D, 0.0D, 0.0D, 2.0F)); // scale=2 标记超一版
            }
            case BASE_C -> {
                cast.sharedRawCapPerTarget = 30.0D;
                cast.queue.add(new CastStep(Kind.GENKI_DAMA, genkiCharge, 1, 16, 30.0D, 30.0D, 40.0D, 5.0D, 1.0F));
                sp.displayClientMessage(Component.literal("§b元气弹，开始收集能量！"), true);
            }
            case SSJ1_X -> {
                cast.sharedRawCapPerTarget = 18.0D;
                cast.queue.add(new CastStep(Kind.BIG_BANG, bigBangCharge, 1, 16, 18.0D, 18.0D, 32.0D, 1.1D, 1.0F));
            }
            case SSJ1_C, SSJ2_R, SSJ3_V, SSJ3_B, SSJ4_V -> {
                cast.sharedRawCapPerTarget = 32.0D;
                cast.queue.add(new CastStep(Kind.SUPER_KAMEHAMEHA, superCharge, 32, 16, 6.0D, 32.0D, 40.0D, 1.8D, 1.0F));
            }
            case SSJ2_Z -> {
                cast.sharedRawCapPerTarget = 16.0D;
                cast.queue.add(new CastStep(Kind.RADIAL_BURST, 80, 1, 16, 16.0D, 16.0D, 10.0D, 10.0D, 1.0F));
            }
            case SSJ2_X -> {
                cast.allowMovement = true;
                cast.cancelableByMove = false;
                cast.sharedRawCapPerTarget = 24.0D;
                cast.queue.add(new CastStep(Kind.AZURE_VOLLEY, 10, 54, 8, 5.0D, 24.0D, 28.0D, 1.1D, 1.0F));
            }
            case SSJ2_C -> {
                // 火力全开（超二）：6 段串行连招，共享上限 50 原始伤/目标
                cast.sharedRawCapPerTarget = 50.0D;
                cast.queue.add(new CastStep(Kind.KI_BARRAGE, 4, 24, 2, 4.0D, 16.0D, 22.0D, 0.28D, 1.0F));
                cast.queue.add(new CastStep(Kind.KI_BLAST, 6, 1, 4, 8.0D, 8.0D, 25.0D, 0.38D, 1.0F));
                cast.queue.add(new CastStep(Kind.BIG_BANG, 36, 1, 6, 16.0D, 16.0D, 32.0D, 1.1D, 1.0F));
                cast.queue.add(new CastStep(Kind.AZURE_VOLLEY, 6, 36, 4, 4.5D, 18.0D, 28.0D, 1.1D, 1.0F));
                cast.queue.add(new CastStep(Kind.KAMEHAMEHA, 10, 20, 6, 5.5D, 20.0D, 35.0D, 1.2D, 1.0F));
                cast.queue.add(new CastStep(Kind.SUPER_KAMEHAMEHA, 36, 28, 12, 6.0D, 28.0D, 40.0D, 1.8D, 1.0F));
                sp.displayClientMessage(Component.literal("§6火力全开！全弹连招启动！"), true);
            }
            case SSJ3_R -> {
                // 王子战法：3 段串行，共享上限 36 原始伤/目标
                cast.sharedRawCapPerTarget = 36.0D;
                cast.queue.add(new CastStep(Kind.KI_BARRAGE, 4, 24, 2, 4.0D, 16.0D, 22.0D, 0.28D, 1.0F));
                cast.queue.add(new CastStep(Kind.BIG_BANG, 36, 1, 6, 16.0D, 16.0D, 32.0D, 1.1D, 1.0F));
                cast.queue.add(new CastStep(Kind.AZURE_VOLLEY, 6, 36, 8, 5.0D, 20.0D, 28.0D, 1.1D, 1.0F));
            }
            case SSJ3_Z -> {
                cast.sharedRawCapPerTarget = 16.0D;
                cast.queue.add(new CastStep(Kind.SSJ3_LIMIT_BURST, 80, 1, 16, 16.0D, 16.0D, 10.0D, 10.0D, 1.0F));
            }
            case SSJ3_X, SSJ4_B -> {
                cast.sharedRawCapPerTarget = 18.0D;
                cast.queue.add(new CastStep(Kind.DRAGON_FIST, 40, 56, 16, 18.0D, 18.0D, 30.0D, 2.2D, 1.0F));
            }
            case SSJ3_C -> {
                // 最后一点气释放：超龟持续 3 倍（上限 48）+ 龙拳 1.5 倍；首个伤害阶段启动即承诺降超二清怒
                cast.sharedRawCapPerTarget = 75.0D;
                cast.commitDowngradeForm = SaiyanForm.SSJ2;
                cast.preDamageInterruptLockTicks = 600; // 30s 防刷锁
                cast.queue.add(new CastStep(Kind.SUPER_KAMEHAMEHA, 48, 96, 8, 6.0D, 48.0D, 44.0D, 2.1D, 1.0F));
                cast.queue.add(new CastStep(Kind.DRAGON_FIST, 36, 56, 16, 27.0D, 27.0D, 32.0D, 2.4D, 1.5F));
                sp.displayClientMessage(Component.literal("§c【最后一点气释放】倾尽全力！（释放后将退回超二并清怒）"), true);
            }
            case SSJ4_R -> {
                // 超四火力全开：5 段串行，共享上限 48 原始伤/目标
                cast.sharedRawCapPerTarget = 48.0D;
                cast.queue.add(new CastStep(Kind.KI_BARRAGE, 4, 24, 2, 4.0D, 16.0D, 22.0D, 0.28D, 1.0F));
                cast.queue.add(new CastStep(Kind.BIG_BANG, 32, 1, 6, 16.0D, 16.0D, 32.0D, 1.1D, 1.0F));
                cast.queue.add(new CastStep(Kind.KAMEHAMEHA, 10, 20, 4, 5.5D, 18.0D, 35.0D, 1.2D, 1.0F));
                cast.queue.add(new CastStep(Kind.SUPER_KAMEHAMEHA, 32, 28, 6, 6.0D, 24.0D, 40.0D, 1.8D, 1.0F));
                cast.queue.add(new CastStep(Kind.DRAGON_FIST, 24, 48, 12, 18.0D, 18.0D, 30.0D, 2.2D, 1.0F));
                sp.displayClientMessage(Component.literal("§c超四火力全开！五段终极连招启动！"), true);
            }
            case SSJ4_Z -> {
                cast.sharedRawCapPerTarget = 40.0D;
                cast.queue.add(new CastStep(Kind.KAME_10X, 60, 40, 16, 7.5D, 40.0D, 46.0D, 2.6D, 1.0F));
            }
            case SSJ4_X -> {
                cast.cancelableByMove = false;
                cast.queue.add(new CastStep(Kind.SSJ4_LIMIT_BREAK, 48, 1, 4, 0.0D, 0.0D, 0.0D, 0.0D, 1.0F));
            }
            case SSJ4_C -> {
                // 100 倍超级龟派气功：默认 80t(4s) 可配至 30s，单目标上限 60；首个伤害阶段启动即承诺退回普通清怒
                cast.sharedRawCapPerTarget = 60.0D;
                cast.commitDowngradeForm = SaiyanForm.NORMAL;
                cast.preDamageInterruptLockTicks = 1200; // 60s 防刷锁
                int beamDur = SaiyanConfig.ssj4Kame100xDurationTicks();
                cast.queue.add(new CastStep(Kind.KAME_100X, 64, beamDur, 20, 8.0D, 60.0D, 54.0D, 3.6D, 1.0F));
                sp.displayClientMessage(Component.literal("§c【100 倍超级龟派气功】终极聚能！（释放后将解除全部变身）"), true);
            }
            default -> {}
        }
        return cast;
    }

    /** 受击或明显位移打断当前可打断的施法/前摇/连招。 */
    public static void interruptCast(ServerPlayer sp, SaiyanPlayerData d, String reason) {
        ActiveCast cast = d.activeCast;
        if (cast == null) return;
        long now = sp.level().getGameTime();

        // 若已经进入超三 C / 超四 C 的首个真实伤害阶段，中断也必须执行承诺降级与清怒
        if (cast.commitDowngradeForm != null) {
            if (cast.damagePhaseCommitted) {
                sp.displayClientMessage(Component.literal("§c" + reason + "，终结技中断并触发形态代价！"), true);
                applyCommitmentDowngrade(sp, d, cast.commitDowngradeForm, now);
                return;
            } else if (cast.preDamageInterruptLockTicks > 0) {
                // 伤害前被打断：不降级但启动防刷锁
                d.startCooldown(cast.rootSkill, now, cast.preDamageInterruptLockTicks);
                sp.displayClientMessage(Component.literal("§e" + reason + "，技能取消（触发防刷冷却）"), true);
            }
        } else {
            sp.displayClientMessage(Component.literal("§e" + reason + "，技能被打断"), true);
        }

        d.clearActionToIdle(now);
        SaiyanManager.syncClassSkills(sp, d);
        SaiyanManager.broadcastSnapshot(sp, false);
    }

    public static void tickActiveCast(ServerPlayer sp, SaiyanPlayerData d, long now) {
        ActiveCast cast = d.activeCast;
        if (cast == null || cast.currentStep == null) return;

        CastStep step = cast.currentStep;
        long elapsed = now - step.stepStartTick;

        // 检查明显位移取消（仅在禁止移动的蓄力前摇期间，只转视角不取消）
        if (cast.cancelableByMove && elapsed < step.chargeTicks) {
            double movedSq = sp.position().subtract(cast.startPos).horizontalDistanceSqr();
            if (movedSq > 0.36D) { // 移动超过 0.6 格视为明显位移
                interruptCast(sp, d, "移动");
                return;
            }
        }

        // ── 阶段 1：蓄力前摇期 ──
        if (elapsed < step.chargeTicks) {
            if (step.kind == Kind.DRAGON_FIST) {
                // thunder_idle 阶段：20 格半径有效敌方引力拉扯（短时且防穿墙）
                tickDragonPull(sp, elapsed);
            }
            return;
        }

        // ── 阶段 2：释放/生效期 ──
        if (elapsed < step.chargeTicks + step.activeTicks) {
            long activeElapsed = elapsed - step.chargeTicks;
            if (!step.firedOnce) {
                step.firedOnce = true;
                // 首次进入真实伤害阶段时，锁定超三 C / 超四 C 降级承诺
                if (isDamagingStep(step.kind) && !cast.damagePhaseCommitted) {
                    cast.damagePhaseCommitted = true;
                }
                onStepReleaseStart(sp, d, cast, step, now);
            }
            tickStepActive(sp, d, cast, step, activeElapsed, now);
            return;
        }

        // ── 阶段 3：收势期结束 -> 推进下一段或结束 ──
        if (elapsed >= step.totalTicks()) {
            advanceNextStep(sp, d, now);
        }
    }

    private static boolean isDamagingStep(Kind k) {
        return k != Kind.KAIOKEN && k != Kind.SSJ4_LIMIT_BREAK;
    }

    private static void advanceNextStep(ServerPlayer sp, SaiyanPlayerData d, long now) {
        ActiveCast cast = d.activeCast;
        if (cast == null) return;

        CastStep next = cast.queue.pollFirst();
        if (next == null) {
            // 整套技能/连招完整结束
            SaiyanForm downgrade = cast.commitDowngradeForm;
            d.clearActionToIdle(now);
            if (downgrade != null && cast.damagePhaseCommitted) {
                applyCommitmentDowngrade(sp, d, downgrade, now);
            } else {
                SaiyanManager.broadcastSnapshot(sp, false);
            }
            return;
        }

        cast.currentStep = next;
        cast.startPos = sp.position();
        next.stepStartTick = now;

        d.action = cast.queue.isEmpty() ? SaiyanAction.CHARGE : SaiyanAction.COMPOSITE;
        d.animClip = clipForStep(next.kind, false);
        d.fxLayer = fxLayerForStep(d.form, next.kind);
        d.actionStartTick = now;
        d.actionEndTick = now + next.totalTicks();
        d.seq++;

        playChargeSound(sp, next.kind);
        SaiyanManager.broadcastSnapshot(sp, false);
    }

    private static void onStepReleaseStart(ServerPlayer sp, SaiyanPlayerData d, ActiveCast cast, CastStep step, long now) {
        ServerLevel sl = sp.serverLevel();
        double mult = SaiyanManager.currentTotalDamageMult(sp);

        switch (step.kind) {
            case KI_BLAST -> {
                Vec3 origin = sp.getEyePosition().add(sp.getLookAngle().scale(0.9D));
                KiProjectileEntity orb = KiProjectileEntity.create(
                        sp, KiProjectileEntity.KIND_KI_BLAST, origin, sp.getLookAngle(),
                        1.05D, step.beamRange, step.perHitRaw, step.perHitRaw,
                        0.0D, 0.36F, 0xFF45D2FF, 0xFFE8FDFF,
                        mult, cast.sharedRawCapPerTarget, cast.dealtRawByTarget);
                sl.addFreshEntity(orb);
                sl.playSound(null, sp.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9F, 1.45F);
            }
            case KI_BARRAGE -> {
                step.nextPulseTick = now;
            }
            case KAMEHAMEHA, SUPER_KAMEHAMEHA, KAME_10X, KAME_100X -> {
                step.nextPulseTick = now;
                int c1 = switch (step.kind) {
                    case KAMEHAMEHA       -> 0xFF2896FF;
                    case SUPER_KAMEHAMEHA -> 0xFF38B6FF;
                    case KAME_10X         -> 0xFFE8263A;
                    default               -> 0xFF66D8FF;
                };
                int c2 = switch (step.kind) {
                    case KAMEHAMEHA       -> 0xFFD8F6FF;
                    case SUPER_KAMEHAMEHA -> 0xFFFFD84D;
                    case KAME_10X         -> 0xFFFFC947;
                    default               -> 0xFFFFF4B8;
                };
                Vec3 eye = sp.getEyePosition().add(0, -0.15D, 0);
                Vec3 look = sp.getLookAngle().normalize();
                double actualLen = raycastBeamLength(sp, eye, look, step.beamRange);
                SaiyanVfxPacket.sendToNearby(sl, eye, new SaiyanVfxPacket(
                        SaiyanVfxPacket.VFX_BEAM, sp.getUUID(),
                        eye.x, eye.y, eye.z, look.x, look.y, look.z,
                        (float) step.beamRadius, (float) actualLen,
                        step.activeTicks, c1, c2));
                sl.playSound(null, sp.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM,
                        SoundSource.PLAYERS, step.kind == Kind.KAME_100X ? 2.0F : 1.35F,
                        step.kind == Kind.KAMEHAMEHA ? 1.15F : 0.85F);
            }
            case KAIOKEN -> {
                boolean ssj1Version = step.damageScale >= 1.5F;
                d.clearAllBuffs();
                d.kaiokenEndTick = now + (ssj1Version ? 100L : 200L);
                d.kaiokenDrainInterval = ssj1Version ? 20 : 60;
                d.kaiokenNextDrainTick = now + d.kaiokenDrainInterval;
                SaiyanManager.refreshSpeedModifiers(sp, d, now);
                sp.displayClientMessage(Component.literal(ssj1Version ? "§c超一界王拳发动！（5s）" : "§c界王拳发动！（10s）"), true);
                sl.playSound(null, sp.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 1.0F, 1.4F);
                SaiyanVfxPacket.sendToNearby(sl, sp.position(), new SaiyanVfxPacket(
                        SaiyanVfxPacket.VFX_ASCEND_BURST, sp.getUUID(),
                        sp.getX(), sp.getY(), sp.getZ(), 0, 1, 0,
                        2.6F, 4.0F, 18, 0xFFE62638, 0xFFFF9A78));
                SaiyanManager.broadcastSnapshot(sp, false);
            }
            case GENKI_DAMA -> {
                Vec3 origin = sp.getEyePosition().add(0, 4.8D, 0).add(sp.getLookAngle().scale(2.5D));
                KiProjectileEntity orb = KiProjectileEntity.create(
                        sp, KiProjectileEntity.KIND_GENKI_DAMA, origin, sp.getLookAngle(),
                        0.18D, step.beamRange, 30.0D, 8.0D,
                        14.0D, 4.8F, 0xFF33A6FF, 0xFFEAFBFF,
                        mult, cast.sharedRawCapPerTarget, cast.dealtRawByTarget);
                sl.addFreshEntity(orb);
                sp.displayClientMessage(Component.literal("§b元气弹完成！发射！"), true);
                sl.playSound(null, sp.blockPosition(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.6F, 0.65F);
            }
            case BIG_BANG -> {
                // 在释放帧按施法者前方掌心球心位置生成独立飞行投射物，避免连人物模型一起飞出
                Vec3 origin = sp.getEyePosition().add(sp.getLookAngle().scale(1.6D));
                KiProjectileEntity orb = KiProjectileEntity.create(
                        sp, KiProjectileEntity.KIND_BIG_BANG, origin, sp.getLookAngle(),
                        1.15D, step.beamRange, 18.0D, 6.0D,
                        5.0D, 1.15F, 0xFF38AEFF, 0xFFF2FCFF,
                        mult, cast.sharedRawCapPerTarget, cast.dealtRawByTarget);
                sl.addFreshEntity(orb);
                // 发射瞬间撤除跟随掌心的 fx_palm_sun 层，避免内嵌球与飞行球同时存在
                d.fxLayer = SaiyanAction.FX_NONE;
                SaiyanManager.broadcastSnapshot(sp, false);
                sl.playSound(null, sp.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.4F, 0.75F);
            }
            case RADIAL_BURST, SSJ3_LIMIT_BURST -> {
                executeRadialBurst(sp, cast, step, mult);
                if (step.kind == Kind.SSJ3_LIMIT_BURST) {
                    d.clearAllBuffs();
                    d.ssj3BoostEndTick = now + 200L; // 10s 强化
                    SaiyanManager.refreshSpeedModifiers(sp, d, now);
                    sp.displayClientMessage(Component.literal("§e极限蓄力爆气！10 秒全面强化！"), true);
                    SaiyanManager.broadcastSnapshot(sp, false);
                }
            }
            case AZURE_VOLLEY -> {
                step.nextPulseTick = now;
            }
            case DRAGON_FIST -> {
                // 蓄力 thunder_idle 结束，切 dragon_fist 动作并于末段释放独立神龙实体
                d.animClip = SaiyanAction.CLIP_DRAGON_FIST;
                d.action = SaiyanAction.RELEASE;
                d.seq++;
                SaiyanManager.broadcastSnapshot(sp, false);
                sl.playSound(null, sp.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 1.5F, 1.05F);
            }
            case SSJ4_LIMIT_BREAK -> {
                d.clearAllBuffs();
                d.ssj4LimitEndTick = now + SaiyanConfig.ssj4LimitBreakMaxTicks();
                SaiyanManager.refreshSpeedModifiers(sp, d, now);
                sp.displayClientMessage(Component.literal("§c【超级赛亚人 4 · 极限爆发】冲天红焰觉醒！"), true);
                sl.playSound(null, sp.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 1.3F, 1.25F);
                SaiyanVfxPacket.sendToNearby(sl, sp.position(), new SaiyanVfxPacket(
                        SaiyanVfxPacket.VFX_ASCEND_BURST, sp.getUUID(),
                        sp.getX(), sp.getY(), sp.getZ(), 0, 1, 0,
                        4.2F, 7.0F, 30, 0xFFD91E2A, 0xFFFF8866));
                SaiyanManager.broadcastSnapshot(sp, false);
            }
        }
    }

    private static void tickStepActive(ServerPlayer sp, SaiyanPlayerData d, ActiveCast cast, CastStep step,
                                       long activeElapsed, long now) {
        ServerLevel sl = sp.serverLevel();
        double mult = SaiyanManager.currentTotalDamageMult(sp);

        switch (step.kind) {
            case KI_BARRAGE -> {
                // 基础 B / 超一 V 支持按住连发最多 8 发，单击仅 1 发；连招内自动连发 5 发
                boolean inComposite = !cast.queue.isEmpty() || cast.rootSkill == SaiyanSkillId.SSJ2_C
                        || cast.rootSkill == SaiyanSkillId.SSJ3_R || cast.rootSkill == SaiyanSkillId.SSJ4_R;
                int maxShots = inComposite ? 5 : 8;
                if (now >= step.nextPulseTick && step.firedCount < maxShots) {
                    if (step.firedCount > 0 && !inComposite && !d.barrageHeld) {
                        // 玩家已松开按键：结束连射进入短收势
                        step.stepStartTick = now - step.chargeTicks - step.activeTicks;
                        return;
                    }
                    step.firedCount++;
                    step.nextPulseTick = now + 5L;
                    Vec3 dir = spreadDirection(sp.getLookAngle(), 6.0D);
                    Vec3 origin = sp.getEyePosition().add(dir.scale(0.8D));
                    boolean blue = d.form.level >= SaiyanForm.SSJ1.level;
                    KiProjectileEntity orb = KiProjectileEntity.create(
                            sp, KiProjectileEntity.KIND_BARRAGE, origin, dir,
                            1.10D, step.beamRange, step.perHitRaw, step.perHitRaw,
                            0.0D, 0.28F,
                            blue ? 0xFF288CFF : 0xFF55D5FF,
                            blue ? 0xFFC8ECFF : 0xFFFFF4C2,
                            mult, Math.min(step.targetRawCap, cast.sharedRawCapPerTarget), cast.dealtRawByTarget);
                    sl.addFreshEntity(orb);
                    sl.playSound(null, sp.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.65F, 1.55F + RNG.nextFloat() * 0.2F);
                }
            }
            case KAMEHAMEHA, SUPER_KAMEHAMEHA, KAME_10X, KAME_100X -> {
                if (now >= step.nextPulseTick) {
                    step.nextPulseTick = now + 4L;
                    executeBeamPulse(sp, cast, step, mult);
                }
            }
            case AZURE_VOLLEY -> {
                if (now >= step.nextPulseTick && step.firedCount < 8) {
                    step.firedCount++;
                    step.nextPulseTick = now + 6L;
                    executeAzureVolleyBolt(sp, cast, step, mult);
                }
            }
            case DRAGON_FIST -> {
                // 在 dragon_fist 末段（约第 34 tick）释放独立神龙实体
                if (step.firedCount == 0 && activeElapsed >= 34) {
                    step.firedCount = 1;
                    Vec3 look = sp.getLookAngle().normalize();
                    Vec3 origin = sp.getEyePosition().add(look.scale(1.5D));
                    DragonFistEntity dragon = DragonFistEntity.create(
                            sp, origin, look, step.perHitRaw, mult,
                            Math.min(step.targetRawCap, cast.sharedRawCapPerTarget), cast.dealtRawByTarget);
                    sl.addFreshEntity(dragon);
                    sl.playSound(null, sp.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.5F, 0.9F);
                }
            }
            default -> {}
        }
    }

    private static void executeBeamPulse(ServerPlayer sp, ActiveCast cast, CastStep step, double mult) {
        ServerLevel sl = sp.serverLevel();
        Vec3 eye = sp.getEyePosition().add(0, -0.15D, 0);
        Vec3 dir = sp.getLookAngle().normalize();
        double actualLen = raycastBeamLength(sp, eye, dir, step.beamRange);
        Vec3 end = eye.add(dir.scale(actualLen));

        AABB sweep = new AABB(eye, end).inflate(step.beamRadius + 0.6D);
        List<LivingEntity> candidates = sl.getEntitiesOfClass(LivingEntity.class, sweep,
                e -> !AllyCheck.isFriendly(sp, e));

        for (LivingEntity target : candidates) {
            Vec3 center = target.position().add(0, target.getBbHeight() * 0.5D, 0);
            double proj = center.subtract(eye).dot(dir);
            if (proj < 0.0D || proj > actualLen + 0.8D) continue;
            Vec3 closest = eye.add(dir.scale(proj));
            double perpDist = center.distanceTo(closest);
            if (perpDist > step.beamRadius + target.getBbWidth() * 0.5D) continue;

            double stepDealt = step.stepRawByTarget.getOrDefault(target.getUUID(), 0.0D);
            double castDealt = cast.dealtRawByTarget.getOrDefault(target.getUUID(), 0.0D);
            double allowStep = SaiyanMath.clampRawAccumulatedDamage(stepDealt, step.perHitRaw, step.targetRawCap);
            double allowCast = SaiyanMath.clampRawAccumulatedDamage(castDealt, allowStep, cast.sharedRawCapPerTarget);
            if (allowCast <= 0.001D) continue;

            if (SaiyanManager.dealSkillDamage(sp, target, (float) (allowCast * mult), true)) {
                step.stepRawByTarget.put(target.getUUID(), stepDealt + allowCast);
                cast.dealtRawByTarget.put(target.getUUID(), castDealt + allowCast);
                target.setDeltaMovement(dir.x * 0.32D, 0.08D, dir.z * 0.32D);
                target.hurtMarked = true;
            }
        }
    }

    private static void executeRadialBurst(ServerPlayer sp, ActiveCast cast, CastStep step, double mult) {
        ServerLevel sl = sp.serverLevel();
        Vec3 center = sp.position().add(0, 1.0D, 0);
        double radius = step.beamRange;
        AABB box = sp.getBoundingBox().inflate(radius, 5.0D, radius);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> !AllyCheck.isFriendly(sp, e) && e.position().distanceTo(sp.position()) <= radius);

        for (LivingEntity victim : victims) {
            // 视线遮挡校验
            BlockHitResult blockHit = sl.clip(new ClipContext(
                    center, victim.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
            if (blockHit.getType() == HitResult.Type.BLOCK) continue;

            double castDealt = cast.dealtRawByTarget.getOrDefault(victim.getUUID(), 0.0D);
            double allow = SaiyanMath.clampRawAccumulatedDamage(castDealt, step.perHitRaw, cast.sharedRawCapPerTarget);
            if (allow <= 0.001D) continue;
            if (SaiyanManager.dealSkillDamage(sp, victim, (float) (allow * mult), true)) {
                cast.dealtRawByTarget.put(victim.getUUID(), castDealt + allow);
                Vec3 away = victim.position().subtract(sp.position());
                if (away.lengthSqr() > 1.0e-4D) away = away.normalize();
                victim.setDeltaMovement(away.x * 1.25D, 0.55D, away.z * 1.25D);
                victim.hurtMarked = true;
            }
        }

        sl.playSound(null, sp.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.5F, 0.9F);
        SaiyanVfxPacket.sendToNearby(sl, center, new SaiyanVfxPacket(
                SaiyanVfxPacket.VFX_RADIAL_BURST, sp.getUUID(),
                center.x, center.y, center.z, 0, 1, 0,
                (float) radius, 0.0F, 20, 0xFFFFD84D, 0xFFFFFFCC));
    }

    private static void executeAzureVolleyBolt(ServerPlayer sp, ActiveCast cast, CastStep step, double mult) {
        ServerLevel sl = sp.serverLevel();
        Vec3 eye = sp.getEyePosition();
        Vec3 dir = spreadDirection(sp.getLookAngle(), 8.0D);
        double actualLen = raycastBeamLength(sp, eye, dir, step.beamRange);
        Vec3 end = eye.add(dir.scale(actualLen));

        AABB sweep = new AABB(eye, end).inflate(step.beamRadius);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, sweep,
                e -> !AllyCheck.isFriendly(sp, e));
        for (LivingEntity target : victims) {
            Vec3 c = target.position().add(0, target.getBbHeight() * 0.5D, 0);
            double proj = c.subtract(eye).dot(dir);
            if (proj < 0.0D || proj > actualLen + 0.6D) continue;
            if (c.distanceTo(eye.add(dir.scale(proj))) > step.beamRadius + 0.5D) continue;

            double stepDealt = step.stepRawByTarget.getOrDefault(target.getUUID(), 0.0D);
            double castDealt = cast.dealtRawByTarget.getOrDefault(target.getUUID(), 0.0D);
            double allow = SaiyanMath.clampRawAccumulatedDamage(castDealt,
                    SaiyanMath.clampRawAccumulatedDamage(stepDealt, step.perHitRaw, step.targetRawCap),
                    cast.sharedRawCapPerTarget);
            if (allow <= 0.001D) continue;
            if (SaiyanManager.dealSkillDamage(sp, target, (float) (allow * mult), true)) {
                step.stepRawByTarget.put(target.getUUID(), stepDealt + allow);
                cast.dealtRawByTarget.put(target.getUUID(), castDealt + allow);
            }
        }

        sl.playSound(null, sp.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.7F, 1.45F);
        SaiyanVfxPacket.sendToNearby(sl, eye, new SaiyanVfxPacket(
                SaiyanVfxPacket.VFX_AZURE_BOLT, sp.getUUID(),
                eye.x, eye.y - 0.1D, eye.z, dir.x, dir.y, dir.z,
                0.45F, (float) actualLen, 8, 0xFF35B8FF, 0xFFE6FAFF));
    }

    private static void tickDragonPull(ServerPlayer sp, long elapsed) {
        ServerLevel sl = sp.serverLevel();
        Vec3 center = sp.position().add(0, 1.0D, 0);
        AABB box = sp.getBoundingBox().inflate(20.0D, 10.0D, 20.0D);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> !AllyCheck.isFriendly(sp, e) && e.position().distanceToSqr(sp.position()) <= 400.0D);
        for (LivingEntity v : victims) {
            // 仅对有视线、未隔墙的有效敌人施加温和速度牵引（不强制穿墙传送）
            BlockHitResult hit = sl.clip(new ClipContext(center, v.getEyePosition(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
            if (hit.getType() == HitResult.Type.BLOCK) continue;
            Vec3 toCenter = center.subtract(v.position());
            double dist = toCenter.length();
            if (dist < 2.2D) continue;
            Vec3 pull = toCenter.normalize().scale(0.22D);
            v.setDeltaMovement(v.getDeltaMovement().scale(0.65D).add(pull.x, Math.min(0.15D, pull.y), pull.z));
            v.hurtMarked = true;
        }
        if (elapsed % 8 == 0) {
            SaiyanVfxPacket.sendToNearby(sl, center, new SaiyanVfxPacket(
                    SaiyanVfxPacket.VFX_GRAVITY_PULL, sp.getUUID(),
                    center.x, center.y, center.z, 0, 1, 0,
                    8.0F, 0.0F, 10, 0xFFFFD84D, 0xFFFFFFFF));
        }
    }

    private static void applyCommitmentDowngrade(ServerPlayer sp, SaiyanPlayerData d, SaiyanForm target, long now) {
        if (target == SaiyanForm.NORMAL) {
            SaiyanManager.forceResetToNormal(sp, false);
            sp.displayClientMessage(Component.literal("§c能量耗尽，已退出全部赛亚人形态并清零怒气！"), true);
        } else {
            SaiyanManager.commitForm(sp, d, target, now, true);
            sp.displayClientMessage(Component.literal("§e力量耗尽，形态退回【" + target.displayName + "】并清零怒气！"), true);
        }
    }

    // ── 瞬间移动安全落点校验 ──

    public record TeleportTarget(LivingEntity target, Vec3 destination, float newYaw) {}

    public static TeleportTarget findSafeTeleportTarget(ServerPlayer sp, double range) {
        ServerLevel sl = sp.serverLevel();
        AABB box = sp.getBoundingBox().inflate(range);
        // 优先检索同维度合法敌方玩家；单人测试若无敌方玩家则允许回退到同维度合法敌对生物
        List<ServerPlayer> enemyPlayers = sl.getEntitiesOfClass(ServerPlayer.class, box,
                e -> !AllyCheck.isFriendly(sp, e) && e.position().distanceToSqr(sp.position()) <= range * range);
        enemyPlayers.sort(Comparator.comparingDouble(e -> e.distanceToSqr(sp)));

        for (ServerPlayer foe : enemyPlayers) {
            Optional<Vec3> safe = computeSafeBehindPos(sl, foe);
            if (safe.isPresent()) {
                Vec3 dst = safe.get();
                return new TeleportTarget(foe, dst, SaiyanMath.yawFacing(dst.x, dst.z, foe.getX(), foe.getZ()));
            }
        }

        if (SaiyanConfig.rageAllowNonPlayerMobs()) {
            List<LivingEntity> mobs = sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> !(e instanceof ServerPlayer) && !AllyCheck.isFriendly(sp, e)
                            && e.position().distanceToSqr(sp.position()) <= range * range);
            mobs.sort(Comparator.comparingDouble(e -> e.distanceToSqr(sp)));
            for (LivingEntity mob : mobs) {
                Optional<Vec3> safe = computeSafeBehindPos(sl, mob);
                if (safe.isPresent()) {
                    Vec3 dst = safe.get();
                    return new TeleportTarget(mob, dst, SaiyanMath.yawFacing(dst.x, dst.z, mob.getX(), mob.getZ()));
                }
            }
        }
        return null;
    }

    private static Optional<Vec3> computeSafeBehindPos(ServerLevel sl, LivingEntity target) {
        double[] off = SaiyanMath.behindOffsetXZ(target.getYRot(), 1.5D);
        double tx = target.getX() + off[0];
        double ty = target.getY();
        double tz = target.getZ() + off[1];

        for (int dy : new int[] { 0, 1 }) {
            Vec3 candidate = new Vec3(tx, ty + dy, tz);
            if (isSafeStandPosition(sl, candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    public static boolean isSafeStandPosition(ServerLevel sl, Vec3 pos) {
        BlockPos feet = BlockPos.containing(pos.x, pos.y, pos.z);
        BlockPos head = feet.above();
        BlockPos below = feet.below();

        if (!sl.getWorldBorder().isWithinBounds(feet)) return false;
        if (!sl.isLoaded(feet)) return false;
        if (feet.getY() < sl.getMinBuildHeight() + 1 || head.getY() >= sl.getMaxBuildHeight()) return false;

        BlockState feetSt = sl.getBlockState(feet);
        BlockState headSt = sl.getBlockState(head);
        BlockState belowSt = sl.getBlockState(below);

        if (feetSt.blocksMotion() || headSt.blocksMotion()) return false;
        if (!feetSt.getFluidState().isEmpty() || !headSt.getFluidState().isEmpty()) return false;
        if (!belowSt.getFluidState().isEmpty() && belowSt.getFluidState().isSource()) return false;
        return belowSt.blocksMotion() || sl.getBlockState(below.below()).blocksMotion();
    }

    private static void executeTeleport(ServerPlayer sp, TeleportTarget tp) {
        ServerLevel sl = sp.serverLevel();
        Vec3 from = sp.position().add(0, 1.0D, 0);
        Vec3 to = tp.destination();

        SaiyanVfxPacket.sendToNearby(sl, from, new SaiyanVfxPacket(
                SaiyanVfxPacket.VFX_TELEPORT, sp.getUUID(),
                from.x, from.y, from.z, to.x, to.y + 1.0D, to.z,
                1.4F, 0.0F, 12, 0xFFFFFFFF, 0xFFB8E8FF));

        sp.teleportTo(sl, to.x, to.y, to.z, tp.newYaw(), 0.0F);
        sp.resetFallDistance();
        sl.playSound(null, sp.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.05F, 1.35F);
    }

    private static double raycastBeamLength(ServerPlayer sp, Vec3 start, Vec3 dir, double maxRange) {
        Vec3 end = start.add(dir.scale(maxRange));
        BlockHitResult hit = sp.level().clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return Math.max(1.0D, hit.getLocation().distanceTo(start));
        }
        return maxRange;
    }

    private static Vec3 spreadDirection(Vec3 baseDir, double maxDeg) {
        Vec3 d = baseDir.normalize();
        double rad = Math.toRadians(maxDeg);
        double dx = (RNG.nextDouble() * 2.0D - 1.0D) * rad;
        double dy = (RNG.nextDouble() * 2.0D - 1.0D) * rad;
        double dz = (RNG.nextDouble() * 2.0D - 1.0D) * rad;
        return d.add(dx, dy, dz).normalize();
    }

    private static String clipForStep(Kind kind, boolean releasePhase) {
        return switch (kind) {
            case KI_BLAST         -> SaiyanAction.CLIP_KI_BLAST;
            case KI_BARRAGE       -> SaiyanAction.CLIP_KI_BARRAGE;
            case KAMEHAMEHA       -> SaiyanAction.CLIP_KAMEHAMEHA;
            case SUPER_KAMEHAMEHA, KAME_10X, KAME_100X -> SaiyanAction.CLIP_SUPER_KAMEHAMEHA;
            case KAIOKEN, SSJ4_LIMIT_BREAK -> SaiyanAction.CLIP_KAIOKEN;
            case GENKI_DAMA       -> SaiyanAction.CLIP_GENKI_DAMA;
            case BIG_BANG         -> SaiyanAction.CLIP_PALM_SUN;
            case RADIAL_BURST, SSJ3_LIMIT_BURST -> SaiyanAction.CLIP_SSJ2_RADIAL_BURST;
            case AZURE_VOLLEY     -> SaiyanAction.CLIP_AZURE_VOLLEY;
            case DRAGON_FIST      -> releasePhase ? SaiyanAction.CLIP_DRAGON_FIST : SaiyanAction.CLIP_THUNDER_IDLE;
        };
    }

    private static int fxLayerForStep(SaiyanForm form, Kind kind) {
        return switch (kind) {
            case BIG_BANG -> SaiyanAction.FX_PALM_SUN;
            case RADIAL_BURST, SSJ3_LIMIT_BURST -> form.needsExternalRadialBurstFx()
                    ? SaiyanAction.FX_SSJ2_RADIAL_BURST : SaiyanAction.FX_NONE;
            case AZURE_VOLLEY -> form.needsExternalAzureVolleyFx()
                    ? SaiyanAction.FX_AZURE_VOLLEY : SaiyanAction.FX_NONE;
            default -> SaiyanAction.FX_NONE;
        };
    }

    private static void playChargeSound(ServerPlayer sp, Kind kind) {
        ServerLevel sl = sp.serverLevel();
        switch (kind) {
            case KAMEHAMEHA, SUPER_KAMEHAMEHA, KAME_10X, KAME_100X, GENKI_DAMA, BIG_BANG ->
                    sl.playSound(null, sp.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.9F, 1.25F);
            case DRAGON_FIST ->
                    sl.playSound(null, sp.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.95F, 1.3F);
            default -> {}
        }
    }
}
