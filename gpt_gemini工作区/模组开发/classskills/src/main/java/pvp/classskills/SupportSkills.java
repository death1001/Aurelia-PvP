package pvp.classskills;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.classskills.core.ClassSkillRegistry;
import pvp.classskills.core.PvpCombatUtil;
import pvp.classskills.core.SimpleClassSkill;
import pvp.classskills.core.SkillModule;
import pvp.classskills.skills.ArcherSkills;
import pvp.classskills.skills.PassiveMechanics;

import java.util.*;

/**
 * 辅助职业主动技能模块（一技能：圣辉庇护 / 二技能：星途援护 / 三技能：战意狂暴 / 四技能：预留空位）
 * 保留全部公共常量与方法签名，确保与已有 SupportVfxRenderer 100% 兼容，底层复用 PvpCombatUtil。
 */
public final class SupportSkills {
    // =========================================================================
    // ★ 辅助技能调参常量区 ★
    // =========================================================================
    public static final float SHIELD_HP_RATIO = 0.30f;
    public static final int SHIELD_DURATION_TICKS = 200; // 10s
    public static final int SHIELD_COOLDOWN_TICKS = 360; // 18s

    public static final double RESCUE_RADIUS = 6.5;
    public static final float RESCUE_DAMAGE = 8.0f;
    public static final int RESCUE_ROOT_TICKS = 50;      // 2.5s
    public static final float RESCUE_HEAL_RATIO = 0.50f; // 50% 目标最大生命值
    public static final int RESCUE_COOLDOWN_TICKS = 440; // 22s

    public static final int BERSERK_DURATION_TICKS = 200;    // 10s
    public static final double BERSERK_LIFESTEAL_ADD = 0.20; // +20% 吸血
    public static final int BERSERK_ALL_WEAPON_DMG_PCT = 30; // +30% 全武器伤害
    public static final double BERSERK_SPEED_MULT = 0.30;    // +30% 移速
    public static final int BERSERK_COOLDOWN_TICKS = 480;    // 24s

    // 四技能：圣光净化（群体解控 + 1.5s 免控）
    public static final double PURIFY_RADIUS = 8.0;
    public static final int PURIFY_IMMUNE_TICKS = 30;        // 1.5s 免控
    public static final int PURIFY_COOLDOWN_TICKS = 400;     // 20s

    // VFX ID 常量（SupportVfxRenderer 直接引用前三个）
    public static final String VFX_SHIELD = "support_shield";
    public static final String VFX_BLINK_RESCUE = "support_blink_rescue";
    public static final String VFX_BERSERK = "support_berserk";
    public static final String VFX_PURIFY = "support_purify";

    private static final UUID BERSERK_LIFESTEAL_UUID = UUID.fromString("9d2c4a10-6b8e-4c7f-a1b2-3e4f5a6b7c01");
    private static final UUID BERSERK_SPEED_UUID = UUID.fromString("9d2c4a10-6b8e-4c7f-a1b2-3e4f5a6b7c02");
    private static final String NBT_BERSERK_PCT = "pvp_berserk_dmg_pct";
    private static final String NBT_BERSERK_EXPIRE = "pvp_berserk_expire";

    private record BerserkBuff(long expireOverworldTick) {}

    private static final Map<UUID, BerserkBuff> ACTIVE_BERSERKS = new HashMap<>();

    private SupportSkills() {}

