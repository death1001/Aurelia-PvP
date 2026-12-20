package pvp.classskills.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import pvp.classskills.ActiveSkillSpec;
import pvp.classskills.ClassSkillsMod;
import pvp.classskills.core.ClassSkillRegistry;
import pvp.classskills.core.PvpCombatUtil;
import pvp.classskills.core.SimpleClassSkill;
import pvp.classskills.core.SkillModule;

import java.util.*;

/**
 * 法师职业主动技能模块（4 选 3）：
 * 1. 折跃幻影 (mage_active_1) — 11 格安全前闪 + 原地冰晶残影爆炸（伤害/减速/短暂失明）
 * 2. 虚空引力阱 (mage_active_2) — 22 格远距重力奇点（3.5s 持续聚怪牵引 + 每秒魔伤）
 * 3. 奥术过载 (mage_active_3) — 7s 法杖增伤 +35%、暴击率 +20%、20% 护盾（破盾反震）
 * 4. 秘法星弹幕 (mage_active_4) — 0.8s 连发 5 枚自动锁敌追踪星弹（避队友 + 发光显形）
 */
public final class MageSkills implements SkillModule {
    // =========================================================================
    // ★ 法师技能调参常量区 ★
    // =========================================================================
    // 一技能：折跃幻影
    public static final int BLINK_COOLDOWN_TICKS = 280;            // 14s
    public static final double BLINK_MAX_DISTANCE = 11.0;
    public static final double BLINK_NOVA_RADIUS = 4.5;
    public static final float BLINK_NOVA_DAMAGE = 7.0f;
    public static final int BLINK_SLOW_TICKS = 60;                 // 3s 缓慢 III
    public static final int BLINK_BLIND_TICKS = 20;                // 1s 失明

    // 二技能：虚空引力阱
    public static final int GRAVITY_COOLDOWN_TICKS = 400;          // 20s
    public static final double GRAVITY_CAST_RANGE = 22.0;
    public static final double GRAVITY_RADIUS = 6.0;
    public static final int GRAVITY_DURATION_TICKS = 70;           // 3.5s
    public static final float GRAVITY_DPS_DAMAGE = 3.5f;           // 每秒 3.5 魔法伤害
    public static final double GRAVITY_PULL_STRENGTH = 0.26;

    // 三技能：奥术过载
    public static final int OVERLOAD_COOLDOWN_TICKS = 440;         // 22s
    public static final int OVERLOAD_DURATION_TICKS = 140;         // 7s
    public static final int OVERLOAD_STAFF_BONUS_PCT = 35;         // 法杖全伤 +35%
    public static final double OVERLOAD_CRIT_ADD = 0.20;           // 暴击率 +20%
    public static final float OVERLOAD_SHIELD_RATIO = 0.20f;       // 20% 生命护盾
    public static final double OVERLOAD_BREAK_RADIUS = 4.0;
    public static final float OVERLOAD_BREAK_DAMAGE = 6.0f;

    // 四技能：秘法星弹幕
    public static final int BARRAGE_COOLDOWN_TICKS = 320;          // 16s
    public static final int BARRAGE_BOLT_COUNT = 5;
    public static final int BARRAGE_FIRE_INTERVAL = 3;             // 每 3 tick 一枚（总计 0.8s 内齐射）
    public static final double BARRAGE_LOCK_RANGE = 24.0;
    public static final double BARRAGE_BOLT_SPEED = 1.45;
    public static final int BARRAGE_BOLT_MAX_LIFE = 36;
    public static final float BARRAGE_BOLT_DAMAGE = 4.5f;
    public static final int BARRAGE_GLOW_TICKS = 40;               // 2s 显形

    // VFX ID 常量
    public static final String VFX_BLINK_DECOY = "mage_blink_decoy";
    public static final String VFX_GRAVITY_WELL = "mage_gravity_well";
    public static final String VFX_ARCANE_OVERLOAD = "mage_arcane_overload";
    public static final String VFX_ARCANE_OVERLOAD_BREAK = "mage_arcane_overload_break";
    public static final String VFX_STAR_BARRAGE = "mage_star_barrage";

    private static final UUID OVERLOAD_CRIT_UUID = UUID.fromString("b220c0de-2222-4000-8000-000000000201");
    private static final UUID ASTRAL_SPEED_UUID = UUID.fromString("b220c0de-2222-4000-8000-000000000202");

