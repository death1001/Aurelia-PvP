package pvp.thanos.ability;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.thanos.AllyCheck;
import pvp.thanos.ThanosMath;
import pvp.thanos.ThanosMod;
import pvp.thanos.entity.ThanosIllusionEntity;
import pvp.thanos.network.ThanosStatePacket;
import pvp.thanos.network.ThanosVfxPacket;

import java.util.List;

/**
 * 玩家变身灭霸 6 大无限宝石技能执行逻辑：
 *  1. V 力量宝石：200% 强化攻击（空手 8 -> 16），紫光粒子 + 强击退，命中写入 5s CD
 *  2. B 空间宝石：20 格视线射线安全瞬移（遇方块/液体即停并回退），5s CD
 *  3. R 时间宝石：10s 预知状态，下一次伤害归零 + 绿光残影，消耗后 10s CD
 *  4. Z 现实宝石：召唤 3 个 10 血无攻击灭霸虚影（10s），20s CD
 *  5. X 六宝石射线：持续 5s 可转向 20 格光束，每 0.5s 6 伤（单目标上限 5 次 = 30 伤），30s CD
 *  6. C 打响指：1s 不可打断前摇，半径 10 格 20 点穿甲可抗性减免伤害 + 击退，5 分钟 CD
 */
public final class ThanosSkillActions {

    private ThanosSkillActions() {}

    /** 技能 1｜力量宝石（V 键）：返回是否命中目标（命中后立即写入 5 秒冷却）。 */
    public static boolean castPowerStone(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        ThanosAbilities.triggerSkillAnim(sp, ThanosStatePacket.ACTION_ATTACK, 10);

        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        if ((sp.getMainHandItem().isEmpty() || pvp.thanos.item.ThanosMorphStorage.isSessionMorpher(sp.getMainHandItem())) && baseDmg < 8.0D) {
            baseDmg = 8.0D;
        }
        float boostedDmg = (float) (baseDmg * 2.0D);

        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getLookAngle().normalize();
        double range = 4.6D;
        AABB search = sp.getBoundingBox().expandTowards(look.scale(range)).inflate(1.6D);

        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, search,
                e -> e != sp && e.isAlive() && !AllyCheck.isFriendly(sp, e));

        boolean hitAny = false;
        Vec3 impactCenter = eye.add(look.scale(2.8D));
        for (LivingEntity target : targets) {
            Vec3 to = target.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > range + 0.8D || dist < 1.0e-4D) continue;
            double dot = to.normalize().dot(look);
            if (dot < 0.35D && dist > 1.8D) continue;

