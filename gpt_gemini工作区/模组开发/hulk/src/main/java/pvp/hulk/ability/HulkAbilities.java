package pvp.hulk.ability;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.OverrideLoadout;
import pvp.classskills.ClassSkillsAPI.OverrideSlot;
import pvp.hulk.HulkMod;
import pvp.hulk.client.ClientHulkState;
import pvp.hulk.item.HulkArmor;
import pvp.hulk.network.HulkStatePacket;
import pvp.hulk.network.HulkVfxPacket;
import pvp.hulk.network.ModPackets;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 玩家变身浩克核心状态与物理管理：
 *  - 接入 ClassSkillsAPI（V 超级跳跃 / B 狂暴重击 / R 浩克怒吼）
 *  - 同步变身、狂暴剩余时间、技能/攻击动作给本人及所有追踪客户端
 *  - 变身期间实体高度切换为 3.0 格（EntityEvent.Size 双端一致）、附加生命/攻击加成
 *  - 超级跳跃落地瞬间自动触发冲击波并免疫坠落伤害
 */
@Mod.EventBusSubscriber(modid = HulkMod.MODID)
public final class HulkAbilities {

    private static final UUID HEALTH_MOD_UUID = UUID.fromString("7d3e2f1a-41b8-4c9a-9f12-202612250010");
    private static final UUID DAMAGE_MOD_UUID = UUID.fromString("7d3e2f1a-41b8-4c9a-9f12-202612250011");

    private static final String CD_JUMP  = "hulk_cd_super_jump";
    private static final String CD_SMASH = "hulk_cd_rage_smash";
    private static final String CD_ROAR  = "hulk_cd_hulk_roar";

    private static final Set<UUID> TRANSFORMED = new HashSet<>();
    private static final Map<UUID, UUID> SESSIONS = new HashMap<>();
    private static final Set<UUID> REQUIRE_DEVICE = new HashSet<>();
    private static final Map<UUID, Long> RAGE_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> SUPER_JUMP_START = new HashMap<>();
    private static final Map<UUID, Long> PENDING_ROAR_TICK = new HashMap<>();
    private static final Map<UUID, Integer> ACTION_SEQ = new HashMap<>();
    private static final Map<UUID, Long> LAST_ATTACK_TICK = new HashMap<>();

    private static final EntityDimensions HULK_STANDING = EntityDimensions.scalable(1.2F, 3.0F);
    private static final EntityDimensions HULK_CROUCHING = EntityDimensions.scalable(1.2F, 2.3F);

    private HulkAbilities() {}

