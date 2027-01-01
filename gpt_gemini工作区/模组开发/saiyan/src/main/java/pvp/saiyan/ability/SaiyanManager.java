package pvp.saiyan.ability;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.OverrideLoadout;
import pvp.classskills.ClassSkillsAPI.OverrideSlot;
import pvp.saiyan.AllyCheck;
import pvp.saiyan.SaiyanAction;
import pvp.saiyan.SaiyanConfig;
import pvp.saiyan.SaiyanForm;
import pvp.saiyan.SaiyanMath;
import pvp.saiyan.SaiyanMod;
import pvp.saiyan.SaiyanSkillId;
import pvp.saiyan.client.ClientSaiyanState;
import pvp.saiyan.item.SaiyanMorphStorage;
import pvp.saiyan.item.SaiyanMorpherItem;
import pvp.saiyan.network.ModPackets;
import pvp.saiyan.network.SaiyanActionRequestPacket;
import pvp.saiyan.network.SaiyanStatePacket;
import pvp.saiyan.network.SaiyanVfxPacket;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 赛亚人五形态核心服务端状态机：
 *  - 管理变身/进阶/解除、怒气半点存储与脱战衰减、稳定 UUID 属性修饰符、限时飞行、三连普攻与 ClassSkillsAPI 同步
 *  - 所有伤害、冷却、形态切换严格由服务端裁定，仅状态变化时同步快照给客户端
 */
@Mod.EventBusSubscriber(modid = SaiyanMod.MODID)
public final class SaiyanManager {
    private static final String CLASS_OVERRIDE_ID = "saiyan_form";

    // 稳定属性修饰符 UUID（切形态先移除旧修饰符再安装新修饰符，绝不叠层）
    private static final UUID MOD_SPEED_FORM_UUID  = UUID.fromString("91a7c4d0-6f2b-4a8e-9b11-202612260001");
    private static final UUID MOD_SPEED_BOOST_UUID = UUID.fromString("91a7c4d0-6f2b-4a8e-9b11-202612260002");

    private static final int INITIAL_TRANSFORM_TICKS = 20;
    private static final int ASCEND_ANIM_TICKS = 64;
    private static final int UNTRANSFORM_TICKS = 20;
    private static final int COMBO_TOTAL_TICKS = 27;

    private static final Map<UUID, SaiyanPlayerData> PLAYERS = new HashMap<>();
    /** 正在由赛亚人技能/三连直接触发的伤害标记（避免 CombatEvents 重复再乘一次倍率）。 */
    private static final ThreadLocal<Boolean> INTERNAL_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private SaiyanManager() {}

    public static void clearAll() {
        PLAYERS.clear();
    }

    public static SaiyanPlayerData getData(Player p) {
        return PLAYERS.computeIfAbsent(p.getUUID(), k -> new SaiyanPlayerData());
    }

    public static SaiyanPlayerData getDataIfPresent(UUID id) {
        return PLAYERS.get(id);
    }

