package pvp.thanos.ability;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.OverrideLoadout;
import pvp.classskills.ClassSkillsAPI.OverrideSlot;
import pvp.thanos.ThanosMod;
import pvp.thanos.client.ClientThanosState;
import pvp.thanos.item.ThanosMorphStorage;
import pvp.thanos.network.ModPackets;
import pvp.thanos.network.ThanosCastExtraPacket;
import pvp.thanos.network.ThanosStatePacket;
import pvp.thanos.network.ThanosVfxPacket;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 玩家变身灭霸“宝石形态”核心状态、冷却与技能调度中心：
 *  - 接管 ClassSkillsAPI 3 槽：V 力量宝石 / B 空间宝石 / R 时间宝石
 *  - 专属第二排 3 键：Z 现实宝石 / X 六宝石射线 / C 打响指
 *  - 解除变身：G 键触发 1 秒还原过渡，过渡期间保持武器锁定
 *  - 统一使用玩家 PersistentData 存储“恢复时刻”避免 tick 漂移
 */
@Mod.EventBusSubscriber(modid = ThanosMod.MODID)
public final class ThanosAbilities {

    private static final UUID HEALTH_MOD_UUID = UUID.fromString("9c4f1e2a-52c9-4e8b-a123-202612250020");
    private static final UUID DAMAGE_MOD_UUID = UUID.fromString("9c4f1e2a-52c9-4e8b-a123-202612250021");


    private static final DustParticleOptions TIME_GREEN =
            new DustParticleOptions(new Vector3f(0.28F, 0.96F, 0.48F), 1.2F);

    private static final Set<UUID> TRANSFORMED = new HashSet<>();
    private static final Map<UUID, UUID> SESSIONS = new HashMap<>();
    private static final Map<UUID, Integer> LOCKED_SLOTS = new HashMap<>();
    private static final Map<UUID, Long> UNTRANSFORM_END = new HashMap<>();
    private static final Map<UUID, Integer> ACTION_SEQ = new HashMap<>();
    private static final Map<UUID, Long> LAST_ATTACK_TICK = new HashMap<>();
    private static final Map<UUID,Long> PUNCH_TICK=new HashMap<>();
    private static final Map<UUID, Long> SNAP_BURST_TICK = new HashMap<>();
    private static final Map<UUID, BeamSession> ACTIVE_BEAMS = new HashMap<>();

    public static final class BeamSession {
        public final long endTick;
        public long nextDamageTick;
        public final Map<UUID, Integer> hitCounts = new HashMap<>();

        public BeamSession(long endTick, long firstDamageTick) {
            this.endTick = endTick;
            this.nextDamageTick = firstDamageTick;
        }
    }

    private ThanosAbilities() {}

    public static void clearAll() {
        TRANSFORMED.clear();
        SESSIONS.clear();
        LOCKED_SLOTS.clear();
        UNTRANSFORM_END.clear();
        ACTION_SEQ.clear();
        LAST_ATTACK_TICK.clear();
        PUNCH_TICK.clear();
        SNAP_BURST_TICK.clear();
        ACTIVE_BEAMS.clear();
    }