            if (target.hurt(sp.damageSources().playerAttack(sp), boostedDmg)) {
                hitAny = true;
                impactCenter = target.getBoundingBox().getCenter();
                Vec3 horiz = new Vec3(look.x, 0.0D, look.z);
                if (horiz.lengthSqr() > 1.0e-4D) horiz = horiz.normalize();
                else horiz = new Vec3(1.0D, 0.0D, 0.0D);
                // 强击退
                target.setDeltaMovement(horiz.x * 1.45D, Math.max(target.getDeltaMovement().y, 0.52D), horiz.z * 1.45D);
                target.hurtMarked = true;
                target.hasImpulse = true;
            }
        }

        sl.playSound(null, sp.blockPosition(), ThanosMod.SOUND_POWER_PUNCH.get(), SoundSource.PLAYERS, 1.3F, 0.92F);
        ThanosVfxPacket.sendToTracking(sl, impactCenter, ThanosVfxPacket.TYPE_POWER_IMPACT, 2.8F, look);
        if (!hitAny) {
            sp.displayClientMessage(Component.literal("§d力量宝石强化重击挥空，未消耗冷却。"), true);
        }
        return hitAny;
    }

    /** 技能 2｜空间宝石（B 键）：视线射线最长 20 格，遇方块/液体即停，安全回退，禁穿墙禁入液。 */
    public static boolean castSpaceStone(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        Vec3 spot = ThanosMath.findPlayerBlinkSpot(sl, sp, 20.0D);
        if (spot == null) {
            sp.displayClientMessage(Component.literal("§c视线方向无安全可站立落点，空间折跃取消。"), true);
            return false;
        }
        Vec3 oldPos = sp.position();
        Vec3 dir = spot.subtract(oldPos).normalize();
        ThanosVfxPacket.sendToTracking(sl, oldPos, ThanosVfxPacket.TYPE_BLINK_OUT, 2.0F, dir);

        sp.teleportTo(sl, spot.x, spot.y, spot.z, sp.getYRot(), sp.getXRot());
        sp.fallDistance = 0.0F;
        ThanosAbilities.triggerSkillAnim(sp, ThanosStatePacket.ACTION_BLINK, 8);
        sl.playSound(null, sp.blockPosition(), ThanosMod.SOUND_SPACE_BLINK.get(), SoundSource.PLAYERS, 1.3F, 1.05F);
        ThanosVfxPacket.sendToTracking(sl, spot, ThanosVfxPacket.TYPE_BLINK_IN, 2.3F, dir);
        return true;
    }

    /** 技能 3｜时间宝石（R 键）：进入 10 秒预知状态。 */
    public static void castTimeStone(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        sl.playSound(null, sp.blockPosition(), ThanosMod.SOUND_TIME_DODGE.get(), SoundSource.PLAYERS, 1.0F, 1.25F);
        ThanosVfxPacket.sendToTracking(sl, sp.position(), ThanosVfxPacket.TYPE_TIME_DODGE, 2.0F, sp.getLookAngle());
        sp.displayClientMessage(Component.literal("§a【时间宝石】进入 10 秒预知状态，将完全闪避下一次伤害！"), true);
    }

    /** 技能 4｜现实宝石（Z 键）：制造 3 个灭霸虚影，10 血、无攻击、不可驯服、吸仇恨、10 秒消失。 */
    public static void castRealityStone(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        ThanosAbilities.triggerSkillAnim(sp, ThanosStatePacket.ACTION_BEAM, 12);

        double baseYaw = Math.toRadians(sp.getYRot());
        double[] angleOffsets = { -Math.PI * 0.45D, Math.PI * 0.45D, Math.PI };
        for (double off : angleOffsets) {
            double ang = baseYaw + off;
            double tx = sp.getX() - Math.sin(ang) * 2.8D;
            double tz = sp.getZ() + Math.cos(ang) * 2.8D;
            Vec3 spawnPos = findNearGround(sl, tx, sp.getY(), tz, sp.position());

            ThanosIllusionEntity illusion = ThanosMod.THANOS_ILLUSION.get().create(sl);
            if (illusion != null) {
                illusion.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, sp.getYRot(), 0.0F);
                illusion.setYHeadRot(sp.getYRot());
                illusion.setOwnerUUID(sp.getUUID());
                sl.addFreshEntity(illusion);
                ThanosVfxPacket.sendToTracking(sl, spawnPos, ThanosVfxPacket.TYPE_REALITY_CLONE, 2.0F, sp.getLookAngle());
            }
        }
        sl.playSound(null, sp.blockPosition(), ThanosMod.SOUND_REALITY_CLONE.get(), SoundSource.PLAYERS, 1.25F, 1.0F);
        sp.displayClientMessage(Component.literal("§c【现实宝石】召唤 3 个灭霸虚影（持续 10 秒）！"), true);
    }

    private static Vec3 findNearGround(ServerLevel sl, double x, double y, double z, Vec3 fallback) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos pos = new BlockPos(bx, by + dy, bz);
            if (sl.isEmptyBlock(pos) && sl.isEmptyBlock(pos.above()) && sl.isEmptyBlock(pos.above(2))) {
                return new Vec3(bx + 0.5D, by + dy, bz + 0.5D);
            }
        }
        return fallback;
    }

    /** 技能 5｜六宝石射线（X 键）：启动 5 秒自动持续可转向射线。 */
    public static void castSixStoneBeam(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        ThanosAbilities.startBeamSession(sp);
        sl.playSound(null, sp.blockPosition(), ThanosMod.SOUND_SIX_BEAM.get(), SoundSource.PLAYERS, 1.35F, 1.0F);
        sp.displayClientMessage(Component.literal("§e【六宝石射线】释放中（持续 5 秒，随视角转向）！"), true);
    }

    /** 六宝石射线每 tick 更新（视角追踪、持续渲染、每 0.5 秒 6 伤、单目标上限 5 次 = 30 伤）。 */
    public static void tickSixStoneBeam(ServerPlayer sp, ThanosAbilities.BeamSession session, boolean applyDamage) {
        ServerLevel sl = sp.serverLevel();
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (right.lengthSqr() > 1.0e-4D) right = right.normalize();
        Vec3 start = sp.getEyePosition().add(0.0D, -0.35D, 0.0D)
                .add(look.scale(0.85D))
                .subtract(right.scale(0.48D));

        ThanosMath.BeamTrace trace = ThanosMath.traceBeam(
                sl, sp, start, look, 20.0D, 0.72D, 0,
                e -> e != sp && e.isAlive() && !AllyCheck.isFriendly(sp, e));

        // 每 2 tick 刷新一次客户端光束段，平滑紧贴玩家视角转向
        if (sp.tickCount % 2 == 0 || applyDamage) {
            ThanosVfxPacket.sendBeamToTracking(sl, start, trace.end(), trace.hitBlock(), 4);
        }
        if (sp.tickCount % 18 == 0) {
            sl.playSound(null, sp.blockPosition(), ThanosMod.SOUND_SIX_BEAM.get(), SoundSource.PLAYERS, 0.9F, 1.05F);
        }

        if (applyDamage) {
            for (LivingEntity victim : trace.targets()) {
                int hits = session.hitCounts.getOrDefault(victim.getUUID(), 0);
                if (hits >= SkillCooldowns.BEAM_MAX_HITS) continue;
                victim.invulnerableTime = 0; // 允许 0.5 秒间隔稳定结算
                if (victim.hurt(sp.damageSources().indirectMagic(sp, sp), 6.0F)) {
                    session.hitCounts.put(victim.getUUID(), hits + 1);
                }
            }
        }
    }

    /** 技能 6｜打响指（C 键）：开启 1 秒不可打断前摇并明显提示“已使用”。 */
    public static void beginSnapSkill(ServerPlayer sp) {
        ThanosAbilities.startSnapWindup(sp);
        sp.sendSystemMessage(Component.literal("§6【打响指】已使用！正在蓄力（1 秒不可打断，冷却 5 分钟）..."));
        sp.displayClientMessage(Component.literal("§6⚡ 打响指已使用 · 1 秒后引爆！"), true);
    }

    public static void spawnSnapWindupParticles(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 hand = sp.getEyePosition().add(look.scale(0.75D)).add(0.0D, -0.2D, 0.0D);
        sl.sendParticles(ParticleTypes.FLAME, hand.x, hand.y, hand.z, 3, 0.2D, 0.2D, 0.2D, 0.03D);
    }

    /** 打响指 1 秒前摇结束结算：半径 10 格 20 伤（无视护甲、受抗性药水减免）+ 推开 3~5 格 + 橙色爆散。 */
    public static void executeSnapBurst(ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        double radius = 10.0D;
        AABB box = sp.getBoundingBox().inflate(radius, 6.0D, radius);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !AllyCheck.isFriendly(sp, e) && e.distanceTo(sp) <= radius);

        DamageSource snapSrc = ThanosMath.snapDamageSource(sl, sp);
        Vec3 center = sp.position();
        for (LivingEntity v : victims) {
            v.hurt(snapSrc, 20.0F);
            ThanosMath.pushAway3To5Blocks(center, v);
        }
        sl.playSound(null, sp.blockPosition(), ThanosMod.SOUND_SNAP.get(), SoundSource.PLAYERS, 2.0F, 0.95F);
        ThanosVfxPacket.sendToTracking(sl, center.add(0.0D, 1.6D, 0.0D),
                ThanosVfxPacket.TYPE_SNAP_BURST, (float) radius, sp.getLookAngle());
    }
}
