package pvp.hulk.ability;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.hulk.AllyCheck;
import pvp.hulk.HulkMod;
import pvp.hulk.network.HulkStatePacket;
import pvp.hulk.network.HulkVfxPacket;

import java.util.List;

/**
 * 玩家变身浩克的 3 个专属技能核心结算逻辑：
 *  1. 超级跳跃（V，10s CD）：强化 jump 动画，垂直起跳可达 20 格；落地瞬间触发半径 6 格冲击波（10 伤害 + 击飞）。
 *  2. 狂暴重击（B，20s CD）：smash 动画，赋予 10s 狂暴（idle/walk/run/attack 动作速度 +50% + 攻速/移速增益）。
 *  3. 浩克怒吼（R，30s CD）：roar 动画（展开 3D 声波环），正前方 90° 扇形 14 格内所有敌方 20 伤害 + 强力击飞数十格。
 */
public final class HulkSkillActions {

    /** MC 1.20.1 竖直物理标定：vy=2.00 实测最高点 20.02 格。 */
    public static final double SUPER_JUMP_VY = 2.00D;
    public static final double LAND_SLAM_RADIUS = 6.0D;
    public static final float  LAND_SLAM_DAMAGE = 10.0F;

    /** 浩克怒吼正前方 90° 扇形（半角 45°，cos(45°)=0.70710678），最大距离 14 格。 */
    public static final double ROAR_RANGE = 14.0D;
    public static final double ROAR_HALF_ANGLE_COS = Math.cos(Math.toRadians(45.0D));
    public static final float  ROAR_DAMAGE = 20.0F;
    /** 物理标定：水平 3.0 + 垂直 1.0 => 空气阻力 0.91 下飞出约 30.2 格（数十格）。 */
    public static final double ROAR_KB_HORIZ = 3.0D;
    public static final double ROAR_KB_VERT  = 1.0D;

    private HulkSkillActions() {}

    /** 纯几何判定：targetPos 是否位于 origin 朝 forwardHoriz 的 90° 扇形（半角 45°）且在 range 内。 */
    public static boolean isInRoarCone(Vec3 origin, Vec3 forwardHoriz, Vec3 targetPos, double range) {
        double dy = Math.abs(targetPos.y - origin.y);
        if (dy > 6.5D) return false;
        Vec3 delta = new Vec3(targetPos.x - origin.x, 0.0D, targetPos.z - origin.z);
        double distSq = delta.lengthSqr();
        if (distSq > range * range) return false;
        if (distSq < 2.25D) return true; // 贴脸 1.5 格内直接命中
        Vec3 fwd = new Vec3(forwardHoriz.x, 0.0D, forwardHoriz.z);
        if (fwd.lengthSqr() < 1.0e-6D) return false;
        double dot = delta.normalize().dot(fwd.normalize());
        return dot >= ROAR_HALF_ANGLE_COS;
    }

    public static void castSuperJump(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        Vec3 cur = sp.getDeltaMovement();
        Vec3 lookHoriz = horizontalLook(sp);
        double vx = Mth.clamp(cur.x * 1.15D + lookHoriz.x * 0.25D, -0.9D, 0.9D);
        double vz = Mth.clamp(cur.z * 1.15D + lookHoriz.z * 0.25D, -0.9D, 0.9D);

        sp.setDeltaMovement(vx, SUPER_JUMP_VY, vz);
        sp.hurtMarked = true;
        sp.hasImpulse = true;
        sp.resetFallDistance();

        HulkAbilities.markSuperJumping(sp);
        HulkAbilities.triggerSkillAnim(sp, HulkStatePacket.ACTION_SUPER_JUMP, 32);

        sl.playSound(null, sp.blockPosition(), HulkMod.SOUND_SUPER_JUMP.get(), SoundSource.PLAYERS, 1.35F, 0.95F);
        HulkVfxPacket.sendToTracking(sl, sp.position(), HulkVfxPacket.TYPE_SUPER_JUMP, 3.0F, lookHoriz);
    }

