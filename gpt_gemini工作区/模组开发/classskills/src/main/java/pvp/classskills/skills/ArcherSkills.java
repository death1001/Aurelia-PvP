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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import pvp.classskills.ActiveSkillSpec;
import pvp.classskills.ClassSkillsMod;
import pvp.classskills.core.ClassSkillRegistry;
import pvp.classskills.core.PvpCombatUtil;
import pvp.classskills.core.SimpleClassSkill;
import pvp.classskills.core.SkillModule;

import java.util.*;

/**
 * 弓箭手职业主动技能模块（4 选 3）：
 * 1. 疾风翻跃 (archer_active_1) — 高速后撤斜跃（免摔） + 原地撒 3 枚霜棘定身陷阱
 * 2. 猎鹰之眼 (archer_active_2) — 36 格锥形侦测至多 3 敌：8s 发光 + 全源易伤 +25%，自身移速 +20%
 * 3. 穿云狙杀箭 (archer_active_3) — 48 格穿透光矢，基础 12 伤且距离越远伤越高（最高 +12，吃弓箭加成与暴击）
 * 4. 苍穹箭雨 (archer_active_4) — 32 格落点降下 3s/4 波疾风箭雨（半径 6m，每波 4.5 弓箭伤 + 减速）
 */
public final class ArcherSkills implements SkillModule {
    // =========================================================================
    // ★ 弓箭手技能调参常量区 ★
    // =========================================================================
    // 一技能：疾风翻跃
    public static final int WIND_LEAP_COOLDOWN_TICKS = 260;        // 13s
    public static final double WIND_LEAP_BACK_SPEED = 1.32;
    public static final double WIND_LEAP_UP_SPEED = 0.52;
    public static final int WIND_LEAP_FALL_IMMUNE_TICKS = 45;
    public static final int TRAP_DURATION_TICKS = 120;             // 6s
    public static final double TRAP_TRIGGER_RADIUS = 1.8;
    public static final float TRAP_DAMAGE = 6.0f;
    public static final int TRAP_ROOT_TICKS = 36;                  // 1.8s 定身

    // 二技能：猎鹰之眼
    public static final int HAWK_MARK_COOLDOWN_TICKS = 360;        // 18s
    public static final double HAWK_SCAN_RANGE = 36.0;
    public static final double HAWK_CONE_COS = 0.88;               // 约 28° 半角
    public static final int HAWK_MAX_TARGETS = 3;
    public static final int HAWK_DURATION_TICKS = 160;             // 8s
    public static final float HAWK_VULNERABILITY_MULT = 1.25f;     // 全源易伤 +25%
    public static final double HAWK_SELF_SPEED_MULT = 0.20;        // 自身移速 +20%

    // 三技能：穿云狙杀箭
    public static final int SNIPE_COOLDOWN_TICKS = 320;            // 16s
    public static final double SNIPE_MAX_RANGE = 48.0;
    public static final double SNIPE_HIT_RADIUS = 0.85;
    public static final float SNIPE_BASE_DAMAGE = 12.0f;
    public static final double SNIPE_FALLOFF_START_DIST = 10.0;
    public static final float SNIPE_PER_BLOCK_BONUS = 0.40f;
    public static final float SNIPE_MAX_DIST_BONUS = 12.0f;        // 最高 24 基础伤害

    // 四技能：苍穹箭雨
    public static final int ARROW_RAIN_COOLDOWN_TICKS = 440;       // 22s
    public static final double ARROW_RAIN_CAST_RANGE = 32.0;
    public static final double ARROW_RAIN_RADIUS = 6.0;
    public static final int ARROW_RAIN_DURATION_TICKS = 60;        // 3s（4 波：10/25/40/55t）
    public static final float ARROW_RAIN_WAVE_DAMAGE = 4.5f;
    public static final int ARROW_RAIN_SLOW_TICKS = 25;

    // VFX ID 常量
    public static final String VFX_WIND_LEAP = "archer_wind_leap";
    public static final String VFX_TRAP_TRIGGER = "archer_wind_leap_trap";
    public static final String VFX_HAWK_MARK = "archer_hawk_mark";
    public static final String VFX_PIERCING_SNIPE = "archer_piercing_snipe";
    public static final String VFX_ARROW_RAIN = "archer_arrow_rain";