    private static final class GravityWell {
        final UUID casterUuid;
        final ResourceLocation dim;
        final Vec3 center;
        final int maxTicks;
        int ageTicks;
        GravityWell(UUID casterUuid, ResourceLocation dim, Vec3 center, int maxTicks) {
            this.casterUuid = casterUuid;
            this.dim = dim;
            this.center = center;
            this.maxTicks = maxTicks;
        }
    }

    private record OverloadState(long expireTick) {}

    private static final class BarrageSchedule {
        final UUID casterUuid;
        int remainingBolts;
        int tickCounter;
        BarrageSchedule(UUID casterUuid, int remainingBolts) {
            this.casterUuid = casterUuid;
            this.remainingBolts = remainingBolts;
        }
    }

    private static final class HomingBolt {
        final UUID casterUuid;
        final ResourceLocation dim;
        Vec3 pos;
        Vec3 vel;
        UUID targetUuid;
        int ageTicks;
        HomingBolt(UUID casterUuid, ResourceLocation dim, Vec3 pos, Vec3 vel, UUID targetUuid) {
            this.casterUuid = casterUuid;
            this.dim = dim;
            this.pos = pos;
            this.vel = vel;
            this.targetUuid = targetUuid;
        }
    }

    private static final List<GravityWell> GRAVITY_WELLS = new ArrayList<>();
    private static final Map<UUID, OverloadState> ACTIVE_OVERLOADS = new HashMap<>();
    private static final List<BarrageSchedule> BARRAGE_SCHEDULES = new ArrayList<>();
    private static final List<HomingBolt> HOMING_BOLTS = new ArrayList<>();

    @Override
    public void registerSkills(ClassSkillRegistry registry) {
        registry.registerSkill(new SimpleClassSkill(
            "mage_active_1", "mage", "pvp_active_skill_mage_1",
            "折跃幻影", "classskills:textures/gui/skills/mage_active_1.png", BLINK_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_BLINK_DECOY,
            ParticleTypes.PORTAL, SoundEvents.ENDERMAN_TELEPORT,
            (caster, target) -> castBlinkDecoy(caster)
        ));
        registry.registerSkill(new SimpleClassSkill(
            "mage_active_2", "mage", "pvp_active_skill_mage_2",
            "虚空引力阱", "classskills:textures/gui/skills/mage_active_2.png", GRAVITY_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_GRAVITY_WELL,
            ParticleTypes.REVERSE_PORTAL, SoundEvents.BEACON_AMBIENT,
            (caster, target) -> castGravityWell(caster)
        ));
        registry.registerSkill(new SimpleClassSkill(
            "mage_active_3", "mage", "pvp_active_skill_mage_3",
            "奥术过载", "classskills:textures/gui/skills/mage_active_3.png", OVERLOAD_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_ARCANE_OVERLOAD,
            ParticleTypes.ENCHANT, SoundEvents.BEACON_ACTIVATE,
            (caster, target) -> castArcaneOverload(caster)
        ));
        registry.registerSkill(new SimpleClassSkill(
            "mage_active_4", "mage", "pvp_active_skill_mage_4",
            "秘法星弹幕", "classskills:textures/gui/skills/mage_active_4.png", BARRAGE_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_STAR_BARRAGE,
            ParticleTypes.END_ROD, SoundEvents.AMETHYST_BLOCK_CHIME,
            (caster, target) -> castStarBarrage(caster)
        ));
    }

    // -------------------------------------------------------------------------
    // 一技能：折跃幻影
    // -------------------------------------------------------------------------
    private boolean castBlinkDecoy(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        Vec3 origin = caster.position();
        Vec3 dest = PvpCombatUtil.findSafeBlinkPos(caster, BLINK_MAX_DISTANCE);

        // 安全瞬移
        caster.fallDistance = 0f;
        caster.setDeltaMovement(Vec3.ZERO);
        caster.teleportTo(level, dest.x, dest.y, dest.z, caster.getYRot(), caster.getXRot());
        caster.hurtMarked = true;

        // 原地冰霜残影爆炸
        AABB box = new AABB(origin.x - BLINK_NOVA_RADIUS, origin.y - 2.0, origin.z - BLINK_NOVA_RADIUS,
            origin.x + BLINK_NOVA_RADIUS, origin.y + 3.5, origin.z + BLINK_NOVA_RADIUS);
        List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, box, e ->
            PvpCombatUtil.isValidEnemy(caster, e) && e.distanceToSqr(origin) <= BLINK_NOVA_RADIUS * BLINK_NOVA_RADIUS
        );

