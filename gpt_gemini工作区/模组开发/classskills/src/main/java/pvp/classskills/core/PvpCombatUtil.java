package pvp.classskills.core;

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.classskills.ClassSkillsMod;

import java.util.*;
import java.util.function.Consumer;

/**
 * 全职业共享的 PvP 战斗基础设施：
 * - 统一友军判定（兼容 FTB Teams + 原版 Scoreboard + 召唤物归属）
 * - 统一真定身管理（封锁水平位移、起跳与轻功脱离）
 * - 统一限时护盾管理（支持到期回收与破盾反震回调）
 * - 统一临时三分类武器伤害加成（对接 pvp_weapon_damage.js）
 * - 统一三分类技能伤害触发（保证弓箭/法杖/武器主动技能完整接入全套伤害增幅、暴击与减免体系）
 * - 统一安全瞬移落点、视线落点射线检测与 VFX 广播
 */
public final class PvpCombatUtil {
    public static final String NBT_SKILL_DAMAGE_CAT = "pvp_skill_damage_cat";

    private record RootState(ResourceLocation dimension, double anchorX, double anchorZ, long expireTick) {}

    private record TimedShield(
        long expireTick,
        float grantedAmount,
        Consumer<ServerPlayer> onBreak
    ) {}

    private record FallImmuneState(long expireTick) {}
    private record CcImmuneState(long expireTick) {}
    private record TimedSpeedState(UUID modUuid, long expireTick) {}

    private static final Map<UUID, RootState> ROOTED_ENTITIES = new HashMap<>();
    private static final Map<UUID, TimedShield> ACTIVE_SHIELDS = new HashMap<>();
    private static final Map<UUID, FallImmuneState> FALL_IMMUNE = new HashMap<>();
    private static final Map<UUID, CcImmuneState> CC_IMMUNE = new HashMap<>();
    private static final Map<UUID, TimedSpeedState> TIMED_SPEEDS = new HashMap<>();

    private PvpCombatUtil() {}