    public static SkillModule asModule() {
        return new SkillModule() {
            @Override
            public void registerSkills(ClassSkillRegistry registry) {
                registry.registerSkill(new SimpleClassSkill(
                    "support_active_1", "support", "pvp_active_skill_support_1",
                    "圣辉庇护", "classskills:textures/gui/skills/support_active_1.png", SHIELD_COOLDOWN_TICKS,
                    ActiveSkillSpec.TargetMode.INSTANT, VFX_SHIELD,
                    ParticleTypes.END_ROD, SoundEvents.BEACON_ACTIVATE,
                    (caster, target) -> castShield(caster)
                ));
                registry.registerSkill(new SimpleClassSkill(
                    "support_active_2", "support", "pvp_active_skill_support_2",
                    "星途援护", "classskills:textures/gui/skills/support_active_2.png", RESCUE_COOLDOWN_TICKS,
                    ActiveSkillSpec.TargetMode.ALLY_ONLY, VFX_BLINK_RESCUE,
                    ParticleTypes.TOTEM_OF_UNDYING, SoundEvents.ENDERMAN_TELEPORT,
                    SupportSkills::castBlinkRescue
                ));
                registry.registerSkill(new SimpleClassSkill(
                    "support_active_3", "support", "pvp_active_skill_support_3",
                    "战意狂暴", "classskills:textures/gui/skills/support_active_3.png", BERSERK_COOLDOWN_TICKS,
                    ActiveSkillSpec.TargetMode.ALLY_OR_SELF, VFX_BERSERK,
                    ParticleTypes.FLAME, SoundEvents.RAVAGER_ROAR,
                    SupportSkills::castBerserk
                ));
                registry.registerSkill(new SimpleClassSkill(
                    "support_active_4", "support", "pvp_active_skill_support_4",
                    "圣光净化", "classskills:textures/gui/skills/support_active_4.png", PURIFY_COOLDOWN_TICKS,
                    ActiveSkillSpec.TargetMode.INSTANT, VFX_PURIFY,
                    ParticleTypes.END_ROD, SoundEvents.BEACON_POWER_SELECT,
                    (caster, target) -> castPurify(caster)
                ));
            }

            @Override
            public void onServerTick(MinecraftServer server) {
                tickServer(server);
            }

            @Override
            public void clearPlayerState(ServerPlayer player) {
                clearPlayerBuffs(player);
            }
        };
    }

    public static Entity resolveOwner(Entity e) {
        return PvpCombatUtil.resolveOwner(e);
    }

    public static boolean areAllies(Entity a, Entity b) {
        return PvpCombatUtil.areAllies(a, b);
    }

    public static List<ClassSkillsMod.TargetEntry> collectEligibleTargets(ServerPlayer caster, boolean includeSelf) {
        return PvpCombatUtil.collectEligibleTargets(caster, includeSelf);
    }

    public static boolean tryExecute(ServerPlayer caster, String skillNodeId, UUID targetUuid) {
        return switch (skillNodeId) {
            case "support_active_1" -> castShield(caster);
            case "support_active_2" -> castBlinkRescue(caster, targetUuid);
            case "support_active_3" -> castBerserk(caster, targetUuid);
            case "support_active_4" -> castPurify(caster);
            default -> false;
        };
    }

    // -------------------------------------------------------------------------
    // 一技能：圣辉庇护
    // -------------------------------------------------------------------------
    private static boolean castShield(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        float mult = caster.getTags().contains(PassiveMechanics.TAG_SUPPORT_SANCTUARY) ? 1.25f : 1.0f;
        float shieldVal = Math.max(1.0f, caster.getMaxHealth() * SHIELD_HP_RATIO * mult);

        List<ServerPlayer> allies = new ArrayList<>();
        allies.add(caster);
        for (ServerPlayer other : level.players()) {
            if (other == caster || !other.isAlive() || other.isSpectator()) continue;
            if (PvpCombatUtil.areAllies(caster, other)) {
                allies.add(other);
            }
        }

        int[] allyIds = new int[allies.size()];
        for (int i = 0; i < allies.size(); i++) {
            ServerPlayer ally = allies.get(i);
            allyIds[i] = ally.getId();
            PvpCombatUtil.grantTimedShield(ally, shieldVal, SHIELD_DURATION_TICKS, null);
            if (ally != caster) {
                ally.displayClientMessage(Component.literal(
                    String.format("§e【圣辉庇护】获得队友 %s 赋予的 %.1f 点护盾（10s）", caster.getScoreboardName(), shieldVal)
                ), true);
            }
        }

        level.playSound(null, caster.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.25f);
        level.playSound(null, caster.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.15f);

        PvpCombatUtil.broadcastVfx(level, caster.getX(), caster.getY(), caster.getZ(), new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_SHIELD,
            caster.getX(), caster.getY(), caster.getZ(),
            caster.getX(), caster.getY(), caster.getZ(),
            4.5f,
            SHIELD_DURATION_TICKS,
            caster.getId(),
            caster.getId(),
            allyIds
        ));