    public static void executeLandingShockwave(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        Vec3 center = sp.position();
        AABB box = sp.getBoundingBox().inflate(LAND_SLAM_RADIUS, 3.5D, LAND_SLAM_RADIUS);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> !AllyCheck.isFriendly(sp, e) && e.position().distanceTo(center) <= LAND_SLAM_RADIUS);

        for (LivingEntity target : targets) {
            Vec3 away = target.position().subtract(center).multiply(1.0D, 0.0D, 1.0D);
            if (away.lengthSqr() < 1.0e-4D) away = horizontalLook(sp);
            else away = away.normalize();

            target.hurt(sp.damageSources().playerAttack(sp), LAND_SLAM_DAMAGE);
            target.setDeltaMovement(away.x * 1.65D, 0.85D, away.z * 1.65D);
            target.hurtMarked = true;
            target.hasImpulse = true;
        }

        sl.playSound(null, sp.blockPosition(), HulkMod.SOUND_LAND_SLAM.get(), SoundSource.PLAYERS, 1.55F, 0.85F);
        HulkVfxPacket.sendToTracking(sl, center, HulkVfxPacket.TYPE_LAND_SLAM, (float) LAND_SLAM_RADIUS, horizontalLook(sp));
    }

    public static void castRageSmash(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        sp.addEffect(new MobEffectInstance(
                HulkMod.RAGE_EFFECT.get(), SkillCooldowns.RAGE_DURATION_TICKS, 0, false, true, true));
        HulkAbilities.activateRage(sp, SkillCooldowns.RAGE_DURATION_TICKS);
        HulkAbilities.triggerSkillAnim(sp, HulkStatePacket.ACTION_SMASH, 30);

        sl.playSound(null, sp.blockPosition(), HulkMod.SOUND_SMASH_RAGE.get(), SoundSource.PLAYERS, 1.4F, 0.92F);
        HulkVfxPacket.sendToTracking(sl, sp.position(), HulkVfxPacket.TYPE_SMASH, 4.5F, horizontalLook(sp));
    }

    public static void castHulkRoar(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        HulkAbilities.triggerSkillAnim(sp, HulkStatePacket.ACTION_ROAR, 43);
        HulkAbilities.scheduleRoarBurst(sp, 10); // 0.50s 对齐模型声波环脉冲出嘴帧
        sl.playSound(null, sp.blockPosition(), HulkMod.SOUND_ROAR.get(), SoundSource.PLAYERS, 1.7F, 0.88F);
    }

    public static void executeRoarCone(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        Vec3 origin = sp.position();
        Vec3 fwd = horizontalLook(sp);
        AABB box = sp.getBoundingBox().inflate(ROAR_RANGE, 6.5D, ROAR_RANGE);

        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> !AllyCheck.isFriendly(sp, e) && isInRoarCone(origin, fwd, e.position(), ROAR_RANGE));

        for (LivingEntity target : targets) {
            Vec3 away = target.position().subtract(origin).multiply(1.0D, 0.0D, 1.0D);
            Vec3 launchDir = away.lengthSqr() > 1.0e-4D ? away.normalize().scale(0.65D).add(fwd.scale(0.35D)).normalize() : fwd;

            target.hurt(sp.damageSources().playerAttack(sp), ROAR_DAMAGE);
            // 在 hurt() 之后覆写击飞速度，避免被原版击退抗性/受伤默认击退吞掉
            target.setDeltaMovement(launchDir.x * ROAR_KB_HORIZ, ROAR_KB_VERT, launchDir.z * ROAR_KB_HORIZ);
            target.hurtMarked = true;
            target.hasImpulse = true;
        }

        HulkVfxPacket.sendToTracking(sl, sp.getEyePosition(), HulkVfxPacket.TYPE_ROAR, (float) ROAR_RANGE, fwd);
    }

    public static Vec3 horizontalLook(ServerPlayer sp) {
        Vec3 look = sp.getLookAngle();
        Vec3 h = new Vec3(look.x, 0.0D, look.z);
        if (h.lengthSqr() > 1.0e-5D) return h.normalize();
        float yawRad = sp.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
    }
}