        int slowTicks = BLINK_SLOW_TICKS + (caster.getTags().contains(PassiveMechanics.TAG_MAGE_SINGULARITY) ? 10 : 0);
        int[] hitIds = new int[enemies.size()];
        for (int i = 0; i < enemies.size(); i++) {
            LivingEntity enemy = enemies.get(i);
            hitIds[i] = enemy.getId();
            PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().indirectMagic(caster, caster), BLINK_NOVA_DAMAGE, "staves");
            enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, 2, false, true, true));
            enemy.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLINK_BLIND_TICKS, 0, false, true, true));
        }

        if (caster.getTags().contains(PassiveMechanics.TAG_MAGE_ASTRAL)) {
            PvpCombatUtil.grantTempSpeed(caster, ASTRAL_SPEED_UUID, "pvp_mage_astral_haste", 0.25, 60);
        }

        level.playSound(null, BlockPos.containing(origin), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9f, 1.25f);
        level.playSound(null, caster.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 1.2f);

        PvpCombatUtil.broadcastVfx(level, origin.x, origin.y, origin.z, new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_BLINK_DECOY,
            origin.x, origin.y, origin.z,
            dest.x, dest.y, dest.z,
            (float) BLINK_NOVA_RADIUS, 35,
            caster.getId(), caster.getId(), hitIds
        ));

        caster.displayClientMessage(Component.literal(
            String.format("§b【折跃幻影】瞬移脱身，原地冰爆命中 %d 名敌人！", enemies.size())
        ), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // 二技能：虚空引力阱
    // -------------------------------------------------------------------------
    private boolean castGravityWell(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        Vec3 targetPos = PvpCombatUtil.raycastTargetPoint(caster, GRAVITY_CAST_RANGE);
        int dur = GRAVITY_DURATION_TICKS + (caster.getTags().contains(PassiveMechanics.TAG_MAGE_SINGULARITY) ? 10 : 0);
        GRAVITY_WELLS.add(new GravityWell(caster.getUUID(), level.dimension().location(), targetPos, dur));

        level.playSound(null, BlockPos.containing(targetPos), SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.PLAYERS, 1.0f, 0.7f);
        level.playSound(null, caster.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.85f, 0.85f);

        PvpCombatUtil.broadcastVfx(level, targetPos.x, targetPos.y, targetPos.z, new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_GRAVITY_WELL,
            caster.getX(), caster.getY(), caster.getZ(),
            targetPos.x, targetPos.y, targetPos.z,
            (float) GRAVITY_RADIUS, dur,
            caster.getId(), caster.getId(), new int[0]
        ));

        caster.displayClientMessage(Component.literal("§d【虚空引力阱】重力奇点展开（3.5s 持续聚怪牵引）！"), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // 三技能：奥术过载
    // -------------------------------------------------------------------------
    private boolean castArcaneOverload(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        long expire = PvpCombatUtil.overworldTime(caster.server) + OVERLOAD_DURATION_TICKS;
        ACTIVE_OVERLOADS.put(caster.getUUID(), new OverloadState(expire));

        PvpCombatUtil.applyTempClassWeaponBonus(caster, "staves", OVERLOAD_STAFF_BONUS_PCT, OVERLOAD_DURATION_TICKS);
        PvpCombatUtil.applyTransientAttributeById(
            caster, "playerstats:crit_chance", OVERLOAD_CRIT_UUID,
            "pvp_mage_overload_crit", OVERLOAD_CRIT_ADD, AttributeModifier.Operation.ADDITION
        );

        float shield = Math.max(2.0f, caster.getMaxHealth() * OVERLOAD_SHIELD_RATIO);
        PvpCombatUtil.grantTimedShield(caster, shield, OVERLOAD_DURATION_TICKS, MageSkills::onOverloadShieldBroken);

        level.playSound(null, caster.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9f, 1.35f);
        level.playSound(null, caster.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.85f, 1.15f);

        PvpCombatUtil.broadcastVfx(level, caster.getX(), caster.getY(), caster.getZ(), new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_ARCANE_OVERLOAD,
            caster.getX(), caster.getY(), caster.getZ(),
            caster.getX(), caster.getY(), caster.getZ(),
            2.2f, OVERLOAD_DURATION_TICKS,
            caster.getId(), caster.getId(), new int[] { caster.getId() }
        ));

        caster.displayClientMessage(Component.literal(
            String.format("§d【奥术过载】激活 7s：法杖伤害+35%% · 暴击率+20%% · %.1f 奥术护盾！", shield)
        ), true);
        return true;
    }

    private static void onOverloadShieldBroken(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        double cx = caster.getX(), cy = caster.getY(), cz = caster.getZ();
        AABB box = new AABB(cx - OVERLOAD_BREAK_RADIUS, cy - 2.0, cz - OVERLOAD_BREAK_RADIUS,
            cx + OVERLOAD_BREAK_RADIUS, cy + 3.0, cz + OVERLOAD_BREAK_RADIUS);
        List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, box, e ->
            PvpCombatUtil.isValidEnemy(caster, e) && e.distanceToSqr(cx, cy, cz) <= OVERLOAD_BREAK_RADIUS * OVERLOAD_BREAK_RADIUS
        );
        int[] hitIds = new int[enemies.size()];
        for (int i = 0; i < enemies.size(); i++) {
            LivingEntity enemy = enemies.get(i);
            hitIds[i] = enemy.getId();
            PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().indirectMagic(caster, caster), OVERLOAD_BREAK_DAMAGE, "staves");
            Vec3 away = enemy.position().subtract(caster.position());
            Vec3 push = new Vec3(away.x, 0.0, away.z);
            push = push.lengthSqr() > 1e-4 ? push.normalize().scale(0.95) : new Vec3(0.95, 0, 0);
            enemy.setDeltaMovement(push.x, 0.35, push.z);
            enemy.hurtMarked = true;
        }
        level.playSound(null, caster.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1.0f, 1.3f);
        PvpCombatUtil.broadcastVfx(level, cx, cy, cz, new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_ARCANE_OVERLOAD_BREAK,
            cx, cy, cz, cx, cy, cz,
            (float) OVERLOAD_BREAK_RADIUS, 18,
            caster.getId(), caster.getId(), hitIds
        ));
        caster.displayClientMessage(Component.literal("§d【奥术过载】护盾碎裂反震，击退周围敌人！"), true);
    }

    // -------------------------------------------------------------------------
    // 四技能：秘法星弹幕
    // -------------------------------------------------------------------------
    private boolean castStarBarrage(ServerPlayer caster) {
        BARRAGE_SCHEDULES.add(new BarrageSchedule(caster.getUUID(), BARRAGE_BOLT_COUNT));
        caster.serverLevel().playSound(null, caster.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.35f);

        PvpCombatUtil.broadcastVfx(caster.serverLevel(), caster.getX(), caster.getY(), caster.getZ(), new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_STAR_BARRAGE,
            caster.getX(), caster.getY(), caster.getZ(),
            caster.getX(), caster.getY(), caster.getZ(),
            2.0f, BARRAGE_BOLT_COUNT * BARRAGE_FIRE_INTERVAL + 12,
            caster.getId(), caster.getId(), new int[] { caster.getId() }
        ));

        caster.displayClientMessage(Component.literal("§b【秘法星弹幕】5 枚追踪星弹齐射！"), true);
        return true;
    }

    private LivingEntity findBarrageTarget(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        AABB box = caster.getBoundingBox().inflate(BARRAGE_LOCK_RANGE);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box, e ->
            PvpCombatUtil.isValidEnemy(caster, e) && e.distanceToSqr(caster) <= BARRAGE_LOCK_RANGE * BARRAGE_LOCK_RANGE
        );

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : candidates) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist < 0.1) continue;
            double dot = look.dot(to.scale(1.0 / dist));
            if (dot < 0.35) continue; // 前方锥形内
            double score = (1.0 - dot) * 18.0 + dist * 0.25 - (e instanceof ServerPlayer ? 2.5 : 0.0);
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    // =========================================================================
    // Tick 与战斗事件钩子
    // =========================================================================
    @Override
    public void onServerTick(MinecraftServer server) {
        long now = PvpCombatUtil.overworldTime(server);

        // 1. 奥术过载到期清理
        if (!ACTIVE_OVERLOADS.isEmpty()) {
            Iterator<Map.Entry<UUID, OverloadState>> it = ACTIVE_OVERLOADS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, OverloadState> en = it.next();
                if (now >= en.getValue().expireTick()) {
                    ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                    if (p != null) {
                        PvpCombatUtil.clearTempClassWeaponBonus(p, "staves");
                        PvpCombatUtil.removeAttributeModifierById(p, "playerstats:crit_chance", OVERLOAD_CRIT_UUID);
                        p.displayClientMessage(Component.literal("§7【奥术过载】状态结束。"), true);
                    }
                    it.remove();
                }
            }
        }

        // 2. 虚空引力阱推演
        if (!GRAVITY_WELLS.isEmpty()) {
            Iterator<GravityWell> it = GRAVITY_WELLS.iterator();
            while (it.hasNext()) {
                GravityWell well = it.next();
                well.ageTicks++;
                if (well.ageTicks > well.maxTicks) {
                    it.remove();
                    continue;
                }
                ServerPlayer caster = server.getPlayerList().getPlayer(well.casterUuid);
                if (caster == null || !caster.isAlive()) {
                    it.remove();
                    continue;
                }
                ServerLevel level = null;
                for (ServerLevel lvl : server.getAllLevels()) {
                    if (lvl.dimension().location().equals(well.dim)) {
                        level = lvl;
                        break;
                    }
                }
                if (level == null) {
                    it.remove();
                    continue;
                }

                boolean doPull = (well.ageTicks % 5 == 0);
                boolean doDmg = (well.ageTicks % 20 == 10);
                if (doPull || doDmg) {
                    AABB box = new AABB(
                        well.center.x - GRAVITY_RADIUS, well.center.y - 2.5, well.center.z - GRAVITY_RADIUS,
                        well.center.x + GRAVITY_RADIUS, well.center.y + 4.5, well.center.z + GRAVITY_RADIUS
                    );
                    List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, box, e ->
                        PvpCombatUtil.isValidEnemy(caster, e) && e.distanceToSqr(well.center) <= GRAVITY_RADIUS * GRAVITY_RADIUS
                    );
                    for (LivingEntity enemy : enemies) {
                        if (doPull) {
                            Vec3 toCenter = well.center.add(0, 0.35, 0).subtract(enemy.position());
                            double d = toCenter.length();
                            if (d > 0.45) {
                                Vec3 pull = toCenter.scale(GRAVITY_PULL_STRENGTH / d);
                                enemy.setDeltaMovement(enemy.getDeltaMovement().scale(0.5).add(pull.x, Math.min(0.12, pull.y), pull.z));
                                enemy.hurtMarked = true;
                            }
                            enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 14, 1, false, false, false));
                        }
                        if (doDmg) {
                            PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().indirectMagic(caster, caster), GRAVITY_DPS_DAMAGE, "staves");
                        }
                    }
                }
            }
        }

        // 3. 秘法星弹幕发射排程
        if (!BARRAGE_SCHEDULES.isEmpty()) {
            Iterator<BarrageSchedule> it = BARRAGE_SCHEDULES.iterator();
            while (it.hasNext()) {
                BarrageSchedule sc = it.next();
                ServerPlayer caster = server.getPlayerList().getPlayer(sc.casterUuid);
                if (caster == null || !caster.isAlive()) {
                    it.remove();
                    continue;
                }
                if (sc.tickCounter % BARRAGE_FIRE_INTERVAL == 0) {
                    int idx = BARRAGE_BOLT_COUNT - sc.remainingBolts;
                    double angleOffset = (idx - 2) * 0.42;
                    Vec3 look = caster.getLookAngle().normalize();
                    Vec3 right = look.cross(new Vec3(0, 1, 0));
                    if (right.lengthSqr() < 1e-4) right = new Vec3(1, 0, 0);
                    right = right.normalize();

                    Vec3 spawnPos = caster.getEyePosition()
                        .add(0, 0.55 + Math.abs(idx - 2) * 0.12, 0)
                        .add(right.scale(Math.sin(angleOffset) * 1.1));
                    LivingEntity locked = findBarrageTarget(caster);
                    Vec3 initialDir = locked != null
                        ? locked.getBoundingBox().getCenter().subtract(spawnPos).normalize()
                        : look;

                    HOMING_BOLTS.add(new HomingBolt(
                        caster.getUUID(),
                        caster.serverLevel().dimension().location(),
                        spawnPos,
                        initialDir.scale(BARRAGE_BOLT_SPEED),
                        locked != null ? locked.getUUID() : null
                    ));
                    caster.serverLevel().playSound(null, caster.blockPosition(), SoundEvents.ALLAY_THROW, SoundSource.PLAYERS, 0.65f, 1.3f + idx * 0.08f);
                    sc.remainingBolts--;
                    if (sc.remainingBolts <= 0) {
                        it.remove();
                        continue;
                    }
                }
                sc.tickCounter++;
            }
        }

        // 4. 追踪星弹飞行与命中判定
        if (!HOMING_BOLTS.isEmpty()) {
            Iterator<HomingBolt> it = HOMING_BOLTS.iterator();
            while (it.hasNext()) {
                HomingBolt bolt = it.next();
                bolt.ageTicks++;
                if (bolt.ageTicks > BARRAGE_BOLT_MAX_LIFE) {
                    it.remove();
                    continue;
                }
                ServerPlayer caster = server.getPlayerList().getPlayer(bolt.casterUuid);
                if (caster == null || !caster.isAlive()) {
                    it.remove();
                    continue;
                }
                ServerLevel level = null;
                for (ServerLevel lvl : server.getAllLevels()) {
                    if (lvl.dimension().location().equals(bolt.dim)) {
                        level = lvl;
                        break;
                    }
                }
                if (level == null) {
                    it.remove();
                    continue;
                }

                // 温和追踪转向
                if (bolt.targetUuid != null) {
                    var entity = level.getEntity(bolt.targetUuid);
                    if (entity instanceof LivingEntity target && target.isAlive() && !PvpCombatUtil.areAllies(caster, target)) {
                        Vec3 desired = target.getBoundingBox().getCenter().subtract(bolt.pos).normalize().scale(BARRAGE_BOLT_SPEED);
                        bolt.vel = bolt.vel.scale(0.68).add(desired.scale(0.32)).normalize().scale(BARRAGE_BOLT_SPEED);
                    }
                }

                Vec3 nextPos = bolt.pos.add(bolt.vel);
                // 视觉粒子流光（客户端后续可无缝增强）
                level.sendParticles(ParticleTypes.END_ROD, nextPos.x, nextPos.y, nextPos.z, 2, 0.04, 0.04, 0.04, 0.01);
                level.sendParticles(ParticleTypes.ENCHANT, nextPos.x, nextPos.y, nextPos.z, 3, 0.08, 0.08, 0.08, 0.02);

                // 实体碰撞检测
                AABB segBox = new AABB(bolt.pos, nextPos).inflate(0.85);
                List<LivingEntity> hits = level.getEntitiesOfClass(LivingEntity.class, segBox, e -> PvpCombatUtil.isValidEnemy(caster, e));
                if (!hits.isEmpty()) {
                    LivingEntity hit = hits.get(0);
                    PvpCombatUtil.dealCategoryDamage(caster, hit, caster.damageSources().indirectMagic(caster, caster), BARRAGE_BOLT_DAMAGE, "staves");
                    hit.addEffect(new MobEffectInstance(MobEffects.GLOWING, BARRAGE_GLOW_TICKS, 0, false, false, true));
                    level.sendParticles(ParticleTypes.FIREWORK, hit.getX(), hit.getY() + hit.getBbHeight() * 0.5, hit.getZ(), 8, 0.25, 0.25, 0.25, 0.08);
                    level.playSound(null, hit.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.8f, 1.45f);
                    it.remove();
                    continue;
                }

                // 方块碰撞销毁
                BlockPos bp = BlockPos.containing(nextPos);
                if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) {
                    level.sendParticles(ParticleTypes.CRIT, nextPos.x, nextPos.y, nextPos.z, 5, 0.15, 0.15, 0.15, 0.05);
                    it.remove();
                    continue;
                }

                bolt.pos = nextPos;
            }
        }
    }

    @Override
    public void onLivingDamage(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !sp.level().isClientSide()) {
            PvpCombatUtil.checkShieldBreak(sp);
        }
    }

    @Override
    public void clearPlayerState(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        ACTIVE_OVERLOADS.remove(id);
        PvpCombatUtil.removeAttributeModifierById(player, "playerstats:crit_chance", OVERLOAD_CRIT_UUID);
        GRAVITY_WELLS.removeIf(w -> w.casterUuid.equals(id));
        BARRAGE_SCHEDULES.removeIf(b -> b.casterUuid.equals(id));
        HOMING_BOLTS.removeIf(b -> b.casterUuid.equals(id));
    }
}
