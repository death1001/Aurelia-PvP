package pvp.ironman.ability;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import pvp.ironman.entity.MicroMissile;
import pvp.ironman.entity.RepulsorBolt;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 钢铁侠三技能的服务端执行入口：V 火力全开 / B 旋转激光 / R 导弹齐射。
 * 仅发射弹体与判定伤害，不播放玩家动作、不绘制激光/爆炸特效。
 */
public final class SkillActions {

    public static final int SPIN_DISC_TICKS = 60;      // 旋转激光圆盘持续 3 秒
    public static final int MISSILE_COUNT = 24;         // 齐射 24 枚横置微型导弹
    public static final float MISSILE_DAMAGE = 6.0F;    // 玩家每次成功命中 6 点
    public static final int MISSILE_MAX_HITS = 6;       // 单目标最多吃 6 发 = 36 点

    /** 每玩家对每个目标已吃到的导弹数；避免数十发全锁定同一人一击秒杀。 */
    private static final Map<UUID, Map<UUID, Integer>> MISSILE_HITS = new HashMap<>();
    private static final Map<UUID, Long> MISSILE_HIT_STAMP = new HashMap<>();

    private SkillActions() {}

    public static void execute(ServerPlayer p, String action) {
        if (!IronManAbilities.isTransformed(p)) return;
        switch (action) {
            case "fullpower" -> IronManAbilities.queueFullpower(p, IronManAbilities.FULLPOWER_BOLTS);
            case "spin" -> IronManAbilities.startSpinDisc(p, SPIN_DISC_TICKS);
            case "missile" -> fireMissiles(p);
            default -> { }
        }
    }

    /** 发射一道蓝色激光；spreadDeg 为轻微散布角度，避免多道完全重叠。 */
    public static void spawnLaser(ServerPlayer p, float damage, float spreadDeg) {
        Vec3 look = p.getViewVector(1.0F);
        if (spreadDeg > 0.0F) {
            double rad = Math.toRadians(spreadDeg);
            double yaw = (p.getRandom().nextDouble() - 0.5D) * 2.0D * rad;
            double pitch = (p.getRandom().nextDouble() - 0.5D) * rad;
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            if (right.lengthSqr() < 1.0E-6D) right = new Vec3(1, 0, 0);
            else right = right.normalize();
            look = look.add(right.scale(Math.sin(yaw))).add(0, Math.sin(pitch), 0).normalize();
        }
        Vec3 eye=p.getEyePosition();
        Vec3 from=eye.add(look.scale(0.45D));
        var cover=p.level().clip(new net.minecraft.world.level.ClipContext(eye,from,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
        if(cover.getType()!=net.minecraft.world.phys.HitResult.Type.MISS){IronManFx.playLaserHit(p.serverLevel(),cover.getLocation());return;}
        Vec3 vel = look.scale(RepulsorBolt.SPEED / 20.0D);
        RepulsorBolt bolt = new RepulsorBolt(p.level(), from, vel, p, damage);
        bolt.setPierceIFrames(true);
        p.level().addFreshEntity(bolt);
        IronManFx.playLaserShot(p.serverLevel(), from, look, p, spreadDeg > 0.0F);
    }

    /** R：肩部两侧扇形发射 24 枚横置微型导弹，短距追踪。 */
    private static void fireMissiles(ServerPlayer p) {
        long now = p.level().getGameTime();
        MISSILE_HITS.put(p.getUUID(), new HashMap<>());
        MISSILE_HIT_STAMP.put(p.getUUID(), now);

        Vec3 look = p.getViewVector(1.0F);
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0E-6D) right = new Vec3(1, 0, 0);
        else right = right.normalize();
        Vec3 base = p.getEyePosition().add(0, -0.25D, 0).add(look.scale(0.5D));

        for (int i = 0; i < MISSILE_COUNT; i++) {
            double side = (i % 2 == 0 ? 1.0D : -1.0D) * (0.25D + 0.16D * (i / 6));
            double lift = (i % 3 - 1) * 0.12D;
            Vec3 spawn = base.add(right.scale(side)).add(0, lift, 0);
            Vec3 dir = look.add(right.scale(side * 0.14D)).add(0, lift * 0.6D, 0).normalize();
            MicroMissile missile = new MicroMissile(p.level(), spawn,
                    dir.scale(MicroMissile.SPEED / 20.0D), p);
            p.level().addFreshEntity(missile);
        }
        IronManFx.playMissileSalvo(p.serverLevel(), base, look, p);
    }

    /** 导弹命中配额检查（不计数）：每目标最多吃 MISSILE_MAX_HITS 发，5 秒后重置统计。 */
    public static boolean canMissileHit(ServerPlayer shooter, LivingEntity target) {
        UUID sid = shooter.getUUID();
        long now = shooter.level().getGameTime();
        Long stamp = MISSILE_HIT_STAMP.get(sid);
        if (stamp == null || now - stamp > 100L) {
            MISSILE_HITS.put(sid, new HashMap<>());
            MISSILE_HIT_STAMP.put(sid, now);
        }
        int count = MISSILE_HITS.getOrDefault(sid, new HashMap<>()).getOrDefault(target.getUUID(), 0);
        return count < MISSILE_MAX_HITS;
    }

    /** 仅在 hurt() 真正造成伤害后累加命中计数，避免无敌帧吞伤害却耗掉配额。 */
    public static void recordMissileHit(ServerPlayer shooter, LivingEntity target) {
        Map<UUID, Integer> hits = MISSILE_HITS.computeIfAbsent(shooter.getUUID(), k -> new HashMap<>());
        UUID tid = target.getUUID();
        hits.put(tid, hits.getOrDefault(tid, 0) + 1);
    }

    public static void clearMissileHits(ServerPlayer p) {
        MISSILE_HITS.remove(p.getUUID());
        MISSILE_HIT_STAMP.remove(p.getUUID());
    }
}