    private static final UUID HAWK_SPEED_UUID = UUID.fromString("c330c0de-3333-4000-8000-000000000301");
    private static final UUID SKIRMISHER_SPEED_UUID = UUID.fromString("c330c0de-3333-4000-8000-000000000302");

    private static final class FrostTrap {
        final UUID casterUuid;
        final ResourceLocation dim;
        final Vec3 pos;
        final long expireTick;
        FrostTrap(UUID casterUuid, ResourceLocation dim, Vec3 pos, long expireTick) {
            this.casterUuid = casterUuid;
            this.dim = dim;
            this.pos = pos;
            this.expireTick = expireTick;
        }
    }

    private record HawkMark(UUID casterUuid, long expireTick) {}
    private record HawkSpeedBuff(long expireTick) {}

    private static final class ArrowRainZone {
        final UUID casterUuid;
        final ResourceLocation dim;
        final Vec3 center;
        int ageTicks;
        ArrowRainZone(UUID casterUuid, ResourceLocation dim, Vec3 center) {
            this.casterUuid = casterUuid;
            this.dim = dim;
            this.center = center;
        }
    }

    private static final List<FrostTrap> FROST_TRAPS = new ArrayList<>();
    private static final Map<UUID, HawkMark> HAWK_MARKS = new HashMap<>();
    private static final Map<UUID, HawkSpeedBuff> HAWK_SPEED_BUFFS = new HashMap<>();
    private static final List<ArrowRainZone> ARROW_RAINS = new ArrayList<>();

    public static boolean clearHawkMark(LivingEntity target) {
        if (target == null) return false;
        return HAWK_MARKS.remove(target.getUUID()) != null;
    }

    @Override
    public void registerSkills(ClassSkillRegistry registry) {
        registry.registerSkill(new SimpleClassSkill(
            "archer_active_1", "archer", "pvp_active_skill_archer_1",
            "疾风翻跃", "classskills:textures/gui/skills/archer_active_1.png", WIND_LEAP_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_WIND_LEAP,
            ParticleTypes.CLOUD, SoundEvents.PHANTOM_FLAP,
            (caster, target) -> castWindLeap(caster)
        ));
        registry.registerSkill(new SimpleClassSkill(
            "archer_active_2", "archer", "pvp_active_skill_archer_2",
            "猎鹰之眼", "classskills:textures/gui/skills/archer_active_2.png", HAWK_MARK_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_HAWK_MARK,
            ParticleTypes.GLOW, SoundEvents.EXPERIENCE_ORB_PICKUP,
            (caster, target) -> castHawkMark(caster)
        ));
        registry.registerSkill(new SimpleClassSkill(
            "archer_active_3", "archer", "pvp_active_skill_archer_3",
            "穿云狙杀箭", "classskills:textures/gui/skills/archer_active_3.png", SNIPE_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_PIERCING_SNIPE,
            ParticleTypes.CRIT, SoundEvents.CROSSBOW_SHOOT,
            (caster, target) -> castPiercingSnipe(caster)
        ));
        registry.registerSkill(new SimpleClassSkill(
            "archer_active_4", "archer", "pvp_active_skill_archer_4",
            "苍穹箭雨", "classskills:textures/gui/skills/archer_active_4.png", ARROW_RAIN_COOLDOWN_TICKS,
            ActiveSkillSpec.TargetMode.INSTANT, VFX_ARROW_RAIN,
            ParticleTypes.CLOUD, SoundEvents.ARROW_SHOOT,
            (caster, target) -> castArrowRain(caster)
        ));
    }

