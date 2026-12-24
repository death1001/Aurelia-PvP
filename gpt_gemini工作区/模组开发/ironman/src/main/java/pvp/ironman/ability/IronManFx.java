package pvp.ironman.ability;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import pvp.ironman.network.IronManVfxPacket;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static pvp.ironman.network.IronManVfxPacket.*;

/**
 * 钢铁侠技能视觉特效与音效调度层：
 *  - 视觉主体全面升级为客户端 S2C 事件包（IronManVfxPacket -> IronManVfxClient 60/144Hz 合批自发光渲染）；
 *  - 彻底废除服务端每 tick 广播大量红石粉粒子，联机同步更平滑且零带宽风暴。
 */
public final class IronManFx {
    /** 记录每位玩家上次同步给客户端的喷气上升状态，变化时立即推送，避免每 tick 重复发包。 */
    private static final Map<UUID, Boolean> LAST_JETPACK_ASC = new HashMap<>();

    private IronManFx() {}

    public static void playTransform(ServerPlayer p, boolean on) {
        ServerLevel sl = p.serverLevel();
        if (on) {
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 1.2F);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.78F, 1.45F);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.6F);
            sendNear(sl, p.position(), new IronManVfxPacket(
                    p.getUUID(), p.getId(), TRANSFORM_ON, p.position(), Vec3.ZERO, 1.0F));
        } else {
            LAST_JETPACK_ASC.remove(p.getUUID());
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.7F, 1.25F);
            sendNear(sl, p.position(), new IronManVfxPacket(
                    p.getUUID(), p.getId(), TRANSFORM_OFF, p.position(), Vec3.ZERO, 0.0F));
        }
    }

    public static void clearOwner(ServerPlayer p) {
        LAST_JETPACK_ASC.remove(p.getUUID());
        sendNear(p.serverLevel(), p.position(), new IronManVfxPacket(
                p.getUUID(), p.getId(), CLEAR_OWNER, p.position(), Vec3.ZERO, 0.0F));
    }

    public static void playJetpackStart(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        LAST_JETPACK_ASC.put(p.getUUID(), true);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.9F, 1.25F);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.45F, 1.8F);
        // b.y = 1.0 触发客户端脚底起飞气浪环 + 启动持续双脚电弧尾焰
        sendNear(sl, p.position(), new IronManVfxPacket(
                p.getUUID(), p.getId(), JETPACK_STATE, p.position(), new Vec3(0.0D, 1.0D, 0.0D), 2.0F));
    }

    public static void stopJetpack(ServerPlayer p) {
        if (LAST_JETPACK_ASC.remove(p.getUUID()) != null) {
            sendNear(p.serverLevel(), p.position(), new IronManVfxPacket(
                    p.getUUID(), p.getId(), JETPACK_STATE, p.position(), Vec3.ZERO, 0.0F));
        }
    }

    public static void tickJetpackTrail(ServerPlayer p, boolean ascending, long now) {
        ServerLevel sl = p.serverLevel();
        Boolean prev = LAST_JETPACK_ASC.get(p.getUUID());
        // 状态切换瞬间或每 10 tick 保活同步一次（让刚进入 96 格视野的玩家也能看到尾焰）
        if (prev == null || prev != ascending || now % 10 == 0) {
            LAST_JETPACK_ASC.put(p.getUUID(), ascending);
            sendNear(sl, p.position(), new IronManVfxPacket(
                    p.getUUID(), p.getId(), JETPACK_STATE, p.position(), Vec3.ZERO, ascending ? 2.0F : 1.0F));
        }
        if (now % 10 == 0) {
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.30F, ascending ? 1.65F : 1.15F);
        }
    }

    public static void playLaserShot(ServerLevel sl, Vec3 from, boolean rapid) {
        playLaserShot(sl, from, new Vec3(0.0D, 0.0D, 1.0D), null, rapid);
    }

    public static void playLaserShot(ServerLevel sl, Vec3 from, Vec3 dir,
                                     @Nullable ServerPlayer shooter, boolean rapid) {
        // 科幻电弧脉冲叠音（替代原版烈焰人吐火球声）
        sl.playSound(null, from.x, from.y, from.z,
                SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, rapid ? 0.28F : 0.55F, rapid ? 1.95F : 1.72F);
        sl.playSound(null, from.x, from.y, from.z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, rapid ? 0.16F : 0.36F, rapid ? 2.0F : 1.85F);
        sendNear(sl, from, new IronManVfxPacket(
                shooter != null ? shooter.getUUID() : EMPTY_UUID,
                shooter != null ? shooter.getId() : -1,
                PALM_SHOT, from, dir, rapid ? 1.0F : 0.0F));
    }

    /** 激光拖尾已迁移至客户端 IronManVfxClient 连续羽化丝带渲染，服务端不再逐 tick 发红石粉。 */
    public static void tickLaserTrail(ServerLevel sl, Vec3 start, Vec3 end) {
        // no-op: handled smoothly at 60/144Hz on client
    }

    public static void playLaserHit(ServerLevel sl, Vec3 at) {
        sendNear(sl, at, new IronManVfxPacket(EMPTY_UUID, -1, LASER_HIT, at, Vec3.ZERO, 1.0F));
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 2, 0.12D, 0.12D, 0.12D, 0.08D);
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.26F, 1.9F);
    }

    /** NPC 固定圆心旋转激光入口。 */
    public static void playSpinStart(ServerLevel sl, Vec3 center) {
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.95F, 0.85F);
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.32F, 1.75F);
        sendNear(sl, center, new IronManVfxPacket(
                EMPTY_UUID, -1, SPIN_START, center, new Vec3(10.0D, 100.0D, 0.0D), 1.0F));
    }

    /** 玩家跟随式旋转激光入口。 */
    public static void playSpinStart(ServerPlayer p, double radius, int durationTicks) {
        ServerLevel sl = p.serverLevel();
        sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.95F, 0.85F);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.35F, 1.8F);
        sendNear(sl, p.position(), new IronManVfxPacket(
                p.getUUID(), p.getId(), SPIN_START, p.position(), new Vec3(radius, durationTicks, 0.0D), 1.0F));
    }

    public static void playSpinStop(ServerPlayer p) {
        sendNear(p.serverLevel(), p.position(), new IronManVfxPacket(
                p.getUUID(), p.getId(), SPIN_STOP, p.position(), Vec3.ZERO, 0.0F));
    }

    /** 旋转激光 3D 双光束/扫射残影/10格科技雷达环由客户端平滑渲染，服务端仅维持周期嗡鸣音效。 */
    public static void tickSpinDisc(ServerLevel sl, Vec3 center, double radius, long now) {
        if (now % 10 == 0) {
            sl.playSound(null, center.x, center.y, center.z,
                    SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.42F, 1.65F);
        }
    }

    public static void playMissileSalvo(ServerLevel sl, Vec3 at) {
        playMissileSalvo(sl, at, new Vec3(0.0D, 0.0D, 1.0D), null);
    }

    public static void playMissileSalvo(ServerLevel sl, Vec3 at, Vec3 look, @Nullable ServerPlayer shooter) {
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.95F, 0.95F);
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.75F, 0.85F);
        sendNear(sl, at, new IronManVfxPacket(
                shooter != null ? shooter.getUUID() : EMPTY_UUID,
                shooter != null ? shooter.getId() : -1,
                MISSILE_SALVO, at, look, 1.0F));
    }

    /** 导弹曲线白烟丝带与尾喷火焰已迁移至客户端渲染。 */
    public static void tickMissileTrail(ServerLevel sl, Vec3 at) {
        // no-op: handled smoothly on client
    }

    public static void playMissileImpact(ServerLevel sl, Vec3 at) {
        sendNear(sl, at, new IronManVfxPacket(EMPTY_UUID, -1, MISSILE_IMPACT, at, Vec3.ZERO, 1.0F));
        sl.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 3, 0.18D, 0.18D, 0.18D, 0.06D);
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.40F, 1.45F);
    }
}