    public static boolean isTransformed(Player p) {
        if (p == null) return false;
        if (!p.level().isClientSide) {
            return TRANSFORMED.contains(p.getUUID());
        }
        Boolean val = DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                () -> () -> ClientThanosState.isTransformed(p.getUUID()));
        return Boolean.TRUE.equals(val);
    }

    /** 旧 API 名称；仅标识变身/解除过渡会话，不表示持武器被禁。 */
    public static boolean isWeaponLocked(Player p) {
        if (p == null) return false;
        if (!p.level().isClientSide) {
            return TRANSFORMED.contains(p.getUUID()) || UNTRANSFORM_END.containsKey(p.getUUID());
        }
        Boolean val = DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                () -> () -> ClientThanosState.isWeaponLocked(p.getUUID()));
        return Boolean.TRUE.equals(val);
    }

    public static int getLockedSlot(Player p) {
        if (p == null) return -1;
        if (!p.level().isClientSide) {
            return LOCKED_SLOTS.getOrDefault(p.getUUID(), -1);
        }
        Integer val = DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                () -> () -> ClientThanosState.getLockedSlot(p.getUUID()));
        return val != null ? val : -1;
    }

    public static void activateTransformed(ServerPlayer p, UUID token, int lockedSlot) {
        UUID id = p.getUUID();
        boolean added = TRANSFORMED.add(id);
        SESSIONS.put(id, token);
        LOCKED_SLOTS.put(id, lockedSlot);
        UNTRANSFORM_END.remove(id);
        p.addTag(SkillCooldowns.TAG_TRANSFORMED);

        applyMorphAttributes(p);
        syncClassSkills(p);
        p.refreshDimensions();
        broadcastState(p, ThanosStatePacket.ACTION_NONE, 0, false);

        if (added) {
            p.serverLevel().playSound(null, p.blockPosition(), ThanosMod.SOUND_TRANSFORM.get(),
                    SoundSource.PLAYERS, 1.35F, 0.95F);
            ThanosVfxPacket.sendToTracking(p.serverLevel(), p.position(),
                    ThanosVfxPacket.TYPE_TRANSFORM, 2.5F, p.getLookAngle());
        }
    }

    public static void deactivateTransformed(ServerPlayer p) {
        UUID id = p.getUUID();
        boolean had = TRANSFORMED.remove(id);
        SESSIONS.remove(id);
        LOCKED_SLOTS.remove(id);
        UNTRANSFORM_END.remove(id);
        LAST_ATTACK_TICK.remove(id);
        PUNCH_TICK.remove(id);
        SNAP_BURST_TICK.remove(id);
        ACTIVE_BEAMS.remove(id);
        endWard(p);
        p.removeTag(SkillCooldowns.TAG_TRANSFORMED);

        removeMorphAttributes(p);
        p.refreshDimensions();

        if (had) {
            ClassSkillsAPI.clearOverride(p, ThanosMod.MODID);
            broadcastState(p, ThanosStatePacket.ACTION_NONE, 0, false);
        }
    }

    /** 玩家使用当前会话的变身器发起主动解除：进入 1 秒的战甲还原过渡。 */
    public static void requestUntransform(ServerPlayer p) { requestUntransform(p, net.minecraft.world.InteractionHand.MAIN_HAND); }

    public static void requestUntransform(ServerPlayer p, net.minecraft.world.InteractionHand hand) {
        UUID id = p.getUUID();
        if (!TRANSFORMED.contains(id) || !p.isAlive() || p.isSpectator()) return;
        var device = p.getItemInHand(hand);
        UUID token = SESSIONS.get(id);
        if (!device.is(ThanosMod.MORPHER.get()) || device.getCount() != 1
                || !ThanosMorphStorage.canRelease(p, device, token) || !ThanosMorphStorage.valid(p, token)) return;
        if (SNAP_BURST_TICK.containsKey(id)) {
            p.displayClientMessage(Component.literal("§6打响指蓄力期间无法打断解除！"), true);
            return;
        }
        if (UNTRANSFORM_END.containsKey(id)) return;

        ACTIVE_BEAMS.remove(id);
        long end = p.serverLevel().getGameTime() + SkillCooldowns.UNTRANSFORM_TRANSITION;
        UNTRANSFORM_END.put(id, end);
        p.displayClientMessage(Component.literal("§e正在解除宝石形态（1 秒后还原战甲）..."), true);
        broadcastState(p, ThanosStatePacket.ACTION_NONE, 0, false);
    }

    public static void setCommandTransformed(ServerPlayer p, boolean on) {
        if (on) {
            ThanosMorphStorage.enterMorph(p, false);
        } else {
            ThanosMorphStorage.completeStopAndRestore(p);
        }
    }

    public static void resetCooldowns(ServerPlayer p) {
        var data = p.getPersistentData();
        data.remove(SkillCooldowns.NBT_POWER_CD);
        data.remove(SkillCooldowns.NBT_SPACE_CD);
        data.remove(SkillCooldowns.NBT_TIME_BUFF);
        data.remove(SkillCooldowns.NBT_TIME_CD);
        data.remove(SkillCooldowns.NBT_REALITY_CD);
        data.remove(SkillCooldowns.NBT_BEAM_CD);
        data.remove(SkillCooldowns.NBT_SNAP_CD);
        if (isTransformed(p)) {
            syncClassSkills(p);
            broadcastState(p, ThanosStatePacket.ACTION_NONE, 0, false);
        }
    }

    public static boolean allowsDodge(ServerPlayer p) {
        return !SNAP_BURST_TICK.containsKey(p.getUUID()) && !UNTRANSFORM_END.containsKey(p.getUUID());
    }
    public static void interruptForDodge(ServerPlayer p) {
        if (!isTransformed(p)) return;
        boolean interrupted = ACTIVE_BEAMS.remove(p.getUUID()) != null;
        interrupted |= PUNCH_TICK.remove(p.getUUID()) != null;
        if (interrupted) broadcastState(p, ThanosStatePacket.ACTION_NONE, 0, true);
    }
    public static void startBeamSession(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        ACTIVE_BEAMS.put(p.getUUID(), new BeamSession(now + SkillCooldowns.BEAM_DURATION, now+4));
        broadcastState(p, ThanosStatePacket.ACTION_BEAM, SkillCooldowns.BEAM_DURATION, true);
    }

    public static void startSnapWindup(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        ACTIVE_BEAMS.remove(p.getUUID());
        SNAP_BURST_TICK.put(p.getUUID(), now + SkillCooldowns.SNAP_WINDUP);
        broadcastState(p, ThanosStatePacket.ACTION_SNAP, SkillCooldowns.SNAP_WINDUP, true);
    }

    public static void triggerSkillAnim(ServerPlayer p, int action, int durationTicks) {
        broadcastState(p, action, durationTicks, true);
    }

    public static void triggerAttackAnim(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        Long last = LAST_ATTACK_TICK.get(p.getUUID());
        if (last != null && now - last < 6L) return;
        LAST_ATTACK_TICK.put(p.getUUID(), now);
        broadcastState(p, ThanosStatePacket.ACTION_ATTACK, 9, true);
    }

    // ---------- 技能同步与派发 ----------

    public static void syncClassSkills(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        var data = p.getPersistentData();
        int remPower = (int) Math.max(0L, data.getLong(SkillCooldowns.NBT_POWER_CD) - now);
        int remSpace = (int) Math.max(0L, data.getLong(SkillCooldowns.NBT_SPACE_CD) - now);
        int remTime  = (int) Math.max(0L, data.getLong(SkillCooldowns.NBT_TIME_CD) - now);
        boolean timeActive = data.getLong(SkillCooldowns.NBT_TIME_BUFF) > now;

        ClassSkillsAPI.setOverride(p, new OverrideLoadout(ThanosMod.MODID, List.of(
                new OverrideSlot("thanos:power_stone", "力量宝石", "thanos:textures/gui/power_stone.png", remPower, SkillCooldowns.POWER_TICKS),
                new OverrideSlot("thanos:space_stone", "空间宝石", "thanos:textures/gui/space_stone.png", remSpace, SkillCooldowns.SPACE_TICKS),
                new OverrideSlot("thanos:time_stone",  timeActive ? "预知中" : "时间宝石", "thanos:textures/gui/time_stone.png", remTime, SkillCooldowns.TIME_CD_TICKS)
        ), ThanosAbilities::castPrimarySlot));
    }

    private static void castPrimarySlot(ServerPlayer p, int slot) {
        if (!canCastSkill(p)) return;
        long now = p.serverLevel().getGameTime();
        var data = p.getPersistentData();

        switch (slot) {
            case 0 -> { // V: 力量宝石（5s CD，命中后写入冷却）
                if (data.getLong(SkillCooldowns.NBT_POWER_CD) > now) return;
                if(PUNCH_TICK.putIfAbsent(p.getUUID(),now+3)!=null)return;
                ThanosSkillActions.preparePower(p);
            }
            case 1 -> { // B: 空间宝石（5s CD）
                if (data.getLong(SkillCooldowns.NBT_SPACE_CD) > now) return;
                if (ThanosSkillActions.castSpaceStone(p)) {
                    data.putLong(SkillCooldowns.NBT_SPACE_CD, now + SkillCooldowns.SPACE_TICKS);
                }
            }
            case 2 -> { // R: 时间宝石（4s 预知，触发或过期后开始 9s CD）
                if (data.getLong(SkillCooldowns.NBT_TIME_BUFF) > now) {
                    p.displayClientMessage(Component.literal("§a时间宝石【预知】状态已激活！"), true);
                    return;
                }
                if (data.getLong(SkillCooldowns.NBT_TIME_CD) > now) return;
                data.putLong(SkillCooldowns.NBT_TIME_BUFF, now + SkillCooldowns.TIME_BUFF_TICKS);
                ThanosSkillActions.castTimeStone(p);
            }
        }
        syncClassSkills(p);
        broadcastState(p, ThanosStatePacket.ACTION_NONE, 0, false);
    }

    public static void castExtraSlot(ServerPlayer p, int slot) {
        if (!canCastSkill(p)) return;
        long now = p.serverLevel().getGameTime();
        var data = p.getPersistentData();

        switch (slot) {
            case ThanosCastExtraPacket.SLOT_REALITY -> { // Z: 现实宝石（16s CD）
                long cd = data.getLong(SkillCooldowns.NBT_REALITY_CD);
                if (cd > now) {
                    notifyCooldown(p, "现实宝石", cd - now);
                    return;
                }
                data.putLong(SkillCooldowns.NBT_REALITY_CD, now + SkillCooldowns.REALITY_TICKS);
                ThanosSkillActions.castRealityStone(p);
            }
            case ThanosCastExtraPacket.SLOT_BEAM -> { // X: 六宝石射线（18s CD，预警4t后持续50t）
                if (ACTIVE_BEAMS.containsKey(p.getUUID())) return;
                long cd = data.getLong(SkillCooldowns.NBT_BEAM_CD);
                if (cd > now) {
                    notifyCooldown(p, "六宝石射线", cd - now);
                    return;
                }
                data.putLong(SkillCooldowns.NBT_BEAM_CD, now + SkillCooldowns.BEAM_TICKS);
                ThanosSkillActions.castSixStoneBeam(p);
            }
            case ThanosCastExtraPacket.SLOT_SNAP -> { // C: 打响指（50s CD，0.5s 前摇）
                long cd = data.getLong(SkillCooldowns.NBT_SNAP_CD);
                if (cd > now) {
                    long sec = (cd - now + 19L) / 20L;
                    p.displayClientMessage(Component.literal(
                            String.format("§6【打响指】已使用（冷却剩余 %d 分 %02d 秒）", sec / 60, sec % 60)), true);
                    return;
                }
                data.putLong(SkillCooldowns.NBT_SNAP_CD, now + SkillCooldowns.SNAP_TICKS);
                ThanosSkillActions.beginSnapSkill(p);
            }
        }
        broadcastState(p, ThanosStatePacket.ACTION_NONE, 0, false);
    }

    private static boolean canCastSkill(ServerPlayer p) {
        UUID id = p.getUUID();
        if (!p.isAlive() || p.isSpectator() || !TRANSFORMED.contains(id) || UNTRANSFORM_END.containsKey(id)) return false;
        if (SNAP_BURST_TICK.containsKey(id)) return false; // 响指前摇不可打断
        UUID token = SESSIONS.get(id);
        if (!ThanosMorphStorage.valid(p, token)) {
            ThanosMorphStorage.completeStopAndRestore(p);
            return false;
        }
        return true;
    }

    private static void notifyCooldown(ServerPlayer p, String name, long remTicks) {
        p.displayClientMessage(Component.literal(
                String.format("§e【%s】冷却中（剩余 %.1fs）", name, remTicks / 20.0D)), true);
    }

    // ---------- 属性加成（最大生命 +20，空手基础近战伤害 = 8） ----------

    private static void applyMorphAttributes(ServerPlayer p) {
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && hp.getModifier(HEALTH_MOD_UUID) == null) {
            float fraction = p.getHealth() / Math.max(1.0F, p.getMaxHealth());
            hp.addTransientModifier(new AttributeModifier(
                    HEALTH_MOD_UUID, "Thanos max health", 20.0D, AttributeModifier.Operation.ADDITION));
            p.setHealth(fraction * p.getMaxHealth());
        }
        syncHandDamage(p);
    }

    private static void syncHandDamage(ServerPlayer p) {
        AttributeInstance atk = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk == null) return;
        boolean unarmed = p.getMainHandItem().isEmpty() || p.getMainHandItem().is(ThanosMod.MORPHER.get());
        if (!unarmed) {
            if (atk.getModifier(DAMAGE_MOD_UUID) != null) atk.removeModifier(DAMAGE_MOD_UUID);
        } else if (atk.getModifier(DAMAGE_MOD_UUID) == null) {
            atk.addTransientModifier(new AttributeModifier(
                    DAMAGE_MOD_UUID, "Thanos bare hand damage", 7.0D, AttributeModifier.Operation.ADDITION));
        }
    }

    @SubscribeEvent
    public static void onMainHandChanged(net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent event) {
        if (event.getSlot() == net.minecraft.world.entity.EquipmentSlot.MAINHAND
                && event.getEntity() instanceof ServerPlayer sp && TRANSFORMED.contains(sp.getUUID())) {
            syncHandDamage(sp);
        }
    }

    private static void removeMorphAttributes(ServerPlayer p) {
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && hp.getModifier(HEALTH_MOD_UUID) != null) {
            float fraction = p.getHealth() / Math.max(1.0F, p.getMaxHealth());
            hp.removeModifier(HEALTH_MOD_UUID);
            p.setHealth(fraction * p.getMaxHealth());
        }
        AttributeInstance atk = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null && atk.getModifier(DAMAGE_MOD_UUID) != null) {
            atk.removeModifier(DAMAGE_MOD_UUID);
        }
    }

    private static ThanosStatePacket buildPacket(ServerPlayer p, int action, int durationTicks, boolean bumpSeq) {
        UUID id = p.getUUID();
        boolean active = TRANSFORMED.contains(id);
        boolean untrans = UNTRANSFORM_END.containsKey(id);
        int lockedSlot = LOCKED_SLOTS.getOrDefault(id, -1);
        long now = p.serverLevel().getGameTime();
        var data = p.getPersistentData();

        int timeBuff = active ? (int) Math.max(0L, data.getLong(SkillCooldowns.NBT_TIME_BUFF) - now) : 0;
        int realityCd = active ? (int) Math.max(0L, data.getLong(SkillCooldowns.NBT_REALITY_CD) - now) : 0;
        int beamCd = active ? (int) Math.max(0L, data.getLong(SkillCooldowns.NBT_BEAM_CD) - now) : 0;
        int snapCd = active ? (int) Math.max(0L, data.getLong(SkillCooldowns.NBT_SNAP_CD) - now) : 0;

        int seq = ACTION_SEQ.getOrDefault(id, 0);
        if (bumpSeq) {
            seq++;
            ACTION_SEQ.put(id, seq);
        }
        return new ThanosStatePacket(
                id, active, untrans, lockedSlot,
                timeBuff, realityCd, beamCd, snapCd,
                ACTIVE_BEAMS.containsKey(id),
                SNAP_BURST_TICK.containsKey(id),
                action, durationTicks, seq);
    }

    public static void broadcastState(ServerPlayer p, int action, int durationTicks, boolean bumpSeq) {
        ThanosStatePacket pkt = buildPacket(p, action, durationTicks, bumpSeq);
        ModPackets.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), pkt);
    }

    // ---------- Forge 事件监听 ----------

    // Player geometry is rendered at ordinary player scale; use vanilla pose dimensions and eye height.

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target
                && event.getEntity() instanceof ServerPlayer viewer
                && TRANSFORMED.contains(target.getUUID())) {
            ModPackets.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> viewer),
                    buildPacket(target, ThanosStatePacket.ACTION_NONE, 0, false));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerAttack(AttackEntityEvent event) {
        if (event.isCanceled()) return;
        if (event.getEntity() instanceof ServerPlayer sp && TRANSFORMED.contains(sp.getUUID())) {
            syncHandDamage(sp);
            if (sp.getMainHandItem().isEmpty() || sp.getMainHandItem().is(ThanosMod.MORPHER.get())) triggerAttackAnim(sp);
        }
    }

    /** 技能 3｜时间宝石（R 键）：监听受击事件，完全躲避下一次伤害并立即消耗状态进入 9 秒冷却。 */
    private static void endWard(ServerPlayer p){
        var data=p.getPersistentData(); if(data.getLong(SkillCooldowns.NBT_TIME_BUFF)>0){
            data.remove(SkillCooldowns.NBT_TIME_BUFF);
            data.putLong(SkillCooldowns.NBT_TIME_CD,p.serverLevel().getGameTime()+SkillCooldowns.TIME_CD_TICKS);
        }
    }
    @SubscribeEvent
    public static void skillDimension(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            var id=p.getUUID(); ACTIVE_BEAMS.remove(id); SNAP_BURST_TICK.remove(id); PUNCH_TICK.remove(id);endWard(p);
            if(isTransformed(p)){syncClassSkills(p);broadcastState(p,ThanosStatePacket.ACTION_NONE,0,false);}
        }
    }
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingAttack(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!TRANSFORMED.contains(sp.getUUID())) return;
        if (event.getAmount() <= 0.0F || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        long now = sp.serverLevel().getGameTime();
        var data = sp.getPersistentData();
        if (data.getLong(SkillCooldowns.NBT_TIME_BUFF) > now) {
            event.setCanceled(true);
            data.putLong(SkillCooldowns.NBT_TIME_BUFF, 0L);
            data.putLong(SkillCooldowns.NBT_TIME_CD, now + SkillCooldowns.TIME_CD_TICKS);

            ThanosSkillActions.counter(sp);
            sp.displayClientMessage(Component.literal("§a【时间宝石】预知未来，完全闪避了本次伤害！"), true);
            syncClassSkills(sp);
            broadcastState(sp, ThanosStatePacket.ACTION_NONE, 0, false);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer sp)) return;
        UUID id = sp.getUUID();
        if (!TRANSFORMED.contains(id)) return;

        ServerLevel sl = sp.serverLevel();
        long now = sl.getGameTime();

        // 1 秒解除还原过渡到期检查
        Long untransEnd = UNTRANSFORM_END.get(id);
        if (untransEnd != null) {
            syncHandDamage(sp);
            if (now >= untransEnd) {
                ThanosMorphStorage.completeStopAndRestore(sp);
                sp.sendSystemMessage(Component.literal("§e已解除灭霸宝石形态，原物品与职业技能已还原。"));
            }
            return;
        }

        UUID token = SESSIONS.get(id);
        if (!ThanosMorphStorage.valid(sp, token)) {
            ThanosMorphStorage.completeStopAndRestore(sp);
            return;
        }

        syncHandDamage(sp);

        // 时间宝石预知状态到期自动结算与绿光残影粒子
        var data = sp.getPersistentData();
        long timeBuffEnd = data.getLong(SkillCooldowns.NBT_TIME_BUFF);
        if (timeBuffEnd > 0L) {
            if (now >= timeBuffEnd) {
                data.putLong(SkillCooldowns.NBT_TIME_BUFF, 0L);
                data.putLong(SkillCooldowns.NBT_TIME_CD, now + SkillCooldowns.TIME_CD_TICKS);
                sp.displayClientMessage(Component.literal("§7时间宝石预知状态已结束，进入冷却。"), true);
                syncClassSkills(sp);
                broadcastState(sp, ThanosStatePacket.ACTION_NONE, 0, false);
            } else if (sp.tickCount % 3 == 0) {
                sl.sendParticles(TIME_GREEN, sp.getX(), sp.getY() + 1.5D, sp.getZ(), 3, 0.55D, 0.95D, 0.55D, 0.02D);
            }
        }

        // 六宝石射线（X 键）：持续 5 秒、每 tick 随玩家视角转向、每 0.5 秒结算 6 点伤害（单目标最多 5 次）
        Long due=PUNCH_TICK.get(id);
        if(due!=null && now>=due){
            PUNCH_TICK.remove(id);
            if(sp.isAlive() && !sp.isSpectator()){
                boolean hit=ThanosSkillActions.castPowerStone(sp);
                data.putLong(SkillCooldowns.NBT_POWER_CD,now+(hit?SkillCooldowns.POWER_TICKS:12));
                syncClassSkills(sp);
            }
        }
        BeamSession beam = ACTIVE_BEAMS.get(id);
        if (beam != null) {
            if (now >= beam.endTick) {
                ACTIVE_BEAMS.remove(id);
                broadcastState(sp, ThanosStatePacket.ACTION_NONE, 0, false);
            } else {
                boolean doDamage = now >= beam.nextDamageTick;
                if (doDamage) {
                    beam.nextDamageTick = now + 10L; // 每 0.5 秒结算一次
                }
                ThanosSkillActions.tickSixStoneBeam(sp, beam, doDamage);
            }
        }

        // 打响指（C 键）：1 秒不可打断前摇结束爆发结算
        Long snapTick = SNAP_BURST_TICK.get(id);
        if (snapTick != null) {
            if (sp.tickCount % 2 == 0) {
                ThanosSkillActions.spawnSnapWindupParticles(sp);
            }
            if (now >= snapTick) {
                SNAP_BURST_TICK.remove(id);
                ThanosSkillActions.executeSnapBurst(sp);
                broadcastState(sp, ThanosStatePacket.ACTION_NONE, 0, false);
            }
        }
    }
}