    public static long overworldTime(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    // =========================================================================
    // 1. 统一友军判定（AlbaHall 小队标签 + FTB Teams + 原版队伍 + 召唤物/投射物归属）
    // =========================================================================
    private static final String[] ALBA_TEAM_TAGS = { "al_t1", "al_t2", "al_t3", "al_t4" };

    public static Entity resolveOwner(Entity e) {
        if (e instanceof OwnableEntity ownable) {
            LivingEntity owner = ownable.getOwner();
            if (owner != null) return owner;
            UUID ownerUuid = ownable.getOwnerUUID();
            if (ownerUuid != null && e.getServer() != null) {
                ServerPlayer online = e.getServer().getPlayerList().getPlayer(ownerUuid);
                if (online != null) return online;
            }
        }
        if (e instanceof TraceableEntity traceable) {
            Entity owner = traceable.getOwner();
            if (owner != null) return owner;
        }
        return e;
    }

    private static UUID resolveOwnerUuid(Entity e) {
        if (e instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null) {
            return ownable.getOwnerUUID();
        }
        Entity resolved = resolveOwner(e);
        return resolved != null ? resolved.getUUID() : null;
    }

    private static String getAlbaTeamTag(Entity e) {
        if (e == null) return null;
        Set<String> tags = e.getTags();
        if (tags.isEmpty()) return null;
        for (String tag : ALBA_TEAM_TAGS) {
            if (tags.contains(tag)) return tag;
        }
        return null;
    }

    public static boolean areAllies(Entity a, Entity b) {
        if (a == null || b == null) return false;
        Entity oa = resolveOwner(a);
        Entity ob = resolveOwner(b);
        UUID ua = resolveOwnerUuid(oa);
        UUID ub = resolveOwnerUuid(ob);
        if (ua != null && ua.equals(ub)) return true;

        // AlbaHall 地图小队为最高优先级权威判定：同队必为友军，明确分属不同小队必为敌对（不被 FTB Teams 覆盖）
        String albaA = getAlbaTeamTag(oa);
        String albaB = getAlbaTeamTag(ob);
        if (albaA != null && albaB != null) {
            return albaA.equals(albaB);
        }

        // 离线主人宠物通过原版计分板与 FTB Teams 兜底判定
        if (ua != null && ub != null && ModList.get().isLoaded("ftbteams")) {
            try {
                if (FTBTeamsAPI.api().isManagerLoaded() &&
                    FTBTeamsAPI.api().getManager().arePlayersInSameTeam(ua, ub)) {
                    return true;
                }
            } catch (Throwable ignored) {}
        }
        if (oa.isAlliedTo(ob) || ob.isAlliedTo(oa)) {
            return true;
        }
        // 若一方是离线主人的宠物，尝试通过服务端 ProfileCache 校验原版计分板队伍
        if (oa.getServer() != null && ua != null && ub != null && (oa instanceof OwnableEntity || ob instanceof OwnableEntity)) {
            MinecraftServer server = oa.getServer();
            var cache = server.getProfileCache();
            if (cache != null) {
                var teamA = oa.getTeam() != null ? oa.getTeam() : cache.get(ua).map(gp -> server.getScoreboard().getPlayersTeam(gp.getName())).orElse(null);
                var teamB = ob.getTeam() != null ? ob.getTeam() : cache.get(ub).map(gp -> server.getScoreboard().getPlayersTeam(gp.getName())).orElse(null);
                if (teamA != null && teamB != null && teamA.isAlliedTo(teamB)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isValidEnemy(ServerPlayer caster, Entity candidate) {
        if (!(candidate instanceof LivingEntity living)) return false;
        if (!living.isAlive() || living.isSpectator() || living == caster) return false;
        return !areAllies(caster, living);
    }

    public static List<ClassSkillsMod.TargetEntry> collectEligibleTargets(ServerPlayer caster, boolean includeSelf) {
        List<ServerPlayer> allies = new ArrayList<>();
        ServerLevel level = caster.serverLevel();
        for (ServerPlayer other : level.players()) {
            if (!other.isAlive() || other.isSpectator()) continue;
            if (other.getUUID().equals(caster.getUUID())) continue;
            if (areAllies(caster, other)) {
                allies.add(other);
            }
        }
        allies.sort(Comparator.comparingDouble(p -> p.distanceToSqr(caster)));

        List<ClassSkillsMod.TargetEntry> out = new ArrayList<>();
        for (ServerPlayer p : allies) {
            float hpRatio = p.getMaxHealth() > 0 ? Math.min(1f, Math.max(0f, p.getHealth() / p.getMaxHealth())) : 1f;
            int dist = (int) Math.round(p.distanceTo(caster));
            out.add(new ClassSkillsMod.TargetEntry(p.getUUID(), p.getScoreboardName(), hpRatio, dist, false));
        }
        if (includeSelf) {
            float hpRatio = caster.getMaxHealth() > 0 ? Math.min(1f, Math.max(0f, caster.getHealth() / caster.getMaxHealth())) : 1f;
            out.add(new ClassSkillsMod.TargetEntry(caster.getUUID(), caster.getScoreboardName() + " (自己)", hpRatio, 0, true));
        }
        return out;
    }

    public static ServerPlayer findValidAllyTarget(ServerPlayer caster, UUID targetUuid, boolean allowSelf) {
        if (targetUuid == null || (targetUuid.getMostSignificantBits() == 0L && targetUuid.getLeastSignificantBits() == 0L)) {
            return null;
        }
        if (targetUuid.equals(caster.getUUID())) {
            return allowSelf ? caster : null;
        }
        ServerPlayer target = caster.server.getPlayerList().getPlayer(targetUuid);
        if (target == null || !target.isAlive() || target.isSpectator()) return null;
        if (target.level().dimension() != caster.level().dimension()) return null;
        if (!areAllies(caster, target)) return null;
        return target;
    }

    // =========================================================================
    // 2. 技能三分类伤害触发 & 临时武器类别增伤 NBT（对接 pvp_weapon_damage.js）
    // =========================================================================
    public static boolean dealCategoryDamage(
        ServerPlayer caster,
        LivingEntity target,
        DamageSource source,
        float amount,
        String weaponCategory
    ) {
        if (caster == null || target == null || !target.isAlive() || areAllies(caster, target)) {
            return false;
        }
        if (weaponCategory != null && !weaponCategory.isEmpty()) {
            caster.getPersistentData().putString(NBT_SKILL_DAMAGE_CAT, weaponCategory);
        }
        try {
            return target.hurt(source, amount);
        } finally {
            if (weaponCategory != null && !weaponCategory.isEmpty()) {
                caster.getPersistentData().remove(NBT_SKILL_DAMAGE_CAT);
            }
        }
    }

    public static void applyTempClassWeaponBonus(ServerPlayer player, String weaponCategory, int pct, int durationTicks) {
        if (player == null || weaponCategory == null || weaponCategory.isEmpty()) return;
        long expire = overworldTime(player.server) + durationTicks;
        player.getPersistentData().putInt("pvp_class_dmg_" + weaponCategory + "_pct", pct);
        player.getPersistentData().putLong("pvp_class_dmg_" + weaponCategory + "_expire", expire);
    }

    public static void clearTempClassWeaponBonus(ServerPlayer player, String weaponCategory) {
        if (player == null || weaponCategory == null || weaponCategory.isEmpty()) return;
        player.getPersistentData().remove("pvp_class_dmg_" + weaponCategory + "_pct");
        player.getPersistentData().remove("pvp_class_dmg_" + weaponCategory + "_expire");
    }

    // =========================================================================
    // 3. 瞬态属性修饰符辅助
    // =========================================================================
    public static void applyTransientAttribute(
        ServerPlayer player,
        Attribute attribute,
        UUID modifierUuid,
        String name,
        double value,
        AttributeModifier.Operation op
    ) {
        if (player == null || attribute == null) return;
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) return;
        inst.removeModifier(modifierUuid);
        inst.addTransientModifier(new AttributeModifier(modifierUuid, name, value, op));
    }

    public static void applyTransientAttributeById(
        ServerPlayer player,
        String attributeId,
        UUID modifierUuid,
        String name,
        double value,
        AttributeModifier.Operation op
    ) {
        ResourceLocation rl = ResourceLocation.tryParse(attributeId);
        if (rl == null) return;
        Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(rl);
        if (attr != null) {
            applyTransientAttribute(player, attr, modifierUuid, name, value, op);
        }
    }

    public static void removeAttributeModifier(ServerPlayer player, Attribute attribute, UUID modifierUuid) {
        if (player == null || attribute == null) return;
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst != null) {
            inst.removeModifier(modifierUuid);
        }
    }

    public static void removeAttributeModifierById(ServerPlayer player, String attributeId, UUID modifierUuid) {
        ResourceLocation rl = ResourceLocation.tryParse(attributeId);
        if (rl == null) return;
        Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(rl);
        if (attr != null) {
            removeAttributeModifier(player, attr, modifierUuid);
        }
    }

    // =========================================================================
    // 4. 统一真定身 / 限时护盾 / 短暂免摔保护
    // =========================================================================
    public static void applyRoot(LivingEntity target, MinecraftServer server, int durationTicks) {
        if (target == null || !target.isAlive() || durationTicks <= 0) return;
        if (isCcImmune(target, server)) return;
        long expire = overworldTime(server) + durationTicks;
        target.setDeltaMovement(0.0, Math.min(0.0, target.getDeltaMovement().y), 0.0);
        target.hurtMarked = true;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, durationTicks, 127, false, true, true));
        target.addEffect(new MobEffectInstance(MobEffects.JUMP, durationTicks, 128, false, false, false));
        ROOTED_ENTITIES.put(
            target.getUUID(),
            new RootState(target.level().dimension().location(), target.getX(), target.getZ(), expire)
        );
    }

    public static boolean clearRoot(LivingEntity target) {
        if (target == null) return false;
        boolean had = ROOTED_ENTITIES.remove(target.getUUID()) != null;
        target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        target.removeEffect(MobEffects.JUMP);
        return had;
    }

    public static void grantCcImmunity(ServerPlayer player, int durationTicks) {
        if (player == null || durationTicks <= 0) return;
        long expire = overworldTime(player.server) + durationTicks;
        CC_IMMUNE.put(player.getUUID(), new CcImmuneState(expire));
    }

    public static boolean isCcImmune(LivingEntity entity, MinecraftServer server) {
        if (entity == null || server == null) return false;
        CcImmuneState st = CC_IMMUNE.get(entity.getUUID());
        return st != null && overworldTime(server) < st.expireTick();
    }

    public static void grantTempSpeed(ServerPlayer player, UUID modUuid, String name, double mult, int durationTicks) {
        if (player == null || durationTicks <= 0) return;
        TimedSpeedState prev = TIMED_SPEEDS.get(player.getUUID());
        if (prev != null && !prev.modUuid().equals(modUuid)) {
            removeAttributeModifier(player, Attributes.MOVEMENT_SPEED, prev.modUuid());
        }
        applyTransientAttribute(player, Attributes.MOVEMENT_SPEED, modUuid, name, mult, AttributeModifier.Operation.MULTIPLY_BASE);
        TIMED_SPEEDS.put(player.getUUID(), new TimedSpeedState(modUuid, overworldTime(player.server) + durationTicks));
    }

    public static void grantTimedShield(
        ServerPlayer target,
        float shieldAmount,
        int durationTicks,
        Consumer<ServerPlayer> onBreak
    ) {
        if (target == null || !target.isAlive() || shieldAmount <= 0f) return;
        long expire = overworldTime(target.server) + durationTicks;
        float prev = target.getAbsorptionAmount();
        float applied = Math.max(prev, shieldAmount);
        target.setAbsorptionAmount(applied);
        ACTIVE_SHIELDS.put(target.getUUID(), new TimedShield(expire, shieldAmount, onBreak));
    }

    public static void grantFallImmunity(ServerPlayer player, int durationTicks) {
        if (player == null || durationTicks <= 0) return;
        long expire = overworldTime(player.server) + durationTicks;
        FALL_IMMUNE.put(player.getUUID(), new FallImmuneState(expire));
    }

    public static boolean isFallImmune(ServerPlayer player) {
        if (player == null) return false;
        FallImmuneState st = FALL_IMMUNE.get(player.getUUID());
        return st != null && overworldTime(player.server) <= st.expireTick();
    }

    public static void checkShieldBreak(ServerPlayer player) {
        if (player == null || !player.isAlive()) return;
        TimedShield shield = ACTIVE_SHIELDS.get(player.getUUID());
        if (shield == null || shield.onBreak() == null) return;
        if (player.getAbsorptionAmount() <= 0.05f) {
            ACTIVE_SHIELDS.remove(player.getUUID());
            shield.onBreak().accept(player);
        }
    }

    // =========================================================================
    // 5. 安全瞬移 / 视线落点射线检测
    // =========================================================================
    public static Vec3 raycastTargetPoint(ServerPlayer caster, double maxDistance) {
        ServerLevel level = caster.serverLevel();
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(maxDistance));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 pos = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();

        // 若悬空，则向下寻找地面最多 12 格，便于重力阱/箭雨贴地展开
        BlockPos probe = BlockPos.containing(pos);
        for (int dy = 0; dy <= 12; dy++) {
            BlockPos below = probe.below(dy);
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return new Vec3(pos.x, below.getY() + 1.0, pos.z);
            }
        }
        return pos;
    }

    public static Vec3 findSafeBlinkPos(ServerPlayer caster, double maxDistance) {
        ServerLevel level = caster.serverLevel();
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(maxDistance));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        double reach = hit.getType() == HitResult.Type.MISS
            ? maxDistance
            : Math.max(0.5, hit.getLocation().distanceTo(eye) - 0.85);

        // 从目标点沿射线回退查找无窒息安全落脚点
        for (double d = reach; d >= 0.5; d -= 0.5) {
            Vec3 candidate = eye.add(look.scale(d));
            double footY = candidate.y - 0.9;
            if (isStandable(level, candidate.x, footY, candidate.z)) {
                return new Vec3(candidate.x, footY, candidate.z);
            }
            if (isStandable(level, candidate.x, Math.floor(footY) + 1.0, candidate.z)) {
                return new Vec3(candidate.x, Math.floor(footY) + 1.0, candidate.z);
            }
        }
        return caster.position();
    }

    private static boolean isStandable(ServerLevel level, double x, double y, double z) {
        BlockPos feet = BlockPos.containing(x, y + 0.05, z);
        BlockPos head = BlockPos.containing(x, y + 1.65, z);
        boolean feetFree = level.getBlockState(feet).getCollisionShape(level, feet).isEmpty();
        boolean headFree = level.getBlockState(head).getCollisionShape(level, head).isEmpty();
        return feetFree && headFree;
    }

    // =========================================================================
    // 6. VFX 广播
    // =========================================================================
    public static void broadcastVfx(ServerLevel level, double cx, double cy, double cz, ClassSkillsMod.S2CSkillVfxPacket pkt) {
        ClassSkillsMod.NET.send(
            PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(cx, cy, cz, 96.0, level.dimension())),
            pkt
        );
    }

    // =========================================================================
    // 7. 公共每 Tick 维护与玩家清理
    // =========================================================================
    public static void tickServer(MinecraftServer server) {
        long now = overworldTime(server);

        // 1. 限时护盾到期回收 / 破盾检测
        if (!ACTIVE_SHIELDS.isEmpty()) {
            Iterator<Map.Entry<UUID, TimedShield>> it = ACTIVE_SHIELDS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, TimedShield> en = it.next();
                TimedShield shield = en.getValue();
                ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                if (p == null || !p.isAlive()) {
                    it.remove();
                    continue;
                }
                if (shield.onBreak() != null && p.getAbsorptionAmount() <= 0.05f && now < shield.expireTick()) {
                    it.remove();
                    shield.onBreak().accept(p);
                    continue;
                }
                if (now >= shield.expireTick()) {
                    float cur = p.getAbsorptionAmount();
                    p.setAbsorptionAmount(Math.max(0.0f, cur - shield.grantedAmount()));
                    it.remove();
                }
            }
        }

        // 2. 短暂免摔清理
        if (!FALL_IMMUNE.isEmpty()) {
            Iterator<Map.Entry<UUID, FallImmuneState>> it = FALL_IMMUNE.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, FallImmuneState> en = it.next();
                ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                if (p == null || now >= en.getValue().expireTick()) {
                    it.remove();
                    continue;
                }
                p.fallDistance = 0f;
            }
        }

        // 2B. 免控与临时移速到期清理
        if (!CC_IMMUNE.isEmpty()) {
            Iterator<Map.Entry<UUID, CcImmuneState>> it = CC_IMMUNE.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, CcImmuneState> en = it.next();
                ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                if (p == null || !p.isAlive() || now >= en.getValue().expireTick()) {
                    it.remove();
                    continue;
                }
                // 免控期间持续清除新施加的减速/失明/黑暗
                p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                p.removeEffect(MobEffects.BLINDNESS);
                p.removeEffect(MobEffects.DARKNESS);
            }
        }
        if (!TIMED_SPEEDS.isEmpty()) {
            Iterator<Map.Entry<UUID, TimedSpeedState>> it = TIMED_SPEEDS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, TimedSpeedState> en = it.next();
                if (now >= en.getValue().expireTick()) {
                    ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                    if (p != null) {
                        removeAttributeModifier(p, Attributes.MOVEMENT_SPEED, en.getValue().modUuid());
                    }
                    it.remove();
                }
            }
        }

        // 3. 强力真定身锁定
        if (!ROOTED_ENTITIES.isEmpty()) {
            Iterator<Map.Entry<UUID, RootState>> it = ROOTED_ENTITIES.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, RootState> en = it.next();
                RootState st = en.getValue();
                if (now >= st.expireTick()) {
                    it.remove();
                    continue;
                }
                Entity found = null;
                for (ServerLevel lvl : server.getAllLevels()) {
                    if (lvl.dimension().location().equals(st.dimension())) {
                        found = lvl.getEntity(en.getKey());
                        break;
                    }
                }
                if (!(found instanceof LivingEntity living) || !living.isAlive()) {
                    it.remove();
                    continue;
                }
                Vec3 v = living.getDeltaMovement();
                living.setDeltaMovement(0.0, Math.min(0.0, v.y), 0.0);
                double dx = living.getX() - st.anchorX();
                double dz = living.getZ() - st.anchorZ();
                if (dx * dx + dz * dz > 0.04) {
                    if (living instanceof ServerPlayer sp) {
                        sp.connection.teleport(st.anchorX(), sp.getY(), st.anchorZ(), sp.getYRot(), sp.getXRot());
                    } else {
                        living.setPos(st.anchorX(), living.getY(), st.anchorZ());
                    }
                }
                living.hurtMarked = true;
            }
        }
    }

    public static void clearPlayerSharedStates(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        TimedShield sb = ACTIVE_SHIELDS.remove(id);
        if (sb != null && player.isAlive()) {
            player.setAbsorptionAmount(Math.max(0.0f, player.getAbsorptionAmount() - sb.grantedAmount()));
        }
        ROOTED_ENTITIES.remove(id);
        FALL_IMMUNE.remove(id);
        CC_IMMUNE.remove(id);
        TimedSpeedState sp = TIMED_SPEEDS.remove(id);
        if (sp != null) {
            removeAttributeModifier(player, Attributes.MOVEMENT_SPEED, sp.modUuid());
        }
        clearTempClassWeaponBonus(player, "weapons");
        clearTempClassWeaponBonus(player, "staves");
        clearTempClassWeaponBonus(player, "bows");
        player.getPersistentData().remove(NBT_SKILL_DAMAGE_CAT);
    }
}