    public static boolean isTransformed(Player p) {
        if (p == null) return false;
        if (!p.level().isClientSide) {
            SaiyanPlayerData d = PLAYERS.get(p.getUUID());
            return d != null && d.isTransformed();
        }
        Boolean v = DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                () -> () -> ClientSaiyanState.isTransformed(p.getUUID()));
        return Boolean.TRUE.equals(v);
    }

    public static boolean isWeaponLocked(Player p) {
        if (p == null) return false;
        if (!p.level().isClientSide) {
            SaiyanPlayerData d = PLAYERS.get(p.getUUID());
            return d != null && d.isLocked();
        }
        Boolean v = DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                () -> () -> ClientSaiyanState.isLocked(p.getUUID()));
        return Boolean.TRUE.equals(v);
    }

    public static int getLockedSlot(Player p) {
        if (p == null) return -1;
        if (!p.level().isClientSide) {
            SaiyanPlayerData d = PLAYERS.get(p.getUUID());
            return d != null ? d.lockedSlot : -1;
        }
        Integer v = DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                () -> () -> ClientSaiyanState.getLockedSlot(p.getUUID()));
        return v != null ? v : -1;
    }

    public static boolean isInternalSkillDamage() {
        return Boolean.TRUE.equals(INTERNAL_DAMAGE.get());
    }

    /** 统一技能/普攻伤害出口（已施加倍率上限，同时标记 INTERNAL_DAMAGE 防止重复乘算，并按实扣血产怒）。 */
    public static boolean dealSkillDamage(ServerPlayer caster, LivingEntity target, float amount) {
        if (caster == null || target == null || amount <= 0.0F || AllyCheck.isFriendly(caster, target)) {
            return false;
        }
        float before = target.getHealth() + target.getAbsorptionAmount();
        boolean hurt;
        INTERNAL_DAMAGE.set(Boolean.TRUE);
        try {
            hurt = target.hurt(caster.damageSources().playerAttack(caster), SaiyanMath.outgoing(amount));
        } finally {
            INTERNAL_DAMAGE.set(Boolean.FALSE);
        }
        if (hurt) {
            float after = target.getHealth() + target.getAbsorptionAmount();
            float actual = Math.max(0.0F, before - after);
            if (actual > 0.0F) {
                onValidCombatDamageDealt(caster, target, actual);
            }
        }
        return hurt;
    }

    public static double currentTotalDamageMult(ServerPlayer sp) {
        SaiyanPlayerData d = getData(sp);
        if (!d.isTransformed()) return 1.0D;
        long now = sp.level().getGameTime();
        return SaiyanMath.computeTotalDamageMult(d.form, d.activeBoostDamageMult(now), SaiyanConfig.maxTotalDamageMult());
    }

    public static double currentDamageReduction(ServerPlayer sp) {
        SaiyanPlayerData d = getData(sp);
        if (!d.isTransformed()) return 0.0D;
        long now = sp.level().getGameTime();
        return SaiyanMath.computeDamageReduction(d.form, d.activeBoostDamageReduction(now), SaiyanConfig.maxTotalDamageReduction());
    }

    // ── 变身 / 进阶 / 解除变身入口 ──

    public static void requestTransformOrAscend(ServerPlayer sp, InteractionHand hand) {
        if (!sp.isAlive() || sp.isSpectator()) return;
        SaiyanPlayerData d = getData(sp);
        long now = sp.level().getGameTime();

        if (d.action.blocksSkillInput()) {
            sp.displayClientMessage(Component.literal("§e当前动作尚未结束，无法操作变身器"), true);
            return;
        }

        // 1. 普通形态 -> 基础赛亚人（前摇 20 tick）
        if (!d.isTransformed()) {
            if (!ClassSkillsAPI.canActivateForm(sp, "saiyan")) return;
            UUID token = UUID.randomUUID();
            ItemStack source = sp.getItemInHand(hand);
            if (!(source.getItem() instanceof SaiyanMorpherItem) || source.getCount() != 1 || SaiyanMorphStorage.locked(source)) return;
            int slot = SaiyanMorphStorage.lockAndStash(sp, token, sp.getInventory().selected, hand == InteractionHand.OFF_HAND);
            d.sessionToken = token;
            d.lockedSlot = slot;
            d.pendingTargetForm = SaiyanForm.BASE;
            d.action = SaiyanAction.TRANSFORM;
            d.animClip = SaiyanAction.CLIP_SSJ_THRESHOLD;
            d.fxLayer = SaiyanAction.FX_NONE;
            d.actionStartTick = now;
            d.actionEndTick = now + INITIAL_TRANSFORM_TICKS;
            d.ascendProtectEndTick = now + SaiyanConfig.ascendProtectTicks();
            d.seq++;

            sp.displayClientMessage(Component.literal("§6赛亚人血脉觉醒中..."), true);
            sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE,
                    SoundSource.PLAYERS, 1.1F, 1.15F);
            broadcastSnapshot(sp, false);
            return;
        }

        // 2. 已变身 -> 进阶下一档
        SaiyanForm next = d.form.next();
        if (next == null) {
            sp.displayClientMessage(Component.literal("§c已达最高形态【超级赛亚人 4】！Ctrl/Shift+右键可切换解除模式"), true);
            return;
        }

        int pct = SaiyanMath.rageDisplayPercent(d.rageHalf);
        if (d.rageHalf < SaiyanMath.RAGE_MAX_HALF) {
            sp.displayClientMessage(Component.literal("§e怒气不足，当前 " + pct + "%（Ctrl/Shift+右键可切换解除模式）"), true);
            return;
        }

        // 超三 -> 超四额外校验背包持有「月光」（此时仅预检，提交成功瞬间才消耗 1 个）
        if (next == SaiyanForm.SSJ4 && !SaiyanMorphStorage.checkAndConsumeMoonlight(sp, false)) {
            sp.displayClientMessage(Component.literal("§b进阶【超级赛亚人 4】需要背包中持有道具「月光」！"), true);
            return;
        }

        stopFlight(sp, d, false);
        d.pendingTargetForm = next;
        d.action = SaiyanAction.TRANSFORM;
        d.animClip = SaiyanAction.CLIP_SSJ_THRESHOLD;
        d.fxLayer = SaiyanAction.FX_NONE;
        d.actionStartTick = now;
        d.actionEndTick = now + ASCEND_ANIM_TICKS;
        // 起始保护不可叠加反复刷新，仅一次设置
        d.ascendProtectEndTick = now + SaiyanConfig.ascendProtectTicks();
        d.seq++;

        sp.displayClientMessage(Component.literal("§6正在突破至【" + next.displayName + "】！"), true);
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundSource.PLAYERS, 1.2F, 1.1F);
        SaiyanVfxPacket.sendToNearby(sp.serverLevel(), sp.position(), new SaiyanVfxPacket(
                SaiyanVfxPacket.VFX_ASCEND_BURST, sp.getUUID(),
                sp.getX(), sp.getY(), sp.getZ(), 0, 1, 0,
                3.2F, 5.0F, ASCEND_ANIM_TICKS, next.accentColor, 0xFFFFFFFF));
        broadcastSnapshot(sp, false);
    }

    public static void requestUntransform(ServerPlayer sp) {
        if (!sp.isAlive() || sp.isSpectator()) return;
        SaiyanPlayerData d = getData(sp);
        long now = sp.level().getGameTime();

        if (!d.isTransformed()) {
            sp.displayClientMessage(Component.literal("§7当前不是赛亚人形态"), true);
            return;
        }
        if (d.action.blocksSkillInput()) {
            sp.displayClientMessage(Component.literal("§e当前动作尚未结束，无法解除变身"), true);
            return;
        }

        stopFlight(sp, d, false);
        d.pendingTargetForm = SaiyanForm.NORMAL;
        d.action = SaiyanAction.UNTRANSFORM;
        d.animClip = SaiyanAction.CLIP_IDLE;
        d.fxLayer = SaiyanAction.FX_NONE;
        d.actionStartTick = now;
        d.actionEndTick = now + UNTRANSFORM_TICKS;
        d.seq++;

        sp.displayClientMessage(Component.literal("§b正在解除赛亚人变身..."), true);
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BEACON_DEACTIVATE,
                SoundSource.PLAYERS, 0.9F, 1.0F);
        broadcastSnapshot(sp, false);
    }

    /** 管理员调试直接切形态（仅 /saiyan form 使用）。 */
    public static void adminSetForm(ServerPlayer sp, SaiyanForm target) {
        if (target == SaiyanForm.NORMAL) {
            forceResetToNormal(sp, false);
            return;
        }
        SaiyanPlayerData d = getData(sp);
        long now = sp.level().getGameTime();
        if (!d.isTransformed()) {
            if (!ClassSkillsAPI.canActivateForm(sp, "saiyan")) return;
            UUID token = UUID.randomUUID();
            int slot = SaiyanMorphStorage.lockAndStash(sp, token, sp.getInventory().selected);
            d.sessionToken = token;
            d.lockedSlot = slot;
        }
        commitForm(sp, d, target, now, false);
    }

    public static void adminSetRage(ServerPlayer sp, int percent) {
        SaiyanPlayerData d = getData(sp);
        d.rageHalf = SaiyanMath.clampRageHalf(percent * 2);
        d.lastCombatTick = sp.level().getGameTime();
        broadcastSnapshot(sp, false);
    }

    public static void adminResetCooldowns(ServerPlayer sp) {
        SaiyanPlayerData d = getData(sp);
        d.skillCooldownEnds.clear();
        d.familyCooldownEnds.clear();
        d.ssj4LimitUsedThisForm = false;
        syncClassSkills(sp, d);
        broadcastSnapshot(sp, false);
    }

    /** 正式提交形态切换（仅在服务端完成校验/动画结束时执行）。 */
    public static void commitForm(ServerPlayer sp, SaiyanPlayerData d, SaiyanForm target, long now, boolean clearRage) {
        if (target == SaiyanForm.NORMAL) {
            forceResetToNormal(sp, false);
            return;
        }
        SaiyanForm prev = d.form;
        d.form = target;
        if (clearRage) d.rageHalf = 0;
        d.lastCombatTick = now;
        d.lastDecayTick = now;
        if (target == SaiyanForm.SSJ4 && prev != SaiyanForm.SSJ4) {
            d.ssj4LimitUsedThisForm = false;
        }
        // 界王拳与超三/超四互斥：进入高档时清除低档界王拳
        if (target.level >= SaiyanForm.SSJ3.level) {
            d.kaiokenEndTick = 0L;
        }
        if (target != SaiyanForm.SSJ4) {
            d.ssj4LimitEndTick = 0L;
        }
        d.clearActionToIdle(now);
        refreshSpeedModifiers(sp, d, now);
        syncClassSkills(sp, d);
        broadcastSnapshot(sp, false);

        sp.displayClientMessage(Component.literal("§6已进入【" + target.displayName + "】形态！"), true);
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 1.15F, 0.9F + target.level * 0.08F);
        SaiyanVfxPacket.sendToNearby(sp.serverLevel(), sp.position(), new SaiyanVfxPacket(
                SaiyanVfxPacket.VFX_ASCEND_BURST, sp.getUUID(),
                sp.getX(), sp.getY(), sp.getZ(), 0, 1, 0,
                3.6F, 5.5F, 24, target.accentColor, 0xFFFFFFFF));
    }

    /** 强制退回普通形态并彻底清理（解除、死亡、登出、切维度、旁观、超四 C 代价、对局结束共用）。 */
    public static void forceResetToNormal(ServerPlayer sp, boolean onDeath) {
        if (sp == null) return;
        SaiyanPlayerData d = PLAYERS.get(sp.getUUID());
        boolean wasActive = d != null && (d.isTransformed() || d.isLocked());
        if (d != null) {
            stopFlight(sp, d, false);
            d.form = SaiyanForm.NORMAL;
            d.pendingTargetForm = null;
            d.rageHalf = 0;
            d.clearAllBuffs();
            d.ssj4LimitUsedThisForm = false;
            d.sessionToken = null;
            d.lockedSlot = -1;
            d.barrageHeld = false;
            d.jumpHeld = false;
            d.clearActionToIdle(sp.level().getGameTime());
        }
        removeSpeedModifiers(sp);
        ClassSkillsAPI.clearOverride(sp, CLASS_OVERRIDE_ID);
        SaiyanMorphStorage.restoreAndUnlock(sp, onDeath);
        if (wasActive && !onDeath) {
            broadcastSnapshot(sp, false);
        } else if (d != null) {
            broadcastSnapshot(sp, false);
        }
    }

    public static void onPlayerLogin(ServerPlayer sp) {
        SaiyanMorphStorage.recoverOrphanedOnLogin(sp);
        removeSpeedModifiers(sp);
        ClassSkillsAPI.clearOverride(sp, CLASS_OVERRIDE_ID);
        // 推送同服已变身玩家快照给刚登录的玩家
        for (ServerPlayer other : sp.serverLevel().getServer().getPlayerList().getPlayers()) {
            SaiyanPlayerData od = PLAYERS.get(other.getUUID());
            if (od != null && od.isTransformed()) {
                syncSnapshotTo(other, sp);
            }
        }
        broadcastSnapshot(sp, false);
    }

    // ── 客户端意图请求处理 ──

    public static void handleClientRequest(ServerPlayer sp, int type, int arg) {
        if (!sp.isAlive() || sp.isSpectator()) return;
        SaiyanPlayerData d = getData(sp);
        switch (type) {
            case SaiyanActionRequestPacket.TYPE_CAST_EXTRA_SLOT -> tryCastSlot(sp, arg);
            case SaiyanActionRequestPacket.TYPE_TOGGLE_MORPHER -> {
                ItemStack main = sp.getMainHandItem();
                if (main.getItem() instanceof SaiyanMorpherItem) {
                    SaiyanMorpherItem.toggleMode(sp, main);
                } else {
                    ItemStack off = sp.getOffhandItem();
                    if (off.getItem() instanceof SaiyanMorpherItem) {
                        SaiyanMorpherItem.toggleMode(sp, off);
                    }
                }
            }
            case SaiyanActionRequestPacket.TYPE_DOUBLE_JUMP_FLY -> tryStartFlight(sp, d);
            case SaiyanActionRequestPacket.TYPE_JUMP_HOLD -> d.jumpHeld = (arg != 0);
            case SaiyanActionRequestPacket.TYPE_BARRAGE_HOLD -> d.barrageHeld = (arg != 0);
            case SaiyanActionRequestPacket.TYPE_COMBO_SWING -> tryTriggerCombo(sp, d);
            default -> {}
        }
    }

    public static boolean tryCastSlot(ServerPlayer sp, int slotIndex) {
        SaiyanPlayerData d = getData(sp);
        if (!d.isTransformed() || !sp.isAlive() || sp.isSpectator()) return false;
        SaiyanSkillId skill = SaiyanSkillId.forFormSlot(d.form, slotIndex);
        if (skill == null) return false;
        return SaiyanSkills.tryCast(sp, d, skill);
    }

    // ── 普攻三连（3/11/20t 判定，5/5/7 基础伤害，支持排队不重置动画） ──

    public static void tryTriggerCombo(ServerPlayer sp, SaiyanPlayerData d) {
        if(sp.level().getGameTime()<d.dodgeInputUntil)return;
        if (!d.isTransformed() || !sp.isAlive() || sp.isSpectator()) return;
        if (d.action.blocksSkillInput()) return;
        long now = sp.level().getGameTime();

        if (d.action == SaiyanAction.COMBO && now < d.actionEndTick) {
            // 正在普攻中：排队下一段，禁止同帧重置动画
            d.comboQueued = true;
            return;
        }

        d.action = SaiyanAction.COMBO;
        d.animClip = SaiyanAction.CLIP_TRIPLE_COMBO;
        d.fxLayer = SaiyanAction.FX_NONE;
        d.actionStartTick = now;
        d.actionEndTick = now + COMBO_TOTAL_TICKS;
        d.comboStartTick = now;
        d.comboStage = 1;
        d.comboQueued = false;
        d.comboHit1Done = false;
        d.comboHit2Done = false;
        d.comboHit3Done = false;
        d.seq++;
        broadcastSnapshot(sp, false);
    }

    private static void tickCombo(ServerPlayer sp, SaiyanPlayerData d, long now) {
        if (d.action != SaiyanAction.COMBO) return;
        long elapsed = now - d.comboStartTick;

        if (!d.comboHit1Done && elapsed >= 3) {
            d.comboHit1Done = true;
            executeComboStrike(sp, 5.0D, 0.35D);
        }
        if (d.comboStage == 1 && elapsed >= 10 && d.comboQueued) {
            d.comboStage = 2;
            d.comboQueued = false;
        }
        if (d.comboStage >= 2 && !d.comboHit2Done && elapsed >= 11) {
            d.comboHit2Done = true;
            executeComboStrike(sp, 5.0D, 0.45D);
        }
        if (d.comboStage == 2 && elapsed >= 18 && d.comboQueued) {
            d.comboStage = 3;
            d.comboQueued = false;
        }
        if (d.comboStage >= 3 && !d.comboHit3Done && elapsed >= 20) {
            d.comboHit3Done = true;
            executeComboStrike(sp, 7.0D, 0.70D);
        }

        // 未排队后续段则提前收势，避免强播整段三连
        long endTick = switch (d.comboStage) {
            case 1 -> d.comboStartTick + 11;
            case 2 -> d.comboStartTick + 19;
            default -> d.comboStartTick + COMBO_TOTAL_TICKS;
        };
        if (now >= endTick) {
            if (d.comboStage == 3 && d.comboQueued) {
                // 超过三段从第一段重播
                d.action = SaiyanAction.IDLE;
                tryTriggerCombo(sp, d);
            } else {
                d.clearActionToIdle(now);
                broadcastSnapshot(sp, false);
            }
        }
    }

    private static void executeComboStrike(ServerPlayer sp, double rawDmg, double kb) {
        ServerLevel sl = sp.serverLevel();
        Vec3 eye = sp.getEyePosition();
        Vec3 fwd = sp.getLookAngle().normalize();
        double reach = 3.6D;
        AABB box = sp.getBoundingBox().inflate(reach, 1.8D, reach);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> !AllyCheck.isFriendly(sp, e) && e.getEyePosition().distanceToSqr(eye) <= (reach + 1.0D) * (reach + 1.0D));

        double mult = currentTotalDamageMult(sp);
        boolean hitAny = false;
        for (LivingEntity target : targets) {
            Vec3 toTarget = target.position().add(0, target.getBbHeight() * 0.5D, 0).subtract(eye);
            if (toTarget.lengthSqr() > 0.01D && toTarget.normalize().dot(fwd) < 0.25D && toTarget.lengthSqr() > 2.25D) {
                continue;
            }
            if (dealSkillDamage(sp, target, (float) (rawDmg * mult))) {
                hitAny = true;
                Vec3 horiz = new Vec3(fwd.x, 0.0D, fwd.z);
                if (horiz.lengthSqr() > 1.0e-4D) horiz = horiz.normalize();
                target.setDeltaMovement(target.getDeltaMovement().add(horiz.x * kb, 0.16D, horiz.z * kb));
                target.hurtMarked = true;
            }
        }
        sl.playSound(null, sp.blockPosition(),
                hitAny ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 0.85F, hitAny ? 1.05F : 1.15F);
    }

    // ── 双击跳跃限时飞行（不给永久创造飞行，落地实心方块才恢复） ──

    private static void tryStartFlight(ServerPlayer sp, SaiyanPlayerData d) {
        if (!d.isTransformed() || d.action.blocksSkillInput()) return;
        if (d.flying || !d.flyRecharged) return;
        int dur = d.form.defaultFlyTicks;
        if (dur <= 0) return;

        d.flying = true;
        d.flyTicksRemain = dur;
        d.flyRecharged = false;
        sp.setDeltaMovement(sp.getDeltaMovement().x, 0.42D, sp.getDeltaMovement().z);
        sp.hurtMarked = true;
        sp.resetFallDistance();
        sp.displayClientMessage(Component.literal(String.format("§b飞行 %.1fs", dur / 20.0D)), true);
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.ELYTRA_FLYING,
                SoundSource.PLAYERS, 0.45F, 1.4F);
        broadcastSnapshot(sp, false);
    }

    public static void stopFlight(ServerPlayer sp, SaiyanPlayerData d, boolean notify) {
        if (!d.flying) return;
        d.flying = false;
        d.flyTicksRemain = 0;
        if (notify) {
            sp.displayClientMessage(Component.literal("§7飞行时间结束"), true);
        }
        broadcastSnapshot(sp, false);
    }

    private static boolean isOnSolidGround(ServerPlayer sp) {
        if (!sp.onGround() || sp.isInWater() || sp.isInLava() || sp.onClimbable()) return false;
        BlockPos below = BlockPos.containing(sp.getX(), sp.getY() - 0.15D, sp.getZ());
        BlockState state = sp.level().getBlockState(below);
        return !state.isAir() && state.blocksMotion();
    }

    private static void tickFlight(ServerPlayer sp, SaiyanPlayerData d) {
        if (d.flying) {
            if (d.action.blocksSkillInput() || d.flyTicksRemain <= 0) {
                stopFlight(sp, d, d.flyTicksRemain <= 0);
                return;
            }
            d.flyTicksRemain--;
            Vec3 vel = sp.getDeltaMovement();
            double vy = d.jumpHeld ? Math.min(0.42D, vel.y + 0.14D) : Math.max(-0.08D, vel.y * 0.65D - 0.025D);
            double horizBoost = 1.04D + d.form.level * 0.015D;
            double vx = Mth.clamp(vel.x * horizBoost, -1.15D, 1.15D);
            double vz = Mth.clamp(vel.z * horizBoost, -1.15D, 1.15D);
            sp.setDeltaMovement(vx, vy, vz);
            sp.hurtMarked = true;
            sp.resetFallDistance();

            if (d.flyTicksRemain % 10 == 0 && d.flyTicksRemain > 0) {
                sp.displayClientMessage(Component.literal(String.format("§b飞行 %.1fs", d.flyTicksRemain / 20.0D)), true);
            }
            if (d.flyTicksRemain <= 0) {
                stopFlight(sp, d, true);
            }
        } else if (!d.flyRecharged && isOnSolidGround(sp)) {
            d.flyRecharged = true;
            sp.displayClientMessage(Component.literal("§a已落地，可再次飞行"), true);
        }
    }

    // ── 怒气系统 ──

    public static void onValidCombatDamageTaken(ServerPlayer sp, double actualDamage) {
        SaiyanPlayerData d = getData(sp);
        if (!d.isTransformed() || actualDamage <= 0.0D) return;
        int gain = SaiyanMath.rageGainFromDamageTaken(actualDamage);
        addRage(sp, d, gain, true);
    }

    public static void onValidCombatDamageDealt(ServerPlayer sp, LivingEntity target, double actualDamage) {
        SaiyanPlayerData d = getData(sp);
        if (!d.isTransformed() || actualDamage <= 0.0D) return;
        if (!(target instanceof Player) && !SaiyanConfig.rageAllowNonPlayerMobs()) return;
        int gain = SaiyanMath.rageGainFromDamageDealt(actualDamage);
        addRage(sp, d, gain, false);
    }

    public static void onValidCombatKill(ServerPlayer sp, LivingEntity victim) {
        SaiyanPlayerData d = getData(sp);
        if (!d.isTransformed() || AllyCheck.isFriendly(sp, victim)) return;
        if (!(victim instanceof Player) && !SaiyanConfig.rageAllowNonPlayerMobs()) return;
        addRage(sp, d, SaiyanMath.RAGE_KILL_BONUS_HALF, false);
    }

    private static void addRage(ServerPlayer sp, SaiyanPlayerData d, int deltaHalf, boolean hitFlash) {
        long now = sp.level().getGameTime();
        d.lastCombatTick = now;
        d.lastDecayTick = now;
        if (deltaHalf <= 0) return;
        int before = d.rageHalf;
        d.rageHalf = SaiyanMath.clampRageHalf(d.rageHalf + deltaHalf);
        if (d.rageHalf != before || hitFlash) {
            broadcastSnapshot(sp, hitFlash);
        }
    }

    // ── 服务端主 Tick ──

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer sp)) return;

        SaiyanPlayerData d = PLAYERS.get(sp.getUUID());
        if (d == null) return;
        if (!d.isTransformed() && d.action == SaiyanAction.IDLE) return;

        long now = sp.level().getGameTime();

        // 旁观/死亡立即保守清理
        if (!sp.isAlive() || sp.isSpectator()) {
            forceResetToNormal(sp, !sp.isAlive());
            return;
        }

        // 校验绑定战甲
        if (d.sessionToken != null) {
            if (!SaiyanMorphStorage.validArmor(sp, d.sessionToken)) {
                forceResetToNormal(sp, false);
                return;
            }
        }

        // 1. 变身 / 进阶 / 解除前摇推进
        if (d.action == SaiyanAction.TRANSFORM && now >= d.actionEndTick) {
            SaiyanForm target = d.pendingTargetForm;
            if (target == SaiyanForm.SSJ4) {
                if (!SaiyanMorphStorage.checkAndConsumeMoonlight(sp, true)) {
                    sp.displayClientMessage(Component.literal("§c背包中缺少「月光」，超四进阶取消（怒气保留）"), true);
                    d.clearActionToIdle(now);
                    broadcastSnapshot(sp, false);
                    return;
                }
            }
            if (target != null && target.isTransformed()) {
                commitForm(sp, d, target, now, true);
            } else {
                d.clearActionToIdle(now);
                broadcastSnapshot(sp, false);
            }
            return;
        }
        if (d.action == SaiyanAction.UNTRANSFORM && now >= d.actionEndTick) {
            forceResetToNormal(sp, false);
            sp.displayClientMessage(Component.literal("§7已解除赛亚人形态"), true);
            return;
        }

        if (!d.isTransformed()) return;

        // 2. 界王拳扣血与增益自然到期
        tickBuffs(sp, d, now);

        // 3. 脱战怒气衰减（超过 60 秒后每秒 -0.5）
        if (d.rageHalf > 0 && now - d.lastCombatTick >= SaiyanMath.RAGE_DECAY_DELAY_TICKS) {
            if (now - d.lastDecayTick >= 20L) {
                d.lastDecayTick = now;
                d.rageHalf = Math.max(0, d.rageHalf - SaiyanMath.RAGE_DECAY_PER_SEC_HALF);
                broadcastSnapshot(sp, false);
            }
        }

        // 4. 普攻三连 / 技能状态机 / 飞行推进
        tickCombo(sp, d, now);
        SaiyanSkills.tickActiveCast(sp, d, now);
        tickFlight(sp, d);

        // 每秒同步一次 ClassSkills 冷却显示（轻量）
        if (now % 20L == 0L) {
            syncClassSkills(sp, d);
        }
    }

    private static void tickBuffs(ServerPlayer sp, SaiyanPlayerData d, long now) {
        boolean changed = false;

        if (d.kaiokenEndTick > 0L) {
            if (now >= d.kaiokenEndTick) {
                d.kaiokenEndTick = 0L;
                changed = true;
                sp.displayClientMessage(Component.literal("§7界王拳解除，身体负荷消散"), true);
            } else if (now >= d.kaiokenNextDrainTick) {
                d.kaiokenNextDrainTick = now + d.kaiokenDrainInterval;
                if (sp.getHealth() <= 2.0F) {
                    d.kaiokenEndTick = 0L;
                    changed = true;
                    sp.displayClientMessage(Component.literal("§c生命值过低，界王拳自动解除！"), true);
                } else {
                    // 自身负荷扣血保底 1 血，不走受击产怒事件
                    sp.setHealth(Math.max(1.0F, sp.getHealth() - 1.0F));
                }
            }
        }

        if (d.ssj3BoostEndTick > 0L && now >= d.ssj3BoostEndTick) {
            d.ssj3BoostEndTick = 0L;
            changed = true;
            sp.displayClientMessage(Component.literal("§7极限蓄力爆气强化结束"), true);
        }

        if (d.ssj4LimitEndTick > 0L && now >= d.ssj4LimitEndTick) {
            d.ssj4LimitEndTick = 0L;
            changed = true;
            sp.displayClientMessage(Component.literal("§7超四极限爆发气焰消散"), true);
        }

        if (changed) {
            refreshSpeedModifiers(sp, d, now);
            broadcastSnapshot(sp, false);
        }
    }

    // ── 稳定 UUID 速度修饰符 ──

    public static void refreshSpeedModifiers(ServerPlayer sp, SaiyanPlayerData d, long now) {
        AttributeInstance spd = sp.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spd == null) return;
        spd.removeModifier(MOD_SPEED_FORM_UUID);
        spd.removeModifier(MOD_SPEED_BOOST_UUID);

        if (!d.isTransformed()) return;
        double formBonus = d.form.defaultSpeedMult - 1.0D;
        if (formBonus > 0.001D) {
            spd.addTransientModifier(new AttributeModifier(MOD_SPEED_FORM_UUID, "saiyan_form_speed",
                    formBonus, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        double boostBonus = d.activeBoostSpeedBonus(now);
        if (boostBonus > 0.001D) {
            spd.addTransientModifier(new AttributeModifier(MOD_SPEED_BOOST_UUID, "saiyan_boost_speed",
                    boostBonus, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    private static void removeSpeedModifiers(ServerPlayer sp) {
        AttributeInstance spd = sp.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spd == null) return;
        spd.removeModifier(MOD_SPEED_FORM_UUID);
        spd.removeModifier(MOD_SPEED_BOOST_UUID);
    }

    // ── ClassSkillsAPI 同步（V / B / R 三个主技能位） ──

    public static void syncClassSkills(ServerPlayer sp, SaiyanPlayerData d) {
        if (!d.isTransformed()) {
            ClassSkillsAPI.clearOverride(sp, CLASS_OVERRIDE_ID);
            return;
        }
        long now = sp.level().getGameTime();
        SaiyanSkillId sV = SaiyanSkillId.forFormSlot(d.form, 0);
        SaiyanSkillId sB = SaiyanSkillId.forFormSlot(d.form, 1);
        SaiyanSkillId sR = SaiyanSkillId.forFormSlot(d.form, 2);
        if (sV == null || sB == null || sR == null) return;

        OverrideLoadout loadout = new OverrideLoadout(
                CLASS_OVERRIDE_ID,
                List.of(
                        new OverrideSlot(sV.id, sV.displayName, sV.iconTexture, (int) d.cooldownRemain(sV, now), Math.max(1, sV.cooldownTicks())),
                        new OverrideSlot(sB.id, sB.displayName, sB.iconTexture, (int) d.cooldownRemain(sB, now), Math.max(1, sB.cooldownTicks())),
                        new OverrideSlot(sR.id, sR.displayName, sR.iconTexture, (int) d.cooldownRemain(sR, now), Math.max(1, sR.cooldownTicks()))
                ),
                (player, slot) -> tryCastSlot(player, slot)
        );
        ClassSkillsAPI.setOverride(sp, loadout);
    }

    // ── 状态快照同步 ──

    public static SaiyanStatePacket buildSnapshot(ServerPlayer sp, boolean hitFlash) {
        SaiyanPlayerData d = getData(sp);
        long now = sp.level().getGameTime();
        int flags = 0;
        if (d.isKaiokenActive(now)) flags |= SaiyanStatePacket.FLAG_KAIOKEN;
        if (d.isSsj3BoostActive(now)) flags |= SaiyanStatePacket.FLAG_SSJ3_BOOST;
        if (d.isSsj4LimitActive(now)) flags |= SaiyanStatePacket.FLAG_SSJ4_LIMIT;
        if (d.flying) flags |= SaiyanStatePacket.FLAG_FLYING;
        if (hitFlash) flags |= SaiyanStatePacket.FLAG_RAGE_HIT_FLASH;
        if (d.ssj4LimitUsedThisForm) flags |= SaiyanStatePacket.FLAG_SSJ4_LIMIT_USED;

        int renderForm = d.form.level;
        if (d.action == SaiyanAction.TRANSFORM && d.pendingTargetForm != null && d.pendingTargetForm.isTransformed()) {
            // 进阶过渡演出后半段平滑切目标形态外观，正式逻辑状态仍保留旧形态直至提交
            renderForm = d.form.isTransformed() ? d.form.level : SaiyanForm.BASE.level;
        }

        long[] cdEnd = new long[3];
        int[] cdTot = new int[3];
        if (d.isTransformed()) {
            for (int i = 0; i < 3; i++) {
                SaiyanSkillId sk = SaiyanSkillId.forFormSlot(d.form, 3 + i);
                if (sk != null) {
                    cdEnd[i] = d.cooldownEnd(sk);
                    int base = sk.cooldownTicks();
                    if (sk == SaiyanSkillId.SSJ3_C) base = 600;
                    else if (sk == SaiyanSkillId.SSJ4_C) base = 1200;
                    cdTot[i] = Math.max(20, base);
                }
            }
        }

        SaiyanPlayerData.CastStep step = d.activeCast == null ? null : d.activeCast.currentStep;
        return new SaiyanStatePacket(
                sp.getUUID(), d.form.level, renderForm, d.action.id, d.animClip,
                d.seq, d.actionStartTick, d.actionEndTick, d.rageHalf, flags,
                d.lockedSlot, d.fxLayer, d.flyTicksRemain, cdEnd, cdTot, step == null ? 0 : step.chargeTicks, step == null ? 0 : step.activeTicks);
    }

    public static void broadcastSnapshot(ServerPlayer sp, boolean hitFlash) {
        SaiyanStatePacket pkt = buildSnapshot(sp, hitFlash);
        ModPackets.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp), pkt);
    }

    public static void syncSnapshotTo(ServerPlayer target, ServerPlayer observer) {
        SaiyanStatePacket pkt = buildSnapshot(target, false);
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> observer), pkt);
    }
}