    // -------------------------------------------------------------------------
    // 一技能：疾风翻跃（后撤斜跃 + 3 枚霜棘定身陷阱）
    // -------------------------------------------------------------------------
    private boolean castWindLeap(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        Vec3 origin = caster.position();
        Vec3 look = caster.getLookAngle();
        Vec3 forward = new Vec3(look.x, 0.0, look.z);
        if (forward.lengthSqr() < 1e-4) {
            forward = Vec3.directionFromRotation(0f, caster.getYRot());
        }
        forward = forward.normalize();
        Vec3 backward = forward.scale(-1.0);

        // 1. 高速后撤斜跃 + 短暂免摔
        caster.fallDistance = 0f;
        PvpCombatUtil.grantFallImmunity(caster, WIND_LEAP_FALL_IMMUNE_TICKS);
        caster.setDeltaMovement(backward.x * WIND_LEAP_BACK_SPEED, WIND_LEAP_UP_SPEED, backward.z * WIND_LEAP_BACK_SPEED);
        caster.hurtMarked = true;
        if (caster.getTags().contains(PassiveMechanics.TAG_ARCHER_SKIRMISHER)) {
            PvpCombatUtil.grantTempSpeed(caster, SKIRMISHER_SPEED_UUID, "pvp_archer_skirmisher_haste", 0.20, 60);
        }

        // 2. 在起跳点前方扇形布置 3 枚霜棘陷阱
        long expire = PvpCombatUtil.overworldTime(caster.server) + TRAP_DURATION_TICKS;
        double[] angles = new double[] { -0.48, 0.0, 0.48 };
        for (double ang : angles) {
            double cos = Math.cos(ang), sin = Math.sin(ang);
            double fx = forward.x * cos - forward.z * sin;
            double fz = forward.x * sin + forward.z * cos;
            Vec3 trapPos = snapToGround(level, origin.x + fx * 1.85, origin.y, origin.z + fz * 1.85);
            FROST_TRAPS.add(new FrostTrap(caster.getUUID(), level.dimension().location(), trapPos, expire));
        }

        level.playSound(null, caster.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.0f, 1.35f);
        level.playSound(null, caster.blockPosition(), SoundEvents.TRIPWIRE_ATTACH, SoundSource.PLAYERS, 0.9f, 1.2f);

        Vec3 trapCenter = origin.add(forward.scale(1.85));
        PvpCombatUtil.broadcastVfx(level, origin.x, origin.y, origin.z, new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_WIND_LEAP,
            origin.x, origin.y, origin.z,
            trapCenter.x, trapCenter.y, trapCenter.z,
            (float) TRAP_TRIGGER_RADIUS, TRAP_DURATION_TICKS,
            caster.getId(), caster.getId(), new int[] { caster.getId() }
        ));

