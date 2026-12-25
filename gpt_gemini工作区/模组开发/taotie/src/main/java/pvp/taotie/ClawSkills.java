package pvp.taotie;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.classskills.core.PvpCombatUtil;

/**
 * 炼狱爪 3 个武器技能（Z / X / C）：
 * - Z (slot 1)：狱炎裂爪（CD 6s）—— 突进 6 格并挥出交叉魔武爪击（物理 7 + 魔法 4）与减速
 * - X (slot 2)：魔爪贯空（CD 9s）—— 扇形 3 道穿透魔爪剑气波（每道 8 魔法伤害，单目标最多吃 2 道）
 * - C (slot 3)：炼狱乱舞（CD 14s）—— 1.2s 内 4 段高速物理爪击 + 第 5 段重爪地裂斩杀（<=45% 血 +35% 伤）+ 25% 技能吸血
 */
public final class ClawSkills {
    private ClawSkills() {}

    public static final int TOTAL_CD_Z = 120; // 6s
    public static final int TOTAL_CD_X = 180; // 9s
    public static final int TOTAL_CD_C = 280; // 14s

    public static final String CD_Z = "taotie_claw_cd_z";
    public static final String CD_X = "taotie_claw_cd_x";
    public static final String CD_C = "taotie_claw_cd_c";

    private static final class FlurryState {
        int ticksElapsed = 0;
    }

    private static final Map<UUID, FlurryState> FLURRY = new HashMap<>();

    public static boolean holdingClaw(ServerPlayer player) {
        return player != null && player.getMainHandItem().getItem() instanceof InfernoClawItem;
    }

    public static int cd(ServerPlayer player, String key) {
        if (player == null) return 0;
        long now = player.serverLevel().getGameTime();
        return (int) Math.max(0L, player.getPersistentData().getLong(key) - now);
    }

    public static void tryCast(ServerPlayer player, int slot) {
        TaotieSkills state = TaotieManager.getState(player);
        if (state == null || !player.isAlive() || player.isSpectator() || !holdingClaw(player)) return;

        long now = player.serverLevel().getGameTime();
        switch (slot) {
            case 1 -> {
                if (cd(player, CD_Z) > 0) return;
                player.getPersistentData().putLong(CD_Z, now + TOTAL_CD_Z);
                castRendingDash(player);
            }
            case 2 -> {
                if (cd(player, CD_X) > 0) return;
                player.getPersistentData().putLong(CD_X, now + TOTAL_CD_X);
                castClawWaves(player);
            }
            case 3 -> {
                if (cd(player, CD_C) > 0) return;
                player.getPersistentData().putLong(CD_C, now + TOTAL_CD_C);
                FLURRY.put(player.getUUID(), new FlurryState());
                TaotieVfx.emit(player, TaotieVfx.CLAW_C_START, player.position().add(0, 1.0, 0), player.getLookAngle(), 0);
                player.serverLevel().playSound(null, player.blockPosition(), TaotieSounds.CLAW_C_START.get(), SoundSource.PLAYERS, 0.90F, 1.0F);
            }
            default -> { return; }
        }
        TaotieManager.syncHud(player, state);
    }