    public static boolean isTransformed(Player p) {
        if (p == null) return false;
        if (!p.level().isClientSide) {
            return TRANSFORMED.contains(p.getUUID());
        }
        Boolean clientVal = DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                () -> () -> ClientHulkState.isTransformed(p.getUUID()));
        return Boolean.TRUE.equals(clientVal);
    }

    public static boolean requiresMorpherDevice(Player p) {
        return REQUIRE_DEVICE.contains(p.getUUID());
    }

    public static UUID getSessionToken(Player p) {
        return SESSIONS.get(p.getUUID());
    }

    public static void activateTransformed(ServerPlayer p, UUID token, boolean requireDevice) {
        UUID id = p.getUUID();
        boolean added = TRANSFORMED.add(id);
        SESSIONS.put(id, token);
        if (requireDevice) REQUIRE_DEVICE.add(id);
        else REQUIRE_DEVICE.remove(id);

        applyMorphAttributes(p);
        syncClassSkills(p);
        p.refreshDimensions();
        broadcastState(p, HulkStatePacket.ACTION_NONE, 0, false);

        if (added) {
            p.serverLevel().playSound(null, p.blockPosition(), HulkMod.SOUND_TRANSFORM.get(), SoundSource.PLAYERS, 1.3F, 0.9F);
            HulkVfxPacket.sendToTracking(p.serverLevel(), p.position(), HulkVfxPacket.TYPE_TRANSFORM, 2.5F, p.getLookAngle());
        }
    }

    public static void deactivateTransformed(ServerPlayer p) {
        UUID id = p.getUUID();
        boolean had = TRANSFORMED.remove(id);
        SESSIONS.remove(id);
        REQUIRE_DEVICE.remove(id);
        RAGE_UNTIL.remove(id);
        SUPER_JUMP_START.remove(id);
        PENDING_ROAR_TICK.remove(id);
        LAST_ATTACK_TICK.remove(id);

        removeMorphAttributes(p);
        p.removeEffect(HulkMod.RAGE_EFFECT.get());
        p.refreshDimensions();

        if (had) {
            ClassSkillsAPI.clearOverride(p, HulkMod.MODID);
            broadcastState(p, HulkStatePacket.ACTION_NONE, 0, false);
        }
    }

    /** 指令快速变身/解除（用于 OP 实机验收，不消耗变身器但同样走完整状态与属性）。 */
    public static void setCommandTransformed(ServerPlayer p, boolean on) {
        if (on) {
            if (isTransformed(p)) return;
            UUID token = UUID.randomUUID();
            HulkArmor.equipCommandSet(p, token);
            activateTransformed(p, token, false);
        } else {
            HulkArmor.stop(p);
        }
    }

    public static void resetCooldowns(ServerPlayer p) {
        p.getPersistentData().remove(CD_JUMP);
        p.getPersistentData().remove(CD_SMASH);
        p.getPersistentData().remove(CD_ROAR);
        if (isTransformed(p)) syncClassSkills(p);
    }

    public static void activateRage(ServerPlayer p, int ticks) {
        long now = p.serverLevel().getGameTime();
        RAGE_UNTIL.put(p.getUUID(), now + ticks);
        broadcastState(p, HulkStatePacket.ACTION_NONE, 0, false);
    }

    public static void markSuperJumping(ServerPlayer p) {
        SUPER_JUMP_START.put(p.getUUID(), p.serverLevel().getGameTime());
    }

    public static void scheduleRoarBurst(ServerPlayer p, int delayTicks) {
        PENDING_ROAR_TICK.put(p.getUUID(), p.serverLevel().getGameTime() + delayTicks);
    }

    public static void triggerSkillAnim(ServerPlayer p, int action, int durationTicks) {
        broadcastState(p, action, durationTicks, true);
    }

    public static void triggerAttackAnim(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        Long last = LAST_ATTACK_TICK.get(p.getUUID());
        int minGap = isEnraged(p) ? 6 : 9;
        if (last != null && now - last < minGap) return;
        LAST_ATTACK_TICK.put(p.getUUID(), now);
        int dur = isEnraged(p) ? 12 : 18;
        broadcastState(p, HulkStatePacket.ACTION_ATTACK, dur, true);
    }

    public static boolean isEnraged(ServerPlayer p) {
        Long until = RAGE_UNTIL.get(p.getUUID());
        return until != null && until > p.serverLevel().getGameTime();
    }

    public static void syncClassSkills(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        int remJump  = (int) Math.max(0, p.getPersistentData().getLong(CD_JUMP) - now);
        int remSmash = (int) Math.max(0, p.getPersistentData().getLong(CD_SMASH) - now);
        int remRoar  = (int) Math.max(0, p.getPersistentData().getLong(CD_ROAR) - now);

        ClassSkillsAPI.setOverride(p, new OverrideLoadout(HulkMod.MODID, List.of(
                new OverrideSlot("hulk:super_jump", "超级跳跃", "hulk:textures/gui/super_jump.png", remJump, SkillCooldowns.SUPER_JUMP_TICKS),
                new OverrideSlot("hulk:rage_smash", "狂暴重击", "hulk:textures/gui/rage_smash.png", remSmash, SkillCooldowns.RAGE_SMASH_TICKS),
                new OverrideSlot("hulk:hulk_roar",  "浩克怒吼", "hulk:textures/gui/hulk_roar.png",  remRoar, SkillCooldowns.HULK_ROAR_TICKS)
        ), HulkAbilities::castSlot));
    }

    private static void castSlot(ServerPlayer p, int slot) {
        UUID token = SESSIONS.get(p.getUUID());
        if (!HulkArmor.valid(p, token)) {
            HulkArmor.stop(p);
            return;
        }
        long now = p.serverLevel().getGameTime();
        switch (slot) {
            case 0 -> {
                if (p.getPersistentData().getLong(CD_JUMP) > now) return;
                p.getPersistentData().putLong(CD_JUMP, now + SkillCooldowns.SUPER_JUMP_TICKS);
                HulkSkillActions.castSuperJump(p);
            }
            case 1 -> {
                if (p.getPersistentData().getLong(CD_SMASH) > now) return;
                p.getPersistentData().putLong(CD_SMASH, now + SkillCooldowns.RAGE_SMASH_TICKS);
                HulkSkillActions.castRageSmash(p);
            }
            case 2 -> {
                if (p.getPersistentData().getLong(CD_ROAR) > now) return;
                p.getPersistentData().putLong(CD_ROAR, now + SkillCooldowns.HULK_ROAR_TICKS);
                HulkSkillActions.castHulkRoar(p);
            }
        }
        syncClassSkills(p);
    }

    private static void applyMorphAttributes(ServerPlayer p) {
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && hp.getModifier(HEALTH_MOD_UUID) == null) {
            hp.addTransientModifier(new AttributeModifier(
                    HEALTH_MOD_UUID, "Hulk max health", 20.0D, AttributeModifier.Operation.ADDITION));
            p.setHealth(Math.min(p.getMaxHealth(), p.getHealth() + 20.0F));
        }
        AttributeInstance atk = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null && atk.getModifier(DAMAGE_MOD_UUID) == null) {
            atk.addTransientModifier(new AttributeModifier(
                    DAMAGE_MOD_UUID, "Hulk attack damage", 4.0D, AttributeModifier.Operation.ADDITION));
        }
    }

    private static void removeMorphAttributes(ServerPlayer p) {
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && hp.getModifier(HEALTH_MOD_UUID) != null) {
            hp.removeModifier(HEALTH_MOD_UUID);
            if (p.getHealth() > p.getMaxHealth()) {
                p.setHealth(p.getMaxHealth());
            }
        }
        AttributeInstance atk = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null && atk.getModifier(DAMAGE_MOD_UUID) != null) {
            atk.removeModifier(DAMAGE_MOD_UUID);
        }
    }

    private static HulkStatePacket buildPacket(ServerPlayer p, int action, int durationTicks, boolean bumpSeq) {
        UUID id = p.getUUID();
        boolean active = TRANSFORMED.contains(id);
        long now = p.serverLevel().getGameTime();
        int rageRem = active ? (int) Math.max(0, RAGE_UNTIL.getOrDefault(id, 0L) - now) : 0;
        int seq = ACTION_SEQ.getOrDefault(id, 0);
        if (bumpSeq) {
            seq++;
            ACTION_SEQ.put(id, seq);
        }
        return new HulkStatePacket(id, active, rageRem, action, durationTicks, seq);
    }

    public static void broadcastState(ServerPlayer p, int action, int durationTicks, boolean bumpSeq) {
        HulkStatePacket pkt = buildPacket(p, action, durationTicks, bumpSeq);
        ModPackets.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), pkt);
    }

    // ---------- Forge 事件 ----------

    @SubscribeEvent
    public static void onEntitySize(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof Player p)) return;
        if (!isTransformed(p)) return;
        Pose pose = event.getPose();
        if (pose == Pose.STANDING) {
            event.setNewSize(HULK_STANDING);
            event.setNewEyeHeight(2.65F);
        } else if (pose == Pose.CROUCHING) {
            event.setNewSize(HULK_CROUCHING);
            event.setNewEyeHeight(2.05F);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target
                && event.getEntity() instanceof ServerPlayer viewer
                && TRANSFORMED.contains(target.getUUID())) {
            ModPackets.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> viewer),
                    buildPacket(target, HulkStatePacket.ACTION_NONE, 0, false));
        }
    }

    @SubscribeEvent
    public static void onPlayerAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && TRANSFORMED.contains(sp.getUUID())) {
            triggerAttackAnim(sp);
        }
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!TRANSFORMED.contains(sp.getUUID())) return;
        // 变身浩克免疫坠落伤害（配合 20 格超级跳跃落地冲击波）
        event.setDistance(0.0F);
        event.setDamageMultiplier(0.0F);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer sp)) return;
        UUID id = sp.getUUID();
        if (!TRANSFORMED.contains(id)) return;

        UUID token = SESSIONS.get(id);
        if (!HulkArmor.valid(sp, token)) {
            HulkArmor.stop(sp);
            return;
        }

        ServerLevel sl = sp.serverLevel();
        long now = sl.getGameTime();

        // 狂暴期间周身伽马粒子提示
        if (isEnraged(sp) && sp.tickCount % 4 == 0) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    sp.getX(), sp.getY() + 1.5D, sp.getZ(), 2, 0.55D, 0.9D, 0.55D, 0.02D);
        }

        // 超级跳跃落地瞬间判定
        Long jumpStart = SUPER_JUMP_START.get(id);
        if (jumpStart != null) {
            long elapsed = now - jumpStart;
            if (elapsed >= 4 && sp.onGround()) {
                SUPER_JUMP_START.remove(id);
                HulkSkillActions.executeLandingShockwave(sp);
            } else if (elapsed > 180 || sp.isInWater() || sp.getAbilities().flying) {
                SUPER_JUMP_START.remove(id);
            }
        }

        // 浩克怒吼声波爆发帧结算
        Long roarBurst = PENDING_ROAR_TICK.get(id);
        if (roarBurst != null && now >= roarBurst) {
            PENDING_ROAR_TICK.remove(id);
            HulkSkillActions.executeRoarCone(sp);
        }
    }
}
