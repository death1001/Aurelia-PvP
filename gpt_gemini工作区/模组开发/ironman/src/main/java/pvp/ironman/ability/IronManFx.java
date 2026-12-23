package pvp.ironman.ability;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 钢铁侠技能视觉特效与音效（服务端下发原版粒子与音效，联机双端可见、零额外依赖）。
 */
public final class IronManFx {
    public static final DustParticleOptions ARC_BLUE = new DustParticleOptions(new Vector3f(0.18F, 0.88F, 1.0F), 1.0F);
    public static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(0.98F, 0.78F, 0.24F), 1.0F);
    public static final DustParticleOptions LASER_RED = new DustParticleOptions(new Vector3f(1.0F, 0.14F, 0.14F), 1.25F);
    public static final DustParticleOptions LASER_RED_EDGE = new DustParticleOptions(new Vector3f(0.95F, 0.28F, 0.2F), 0.9F);

    private IronManFx() {}

    public static void playTransform(ServerPlayer p, boolean on) {
        ServerLevel sl = p.serverLevel();
        if (on) {
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 1.15F);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.65F, 1.4F);
            for (int i = 0; i < 24; i++) {
                double ang = (Math.PI * 2.0D * i) / 24.0D;
                double rx = Math.cos(ang) * 0.9D, rz = Math.sin(ang) * 0.9D;
                sl.sendParticles(i % 2 == 0 ? ARC_BLUE : GOLD,
                        p.getX() + rx, p.getY() + 0.9D, p.getZ() + rz,
                        1, 0.0D, 0.15D, 0.0D, 0.02D);
            }
        } else {
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F, 1.2F);
        }
    }

    public static void playJetpackStart(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.85F, 1.1F);
        sl.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.1D, p.getZ(), 12, 0.25D, 0.1D, 0.25D, 0.06D);
        sl.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1D, p.getZ(), 8, 0.25D, 0.05D, 0.25D, 0.04D);
    }

    public static void tickJetpackTrail(ServerPlayer p, boolean ascending, long now) {
        ServerLevel sl = p.serverLevel();
        double y = p.getY() + 0.08D;
        sl.sendParticles(ascending ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                p.getX(), y, p.getZ(), ascending ? 3 : 2, 0.18D, 0.04D, 0.18D, 0.02D);
        if (now % 2 == 0) {
            sl.sendParticles(ParticleTypes.SMOKE, p.getX(), y, p.getZ(), 1, 0.15D, 0.02D, 0.15D, 0.01D);
        }
        if (now % 10 == 0) {
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.35F, ascending ? 1.5F : 1.0F);
        }
    }

    public static void playLaserShot(ServerLevel sl, Vec3 from, boolean rapid) {
        sl.playSound(null, from.x, from.y, from.z,
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, rapid ? 0.32F : 0.65F, rapid ? 1.85F : 1.55F);
        sl.sendParticles(ARC_BLUE, from.x, from.y, from.z, rapid ? 2 : 5, 0.08D, 0.08D, 0.08D, 0.01D);
    }

    public static void tickLaserTrail(ServerLevel sl, Vec3 start, Vec3 end) {
        Vec3 diff = end.subtract(start);
        int steps = Math.max(2, Math.min(6, (int) Math.ceil(diff.length() * 2.0D)));
        for (int i = 0; i < steps; i++) {
            double t = i / (double) steps;
            sl.sendParticles(ARC_BLUE,
                    start.x + diff.x * t, start.y + diff.y * t, start.z + diff.z * t,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    public static void playLaserHit(ServerLevel sl, Vec3 at) {
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.15D, 0.15D, 0.15D, 0.08D);
        sl.sendParticles(ARC_BLUE, at.x, at.y, at.z, 4, 0.12D, 0.12D, 0.12D, 0.02D);
    }

    public static void playSpinStart(ServerLevel sl, Vec3 center) {
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9F, 0.85F);
    }

    /** 绘制 10 格旋转红色激光双光束 + 边缘预警红圈（清晰可读）。 */
    public static void tickSpinDisc(ServerLevel sl, Vec3 center, double radius, long now) {
        double y = center.y + 1.0D;
        double baseAng = (now * 0.42D) % (Math.PI * 2.0D);
        // 双道对向旋转红色激光束
        for (int arm = 0; arm < 2; arm++) {
            double ang = baseAng + arm * Math.PI;
            double cx = Math.cos(ang), cz = Math.sin(ang);
            for (double d = 1.0D; d <= radius; d += 0.85D) {
                sl.sendParticles(LASER_RED, center.x + cx * d, y, center.z + cz * d,
                        1, 0.0D, 0.02D, 0.0D, 0.0D);
            }
        }
        // 每 2 tick 刷新 10 格边界预警红圈
        if (now % 2 == 0) {
            int pts = 32;
            for (int i = 0; i < pts; i++) {
                double ang = (Math.PI * 2.0D * i) / pts;
                sl.sendParticles(LASER_RED_EDGE,
                        center.x + Math.cos(ang) * radius, center.y + 0.25D, center.z + Math.sin(ang) * radius,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        if (now % 10 == 0) {
            sl.playSound(null, center.x, center.y, center.z,
                    SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.35F, 1.6F);
        }
    }

    public static void playMissileSalvo(ServerLevel sl, Vec3 at) {
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.95F, 0.9F);
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.7F, 0.8F);
    }

    public static void tickMissileTrail(ServerLevel sl, Vec3 at) {
        sl.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 1, 0.03D, 0.03D, 0.03D, 0.01D);
        sl.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 1, 0.02D, 0.02D, 0.02D, 0.01D);
    }

    public static void playMissileImpact(ServerLevel sl, Vec3 at) {
        sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        sl.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 6, 0.2D, 0.2D, 0.2D, 0.06D);
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.35F, 1.5F);
    }
}