        caster.displayClientMessage(Component.literal(
            String.format("§e【圣辉庇护】已为 %d 名友方赋予 %.1f 点护盾（自身生命上限 30%%，持续 10s）", allies.size(), shieldVal)
        ), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // 二技能：星途援护
    // -------------------------------------------------------------------------
    private static boolean castBlinkRescue(ServerPlayer caster, UUID targetUuid) {
        ServerPlayer ally = PvpCombatUtil.findValidAllyTarget(caster, targetUuid, false);
        if (ally == null) {
            caster.displayClientMessage(Component.literal("§c未选中有效的同维度存活队友，取消释放（未消耗冷却）。"), true);
            return false;
        }

        ServerLevel level = caster.serverLevel();
        double ox = caster.getX(), oy = caster.getY(), oz = caster.getZ();
        double tx = ally.getX(), ty = ally.getY(), tz = ally.getZ();

        caster.fallDistance = 0;
        caster.setDeltaMovement(Vec3.ZERO);
        caster.teleportTo(level, tx, ty, tz, caster.getYRot(), caster.getXRot());
        caster.hurtMarked = true;

        float healMult = caster.getTags().contains(PassiveMechanics.TAG_SUPPORT_SANCTUARY) ? 1.15f : 1.0f;
        float healAmount = ally.getMaxHealth() * RESCUE_HEAL_RATIO * healMult;
        ally.heal(healAmount);
        ally.displayClientMessage(Component.literal(
            String.format("§a【星途援护】%s 瞬移抵达并为你回复 %.1f 点生命（50%%）！", caster.getScoreboardName(), healAmount)
        ), true);

        AABB box = new AABB(tx - RESCUE_RADIUS, ty - 3.0, tz - RESCUE_RADIUS, tx + RESCUE_RADIUS, ty + 4.0, tz + RESCUE_RADIUS);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box, e ->
            PvpCombatUtil.isValidEnemy(caster, e) && e.distanceToSqr(tx, ty, tz) <= RESCUE_RADIUS * RESCUE_RADIUS
        );

        int[] rootedIds = new int[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            LivingEntity enemy = candidates.get(i);
            rootedIds[i] = enemy.getId();
            PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().indirectMagic(caster, caster), RESCUE_DAMAGE, "staves");
            PvpCombatUtil.applyRoot(enemy, caster.server, RESCUE_ROOT_TICKS);
            if (enemy instanceof ServerPlayer ep) {
                ep.displayClientMessage(Component.literal("§c你被【星途援护】定身 2.5 秒！"), true);
            }
        }

        level.playSound(null, caster.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 1.1f);
        level.playSound(null, caster.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9f, 1.35f);