        caster.displayClientMessage(Component.literal("§a【疾风翻跃】后撤脱离并布下 3 枚霜棘陷阱（6s）！"), true);
        return true;
    }

    private static Vec3 snapToGround(ServerLevel level, double x, double y, double z) {
        BlockPos start = BlockPos.containing(x, y + 1.0, z);
        for (int dy = 0; dy <= 5; dy++) {
            BlockPos below = start.below(dy);
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return new Vec3(x, below.getY() + 1.0, z);
            }
        }
        return new Vec3(x, y, z);
    }

    // -------------------------------------------------------------------------
    // 二技能：猎鹰之眼（36 格锥形侦测 + 发光 + 全源易伤 +25% + 自身加速）
    // -------------------------------------------------------------------------
    private boolean castHawkMark(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();

        AABB scanBox = caster.getBoundingBox().inflate(HAWK_SCAN_RANGE);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, scanBox, e -> {
            if (!PvpCombatUtil.isValidEnemy(caster, e)) return false;
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist < 0.1 || dist > HAWK_SCAN_RANGE) return false;
            return look.dot(to.scale(1.0 / dist)) >= HAWK_CONE_COS;
        });

        // 优先玩家，再按准星夹角排序
        candidates.sort((a, b) -> {
            boolean pa = a instanceof ServerPlayer;
            boolean pb = b instanceof ServerPlayer;
            if (pa != pb) return pa ? -1 : 1;
            double da = look.dot(a.getBoundingBox().getCenter().subtract(eye).normalize());
            double db = look.dot(b.getBoundingBox().getCenter().subtract(eye).normalize());
            return Double.compare(db, da);
        });

        int count = Math.min(HAWK_MAX_TARGETS, candidates.size());
        long expire = PvpCombatUtil.overworldTime(caster.server) + HAWK_DURATION_TICKS;
        int[] markedIds = new int[count];
        for (int i = 0; i < count; i++) {
            LivingEntity enemy = candidates.get(i);
            markedIds[i] = enemy.getId();
            enemy.addEffect(new MobEffectInstance(MobEffects.GLOWING, HAWK_DURATION_TICKS, 0, false, false, true));
            HAWK_MARKS.put(enemy.getUUID(), new HawkMark(caster.getUUID(), expire));
            if (enemy instanceof ServerPlayer ep) {
                ep.displayClientMessage(Component.literal("§e你被【猎鹰之眼】标记 8 秒（显形且承受伤害 +25%）！"), true);
            }
        }

        // 自身移速 +20%（8s）
        HAWK_SPEED_BUFFS.put(caster.getUUID(), new HawkSpeedBuff(expire));
        PvpCombatUtil.applyTransientAttribute(
            caster, Attributes.MOVEMENT_SPEED, HAWK_SPEED_UUID,
            "pvp_archer_hawk_speed", HAWK_SELF_SPEED_MULT, AttributeModifier.Operation.MULTIPLY_BASE
        );

        Vec3 pulseEnd = eye.add(look.scale(HAWK_SCAN_RANGE));
        level.playSound(null, caster.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9f, 1.55f);
        level.playSound(null, caster.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85f, 1.4f);

        PvpCombatUtil.broadcastVfx(level, caster.getX(), caster.getY(), caster.getZ(), new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_HAWK_MARK,
            eye.x, eye.y, eye.z,
            pulseEnd.x, pulseEnd.y, pulseEnd.z,
            (float) HAWK_SCAN_RANGE, HAWK_DURATION_TICKS,
            caster.getId(), count > 0 ? markedIds[0] : caster.getId(), markedIds
        ));

        caster.displayClientMessage(Component.literal(
            String.format("§e【猎鹰之眼】标记 %d 名猎物（8s 显形+全源易伤25%%），自身移速+20%%！", count)
        ), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // 三技能：穿云狙杀箭（48 格穿透光矢 + 距离递增伤害）
    // -------------------------------------------------------------------------
    private boolean castPiercingSnipe(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        Vec3 start = caster.getEyePosition().add(caster.getLookAngle().scale(0.4));
        Vec3 dir = caster.getLookAngle().normalize();
        Vec3 maxEnd = start.add(dir.scale(SNIPE_MAX_RANGE));

        BlockHitResult blockHit = level.clip(new ClipContext(start, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 end = blockHit.getType() == HitResult.Type.MISS ? maxEnd : blockHit.getLocation();
        double rayLen = start.distanceTo(end);

        AABB broadBox = new AABB(start, end).inflate(SNIPE_HIT_RADIUS + 1.0);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, broadBox, e -> PvpCombatUtil.isValidEnemy(caster, e));

        List<LivingEntity> hitList = new ArrayList<>();
        for (LivingEntity enemy : candidates) {
            Vec3 center = enemy.getBoundingBox().getCenter();
            Vec3 rel = center.subtract(start);
            double proj = rel.dot(dir);
            if (proj < 0.0 || proj > rayLen) continue;
            Vec3 closest = start.add(dir.scale(proj));
            double radiusCheck = Math.max(SNIPE_HIT_RADIUS, enemy.getBbWidth() * 0.5 + 0.45);
            if (enemy.getBoundingBox().inflate(radiusCheck).contains(closest) || closest.distanceTo(center) <= radiusCheck + enemy.getBbHeight() * 0.45) {
                hitList.add(enemy);
            }
        }
        hitList.sort(Comparator.comparingDouble(e -> e.distanceToSqr(start)));

        int[] hitIds = new int[hitList.size()];
        float maxDealtBase = 0f;
        for (int i = 0; i < hitList.size(); i++) {
            LivingEntity enemy = hitList.get(i);
            hitIds[i] = enemy.getId();
            double dist = Math.sqrt(enemy.distanceToSqr(start));
            float distBonus = (float) Math.max(0.0, Math.min(SNIPE_MAX_DIST_BONUS, (dist - SNIPE_FALLOFF_START_DIST) * SNIPE_PER_BLOCK_BONUS));
            float rawDamage = SNIPE_BASE_DAMAGE + distBonus;
            maxDealtBase = Math.max(maxDealtBase, rawDamage);

            PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().playerAttack(caster), rawDamage, "bows");
            level.playSound(null, enemy.blockPosition(), SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 1.0f, 1.35f);
        }

        level.playSound(null, caster.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0f, 1.35f);
        level.playSound(null, caster.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.45f, 1.6f);

        PvpCombatUtil.broadcastVfx(level, start.x, start.y, start.z, new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_PIERCING_SNIPE,
            start.x, start.y, start.z,
            end.x, end.y, end.z,
            (float) SNIPE_HIT_RADIUS, 22,
            caster.getId(), hitIds.length > 0 ? hitIds[0] : caster.getId(), hitIds
        ));

        if (hitList.isEmpty()) {
            caster.displayClientMessage(Component.literal("§a【穿云狙杀箭】穿空而过！"), true);
        } else {
            caster.displayClientMessage(Component.literal(
                String.format("§a【穿云狙杀箭】穿透命中 %d 名敌人（最高基础伤 %.1f）！", hitList.size(), maxDealtBase)
            ), true);
        }
        return true;
    }

    // -------------------------------------------------------------------------
    // 四技能：苍穹箭雨（32 格落点 3s/4 波箭雨封锁）
    // -------------------------------------------------------------------------
    private boolean castArrowRain(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        Vec3 center = PvpCombatUtil.raycastTargetPoint(caster, ARROW_RAIN_CAST_RANGE);
        ARROW_RAINS.add(new ArrowRainZone(caster.getUUID(), level.dimension().location(), center));

        level.playSound(null, caster.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0f, 0.85f);
        level.playSound(null, BlockPos.containing(center), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.7f, 1.4f);

        PvpCombatUtil.broadcastVfx(level, center.x, center.y, center.z, new ClassSkillsMod.S2CSkillVfxPacket(
            VFX_ARROW_RAIN,
            caster.getX(), caster.getY(), caster.getZ(),
            center.x, center.y, center.z,
            (float) ARROW_RAIN_RADIUS, ARROW_RAIN_DURATION_TICKS,
            caster.getId(), caster.getId(), new int[0]
        ));

        caster.displayClientMessage(Component.literal("§a【苍穹箭雨】箭雨领域展开（3s · 4 波覆盖打击）！"), true);
        return true;
    }

    // =========================================================================
    // Tick 与战斗事件钩子
    // =========================================================================
    @Override
    public void onServerTick(MinecraftServer server) {
        long now = PvpCombatUtil.overworldTime(server);

        // 1. 猎鹰移速到期清理
        if (!HAWK_SPEED_BUFFS.isEmpty()) {
            Iterator<Map.Entry<UUID, HawkSpeedBuff>> it = HAWK_SPEED_BUFFS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, HawkSpeedBuff> en = it.next();
                if (now >= en.getValue().expireTick()) {
                    ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                    if (p != null) {
                        PvpCombatUtil.removeAttributeModifier(p, Attributes.MOVEMENT_SPEED, HAWK_SPEED_UUID);
                    }
                    it.remove();
                }
            }
        }

        // 2. 猎鹰标记过期清理
        if (!HAWK_MARKS.isEmpty()) {
            HAWK_MARKS.entrySet().removeIf(en -> now >= en.getValue().expireTick());
        }

        // 3. 霜棘陷阱触发检测
        if (!FROST_TRAPS.isEmpty()) {
            Iterator<FrostTrap> it = FROST_TRAPS.iterator();
            while (it.hasNext()) {
                FrostTrap trap = it.next();
                if (now >= trap.expireTick) {
                    it.remove();
                    continue;
                }
                ServerPlayer caster = server.getPlayerList().getPlayer(trap.casterUuid);
                if (caster == null || !caster.isAlive()) {
                    it.remove();
                    continue;
                }
                ServerLevel level = findLevel(server, trap.dim);
                if (level == null) {
                    it.remove();
                    continue;
                }

                // 每 6 tick 刷一次微弱地表霜棘粒子，提醒位置
                if (now % 6 == 0) {
                    level.sendParticles(ParticleTypes.SNOWFLAKE, trap.pos.x, trap.pos.y + 0.12, trap.pos.z, 2, 0.35, 0.05, 0.35, 0.01);
                }

                AABB triggerBox = new AABB(
                    trap.pos.x - TRAP_TRIGGER_RADIUS, trap.pos.y - 0.8, trap.pos.z - TRAP_TRIGGER_RADIUS,
                    trap.pos.x + TRAP_TRIGGER_RADIUS, trap.pos.y + 2.0, trap.pos.z + TRAP_TRIGGER_RADIUS
                );
                List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, triggerBox, e -> PvpCombatUtil.isValidEnemy(caster, e));
                if (!victims.isEmpty()) {
                    int[] hitIds = new int[victims.size()];
                    for (int i = 0; i < victims.size(); i++) {
                        LivingEntity enemy = victims.get(i);
                        hitIds[i] = enemy.getId();
                        PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().playerAttack(caster), TRAP_DAMAGE, "bows");
                        PvpCombatUtil.applyRoot(enemy, server, TRAP_ROOT_TICKS);
                        if (enemy instanceof ServerPlayer ep) {
                            ep.displayClientMessage(Component.literal("§b你踩中【霜棘陷阱】，被定身 1.8 秒！"), true);
                        }
                    }
                    level.playSound(null, BlockPos.containing(trap.pos), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9f, 1.4f);
                    PvpCombatUtil.broadcastVfx(level, trap.pos.x, trap.pos.y, trap.pos.z, new ClassSkillsMod.S2CSkillVfxPacket(
                        VFX_TRAP_TRIGGER,
                        trap.pos.x, trap.pos.y, trap.pos.z,
                        trap.pos.x, trap.pos.y, trap.pos.z,
                        (float) TRAP_TRIGGER_RADIUS, TRAP_ROOT_TICKS,
                        caster.getId(), hitIds[0], hitIds
                    ));
                    it.remove();
                }
            }
        }

        // 4. 苍穹箭雨 4 波伤害结算（第 10/25/40/55 tick）
        if (!ARROW_RAINS.isEmpty()) {
            Iterator<ArrowRainZone> it = ARROW_RAINS.iterator();
            while (it.hasNext()) {
                ArrowRainZone zone = it.next();
                zone.ageTicks++;
                if (zone.ageTicks > ARROW_RAIN_DURATION_TICKS) {
                    it.remove();
                    continue;
                }
                ServerPlayer caster = server.getPlayerList().getPlayer(zone.casterUuid);
                if (caster == null || !caster.isAlive()) {
                    it.remove();
                    continue;
                }
                ServerLevel level = findLevel(server, zone.dim);
                if (level == null) {
                    it.remove();
                    continue;
                }

                if (zone.ageTicks == 10 || zone.ageTicks == 25 || zone.ageTicks == 40 || zone.ageTicks == 55) {
                    AABB box = new AABB(
                        zone.center.x - ARROW_RAIN_RADIUS, zone.center.y - 2.0, zone.center.z - ARROW_RAIN_RADIUS,
                        zone.center.x + ARROW_RAIN_RADIUS, zone.center.y + 6.0, zone.center.z + ARROW_RAIN_RADIUS
                    );
                    List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, box, e ->
                        PvpCombatUtil.isValidEnemy(caster, e) && horizontalDistSq(e.position(), zone.center) <= ARROW_RAIN_RADIUS * ARROW_RAIN_RADIUS
                    );
                    for (LivingEntity enemy : enemies) {
                        PvpCombatUtil.dealCategoryDamage(caster, enemy, caster.damageSources().playerAttack(caster), ARROW_RAIN_WAVE_DAMAGE, "bows");
                        enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ARROW_RAIN_SLOW_TICKS, 0, false, false, true));
                    }
                    level.playSound(null, BlockPos.containing(zone.center), SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 1.0f, 1.15f);
                }
            }
        }
    }

    @Override
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0f) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || victim.getServer() == null) return;

        // 1. 疾风翻跃短暂免摔保护
        if (victim instanceof ServerPlayer sp && event.getSource().getMsgId().equals("fall") && PvpCombatUtil.isFallImmune(sp)) {
            event.setCanceled(true);
            return;
        }

        // 2. 猎鹰之眼：标记目标承受全源非友方伤害 +25%
        HawkMark mark = HAWK_MARKS.get(victim.getUUID());
        if (mark != null) {
            long now = PvpCombatUtil.overworldTime(victim.getServer());
            if (now >= mark.expireTick()) {
                HAWK_MARKS.remove(victim.getUUID());
            } else {
                Entity src = event.getSource().getEntity();
                if (src == null || !PvpCombatUtil.areAllies(src, victim)) {
                    event.setAmount(event.getAmount() * HAWK_VULNERABILITY_MULT);
                }
            }
        }
    }

    @Override
    public void clearPlayerState(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        HAWK_SPEED_BUFFS.remove(id);
        HAWK_MARKS.remove(id);
        PvpCombatUtil.removeAttributeModifier(player, Attributes.MOVEMENT_SPEED, HAWK_SPEED_UUID);
        FROST_TRAPS.removeIf(t -> t.casterUuid.equals(id));
        ARROW_RAINS.removeIf(z -> z.casterUuid.equals(id));
    }

    private static ServerLevel findLevel(MinecraftServer server, ResourceLocation dim) {
        for (ServerLevel lvl : server.getAllLevels()) {
            if (lvl.dimension().location().equals(dim)) return lvl;
        }
        return null;
    }

    private static double horizontalDistSq(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return dx * dx + dz * dz;
    }
}