    /** Z · 狱炎裂爪：高速突进 + 路径与落点交叉爪击（物理 7 + 魔法 4） */
    private static void castRendingDash(ServerPlayer p) {
        Vec3 start = p.position();
        Vec3 look = p.getLookAngle();
        Vec3 horiz = new Vec3(look.x, 0.0, look.z);
        if (horiz.lengthSqr() < 1e-4) horiz = new Vec3(0, 0, 1);
        horiz = horiz.normalize();

        PvpCombatUtil.grantFallImmunity(p, 35);
        p.setDeltaMovement(horiz.x * 1.45D, Math.max(0.22D, look.y * 0.45D), horiz.z * 1.45D);
        p.hurtMarked = true;

        Vec3 end = start.add(horiz.scale(6.0D));
        TaotieVfx.emit(p, TaotieVfx.CLAW_Z_DASH, start.add(0, 1.0, 0), horiz, 0);
        p.serverLevel().playSound(null, p.blockPosition(), TaotieSounds.CLAW_Z_DASH.get(), SoundSource.PLAYERS, 0.95F, 1.0F);

        AABB search = new AABB(start, end).inflate(3.5D);
        Set<UUID> hit = new HashSet<>();
        for (LivingEntity target : p.serverLevel().getEntitiesOfClass(LivingEntity.class, search, e -> e != p && e.isAlive())) {
            if (PvpCombatUtil.areAllies(p, target) || !hit.add(target.getUUID())) continue;
            if (distToSegmentSqr(target.position().add(0, 0.8, 0), start.add(0, 0.8, 0), end.add(0, 0.8, 0)) <= 3.5D * 3.5D) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, true, true));
                TaotieManager.dealTaotieDamage(p, target, false, 7.0F);
                target.invulnerableTime = 0;
                TaotieManager.dealTaotieDamage(p, target, true, 4.0F);
            }
        }
    }

    /** X · 魔爪贯空：扇形发射 3 道穿透魔爪剑气波 */
    private static void castClawWaves(ServerPlayer p) {
        Vec3 eye = p.getEyePosition().add(0, -0.25, 0);
        Vec3 baseDir = p.getLookAngle().normalize();
        long castId = p.serverLevel().getGameTime();
        double[] yawOffsets = { -14.0D, 0.0D, 14.0D };

        TaotieVfx.emit(p, TaotieVfx.CLAW_X_CAST, eye, baseDir, 0);
        p.serverLevel().playSound(null, p.blockPosition(), TaotieSounds.CLAW_X_CAST.get(), SoundSource.PLAYERS, 0.95F, 1.0F);

        for (double deg : yawOffsets) {
            double rad = Math.toRadians(deg);
            double cos = Math.cos(rad);
            double sin = Math.sin(rad);
            Vec3 dir = new Vec3(
                baseDir.x * cos - baseDir.z * sin,
                baseDir.y,
                baseDir.x * sin + baseDir.z * cos
            ).normalize();

            ClawWaveEntity wave = new ClawWaveEntity(TaotieMod.CLAW_WAVE.get(), p.serverLevel());
            wave.setOwner(p);
            wave.setCastId(castId);
            wave.setPos(eye.add(dir.scale(0.8D)));
            wave.setDeltaMovement(dir.scale(1.35D));
            p.serverLevel().addFreshEntity(wave);
        }
    }

    /** C · 炼狱乱舞每 tick 驱动：第 2/7/12/17 tick 四段爪击，第 23 tick 重爪地裂斩杀 */
    public static void tickPlayer(ServerPlayer p) {
        FlurryState st = FLURRY.get(p.getUUID());
        if (st == null) return;
        if (!p.isAlive() || !holdingClaw(p)) {
            FLURRY.remove(p.getUUID());
            return;
        }
        st.ticksElapsed++;

        if (st.ticksElapsed == 2 || st.ticksElapsed == 7 || st.ticksElapsed == 12 || st.ticksElapsed == 17) {
            performFlurrySlash(p, st.ticksElapsed);
        } else if (st.ticksElapsed >= 23) {
            performFlurryFinisher(p);
            FLURRY.remove(p.getUUID());
        }
    }

    private static void performFlurrySlash(ServerPlayer p, int step) {
        Vec3 origin = p.position().add(0, 1.0, 0);
        Vec3 look = p.getLookAngle().normalize();
        double range = 4.5D;

        TaotieVfx.emit(p, TaotieVfx.CLAW_C_SLASH, origin, look, step);
        p.serverLevel().playSound(null, p.blockPosition(), TaotieSounds.CLAW_C_SLASH.get(), SoundSource.PLAYERS, 0.85F, 0.92F + step * 0.015F);

        AABB box = p.getBoundingBox().inflate(range);
        float healed = 0F;
        for (LivingEntity target : p.serverLevel().getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive())) {
            if (PvpCombatUtil.areAllies(p, target)) continue;
            Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(origin);
            double dist = to.length();
            if (dist > range) continue;
            if (dist > 1.8D && look.dot(to.normalize()) < 0.25D) continue;

            target.invulnerableTime = 0;
            float before = target.getHealth();
            if (TaotieManager.dealTaotieDamage(p, target, false, 4.5F)) {
                healed += Math.max(1.0F, before - target.getHealth()) * 0.25F;
            }
        }
        if (healed > 0F) p.heal(healed);
    }

    private static void performFlurryFinisher(ServerPlayer p) {
        Vec3 origin = p.position().add(0, 0.8, 0);
        Vec3 look = p.getLookAngle().normalize();
        Vec3 slamCenter = p.position().add(look.scale(2.2D));
        double radius = 4.8D;

        TaotieVfx.emit(p, TaotieVfx.CLAW_C_SLAM, slamCenter, look, 0);
        p.serverLevel().playSound(null, p.blockPosition(), TaotieSounds.CLAW_C_SLAM.get(), SoundSource.PLAYERS, 1.0F, 1.0F);

        AABB box = new AABB(slamCenter, slamCenter).inflate(radius);
        float healed = 0F;
        for (LivingEntity target : p.serverLevel().getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive())) {
            if (PvpCombatUtil.areAllies(p, target)) continue;
            if (target.position().distanceToSqr(slamCenter) > radius * radius) continue;

            float dmg = 9.0F;
            if (target.getHealth() <= target.getMaxHealth() * 0.45F) {
                dmg *= 1.35F;
            }
            target.invulnerableTime = 0;
            float before = target.getHealth();
            if (TaotieManager.dealTaotieDamage(p, target, true, dmg)) {
                healed += Math.max(1.5F, before - target.getHealth()) * 0.25F;
            }
            Vec3 knock = target.position().subtract(origin).normalize().scale(0.55D);
            target.setDeltaMovement(knock.x, 0.35D, knock.z);
            target.hurtMarked = true;
        }
        if (healed > 0F) p.heal(healed);
    }

    public static void clearPlayer(ServerPlayer p) {
        if (p != null) FLURRY.remove(p.getUUID());
    }

    private static double distToSegmentSqr(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSqr = ab.lengthSqr();
        if (lenSqr < 1e-6) return p.distanceToSqr(a);
        double t = Math.max(0.0D, Math.min(1.0D, p.subtract(a).dot(ab) / lenSqr));
        Vec3 proj = a.add(ab.scale(t));
        return p.distanceToSqr(proj);
    }
}