        ClassSkillsMod.S2CSkillVfxPacket vfx = new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_BLINK_RESCUE,
            ox, oy, oz,
            tx, ty, tz,
            (float) RESCUE_RADIUS,
            RESCUE_ROOT_TICKS,
            caster.getId(),
            ally.getId(),
            rootedIds
        );
        PvpCombatUtil.broadcastVfx(level, ox, oy, oz, vfx);
        if (Math.hypot(tx - ox, tz - oz) > 32.0) {
            PvpCombatUtil.broadcastVfx(level, tx, ty, tz, vfx);
        }

        caster.displayClientMessage(Component.literal(
            String.format("§b【星途援护】已传送至 %s（回血 %.1f），命中并定身 %d 名敌人！", ally.getScoreboardName(), healAmount, candidates.size())
        ), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // 三技能：战意狂暴
    // -------------------------------------------------------------------------
    private static boolean castBerserk(ServerPlayer caster, UUID targetUuid) {
        ServerPlayer target = PvpCombatUtil.findValidAllyTarget(caster, targetUuid, true);
        if (target == null) {
            caster.displayClientMessage(Component.literal("§c未选中有效的同维度友方目标，取消释放（未消耗冷却）。"), true);
            return false;
        }

        ServerLevel level = target.serverLevel();
        int dur = BERSERK_DURATION_TICKS + (caster.getTags().contains(PassiveMechanics.TAG_SUPPORT_COMMANDER) ? 40 : 0);
        long expire = PvpCombatUtil.overworldTime(caster.server) + dur;

        PvpCombatUtil.applyTransientAttributeById(
            target, "puffish_attributes:life_steal", BERSERK_LIFESTEAL_UUID,
            "pvp_support_berserk_lifesteal", BERSERK_LIFESTEAL_ADD, AttributeModifier.Operation.ADDITION
        );
        PvpCombatUtil.applyTransientAttribute(
            target, Attributes.MOVEMENT_SPEED, BERSERK_SPEED_UUID,
            "pvp_support_berserk_speed", BERSERK_SPEED_MULT, AttributeModifier.Operation.MULTIPLY_BASE
        );

        target.getPersistentData().putInt(NBT_BERSERK_PCT, BERSERK_ALL_WEAPON_DMG_PCT);
        target.getPersistentData().putLong(NBT_BERSERK_EXPIRE, expire);
        ACTIVE_BERSERKS.put(target.getUUID(), new BerserkBuff(expire));

        level.playSound(null, target.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.75f, 1.35f);
        level.playSound(null, target.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9f, 1.15f);

        PvpCombatUtil.broadcastVfx(level, target.getX(), target.getY(), target.getZ(), new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_BERSERK,
            caster.getX(), caster.getY(), caster.getZ(),
            target.getX(), target.getY(), target.getZ(),
            2.2f,
            BERSERK_DURATION_TICKS,
            caster.getId(),
            target.getId(),
            new int[] { target.getId() }
        ));

        String buffDesc = String.format("吸血+%d%% · 全武器伤害+%d%% · 移速+%d%%（10s）",
            (int) Math.round(BERSERK_LIFESTEAL_ADD * 100), BERSERK_ALL_WEAPON_DMG_PCT, (int) Math.round(BERSERK_SPEED_MULT * 100));
        if (target == caster) {
            caster.displayClientMessage(Component.literal("§c【战意狂暴】已激活自身狂暴：" + buffDesc), true);
        } else {
            caster.displayClientMessage(Component.literal("§c【战意狂暴】已为队友 " + target.getScoreboardName() + " 施加狂暴：" + buffDesc), true);
            target.displayClientMessage(Component.literal("§c【战意狂暴】" + caster.getScoreboardName() + " 为你注入狂暴：" + buffDesc), true);
        }
        return true;
    }

    // -------------------------------------------------------------------------
    // 四技能：圣光净化 — 驱散 8m 内友方定身/减速/失明/易伤等负面效果并赋予 1.5s 免控
    // -------------------------------------------------------------------------
    private static final MobEffect[] PURIFY_EFFECTS = new MobEffect[] {
        MobEffects.MOVEMENT_SLOWDOWN,
        MobEffects.BLINDNESS,
        MobEffects.DARKNESS,
        MobEffects.WEAKNESS,
        MobEffects.POISON,
        MobEffects.WITHER,
        MobEffects.GLOWING,
        MobEffects.DIG_SLOWDOWN,
        MobEffects.LEVITATION
    };

    private static boolean castPurify(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        double cx = caster.getX(), cy = caster.getY(), cz = caster.getZ();

        List<ServerPlayer> allies = new ArrayList<>();
        allies.add(caster);
        for (ServerPlayer other : level.players()) {
            if (other == caster || !other.isAlive() || other.isSpectator()) continue;
            if (PvpCombatUtil.areAllies(caster, other) && other.distanceToSqr(cx, cy, cz) <= PURIFY_RADIUS * PURIFY_RADIUS) {
                allies.add(other);
            }
        }

        int[] allyIds = new int[allies.size()];
        for (int i = 0; i < allies.size(); i++) {
            ServerPlayer ally = allies.get(i);
            allyIds[i] = ally.getId();
            PvpCombatUtil.clearRoot(ally);
            ArcherSkills.clearHawkMark(ally);
            for (MobEffect eff : PURIFY_EFFECTS) {
                ally.removeEffect(eff);
            }
            PvpCombatUtil.grantCcImmunity(ally, PURIFY_IMMUNE_TICKS);
            level.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + 1.0, ally.getZ(), 16, 0.45, 0.65, 0.45, 0.08);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, ally.getX(), ally.getY() + 1.0, ally.getZ(), 12, 0.4, 0.5, 0.4, 0.12);
            if (ally != caster) {
                ally.displayClientMessage(Component.literal(
                    "§e【圣光净化】" + caster.getScoreboardName() + " 已为你解除全部负面控制并赋予 1.5s 免控！"
                ), true);
            }
        }

        for (int i = 0; i < 40; i++) {
            double ang = i * Math.PI * 2.0 / 40.0;
            level.sendParticles(ParticleTypes.END_ROD, cx + Math.cos(ang) * PURIFY_RADIUS, cy + 0.3, cz + Math.sin(ang) * PURIFY_RADIUS, 1, 0, 0.08, 0, 0.04);
        }

        level.playSound(null, caster.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0f, 1.45f);
        level.playSound(null, caster.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.35f);

        PvpCombatUtil.broadcastVfx(level, cx, cy, cz, new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_PURIFY,
            cx, cy, cz, cx, cy, cz,
            (float) PURIFY_RADIUS, PURIFY_IMMUNE_TICKS,
            caster.getId(), caster.getId(), allyIds
        ));

        caster.displayClientMessage(Component.literal(
            String.format("§e【圣光净化】已净化 %d 名友方的全部控制与易伤效果，并赋予 1.5s 免控！", allies.size())
        ), true);
        return true;
    }

    public static void tickServer(MinecraftServer server) {
        long now = PvpCombatUtil.overworldTime(server);
        if (!ACTIVE_BERSERKS.isEmpty()) {
            Iterator<Map.Entry<UUID, BerserkBuff>> it = ACTIVE_BERSERKS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, BerserkBuff> en = it.next();
                if (now >= en.getValue().expireOverworldTick()) {
                    ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                    if (p != null) {
                        removeBerserkModifiers(p);
                        p.displayClientMessage(Component.literal("§7【战意狂暴】效果已结束。"), true);
                    }
                    it.remove();
                }
            }
        }
    }

    public static void removeBerserkModifiers(ServerPlayer player) {
        if (player == null) return;
        PvpCombatUtil.removeAttributeModifierById(player, "puffish_attributes:life_steal", BERSERK_LIFESTEAL_UUID);
        PvpCombatUtil.removeAttributeModifier(player, Attributes.MOVEMENT_SPEED, BERSERK_SPEED_UUID);
        player.getPersistentData().remove(NBT_BERSERK_PCT);
        player.getPersistentData().remove(NBT_BERSERK_EXPIRE);
    }

    public static void clearPlayerBuffs(ServerPlayer player) {
        if (player == null) return;
        ACTIVE_BERSERKS.remove(player.getUUID());
        removeBerserkModifiers(player);
    }
}
