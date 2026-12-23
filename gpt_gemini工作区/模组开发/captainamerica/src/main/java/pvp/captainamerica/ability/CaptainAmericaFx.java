package pvp.captainamerica.ability;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 美国队长技能视觉特效与音效（服务端下发原版粒子与音效，联机双端可见、零额外依赖）。
 */
public final class CaptainAmericaFx {
    public static final DustParticleOptions CAP_BLUE = new DustParticleOptions(new Vector3f(0.18F, 0.52F, 0.95F), 1.1F);
    public static final DustParticleOptions CAP_WHITE = new DustParticleOptions(new Vector3f(0.95F, 0.97F, 1.0F), 1.0F);
    public static final DustParticleOptions CAP_RED = new DustParticleOptions(new Vector3f(0.88F, 0.18F, 0.2F), 1.05F);
    public static final DustParticleOptions CAP_GOLD = new DustParticleOptions(new Vector3f(0.98F, 0.82F, 0.32F), 1.15F);
    public static final DustParticleOptions BARRIER_CYAN = new DustParticleOptions(new Vector3f(0.32F, 0.82F, 1.0F), 1.1F);

    private CaptainAmericaFx() {}

    public static void playTransform(ServerPlayer p, boolean on) {
        ServerLevel sl = p.serverLevel();
        if (on) {
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.ARMOR_EQUIP_DIAMOND, SoundSource.PLAYERS, 1.0F, 1.1F);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 1.25F);
            DustParticleOptions[] cols = {CAP_BLUE, CAP_WHITE, CAP_RED};
            for (int i = 0; i < 24; i++) {
                double ang = (Math.PI * 2.0D * i) / 24.0D;
                sl.sendParticles(cols[i % 3],
                        p.getX() + Math.cos(ang) * 0.9D, p.getY() + 0.95D, p.getZ() + Math.sin(ang) * 0.9D,
                        1, 0.0D, 0.12D, 0.0D, 0.02D);
            }
        } else {
            sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.8F, 0.85F);
        }
    }

    public static void playRush(ServerLevel sl, Vec3 start, Vec3 end) {
        sl.playSound(null, end.x, end.y, end.z,
                SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.95F, 1.05F);
        sl.playSound(null, end.x, end.y, end.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.7F, 1.1F);
        Vec3 diff = end.subtract(start);
        int steps = Math.max(4, (int) Math.ceil(diff.length() * 3.0D));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            sl.sendParticles(i % 2 == 0 ? CAP_BLUE : CAP_WHITE,
                    start.x + diff.x * t, start.y + 0.9D, start.z + diff.z * t,
                    2, 0.18D, 0.25D, 0.18D, 0.02D);
        }
        sl.sendParticles(ParticleTypes.CLOUD, end.x, end.y + 0.3D, end.z, 10, 0.45D, 0.15D, 0.45D, 0.06D);
    }

    public static void playParryStart(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        sl.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 1.35F);
        for (int i = 0; i < 12; i++) {
            double ang = (Math.PI * 2.0D * i) / 12.0D;
            sl.sendParticles(i % 2 == 0 ? CAP_GOLD : CAP_BLUE,
                    p.getX() + Math.cos(ang) * 0.85D, p.getY() + 1.0D, p.getZ() + Math.sin(ang) * 0.85D,
                    1, 0.0D, 0.02D, 0.0D, 0.0D);
        }
    }

    public static void playParryCounter(ServerLevel sl, Vec3 at) {
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.55F, 1.75F);
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.25F);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.0D, at.z, 16, 0.45D, 0.4D, 0.45D, 0.18D);
        sl.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.0D, at.z, 10, 0.35D, 0.35D, 0.35D, 0.12D);
    }

    public static void playRally(ServerLevel sl, Vec3 center, double radius) {
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.9F, 1.2F);
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.1F);
        for (double r : new double[]{radius * 0.5D, radius}) {
            int pts = (int) (r * 5);
            for (int i = 0; i < pts; i++) {
                double ang = (Math.PI * 2.0D * i) / pts;
                sl.sendParticles(r > radius * 0.6D ? CAP_GOLD : CAP_BLUE,
                        center.x + Math.cos(ang) * r, center.y + 0.35D, center.z + Math.sin(ang) * r,
                        1, 0.0D, 0.08D, 0.0D, 0.02D);
            }
        }
    }

    public static void playRallyBuffTarget(ServerLevel sl, Vec3 at) {
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 1.4D, at.z, 6, 0.35D, 0.35D, 0.35D, 0.04D);
    }

    public static void playWallStart(ServerLevel sl, Vec3 center) {
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 1.35F);
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9F, 1.1F);
    }

    /** 绘制 6 格半径蓝白能量半球屏障（地面圆环 + 拱形穹顶，确保敌我清晰可见）。 */
    public static void tickWallBarrier(ServerLevel sl, Vec3 center, double radius, long now) {
        if (now % 2 != 0) return;
        int basePts = 28;
        for (int i = 0; i < basePts; i++) {
            double ang = (Math.PI * 2.0D * i) / basePts;
            sl.sendParticles(i % 2 == 0 ? BARRIER_CYAN : CAP_WHITE,
                    center.x + Math.cos(ang) * radius, center.y + 0.25D, center.z + Math.sin(ang) * radius,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        // 两道交叉半圆穹顶弧线（随时间缓慢旋转）
        double rot = (now * 0.08D) % (Math.PI * 2.0D);
        for (int arc = 0; arc < 2; arc++) {
            double yaw = rot + arc * (Math.PI * 0.5D);
            double cy = Math.cos(yaw), sy = Math.sin(yaw);
            for (int k = 1; k <= 11; k++) {
                double elev = (Math.PI * k) / 12.0D;
                double horiz = Math.cos(elev) * radius;
                double h = Math.sin(elev) * (radius * 0.72D);
                sl.sendParticles(k % 2 == 0 ? BARRIER_CYAN : CAP_BLUE,
                        center.x + cy * horiz, center.y + h, center.z + sy * horiz,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    public static void playWallBlock(ServerLevel sl, Vec3 at) {
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9F, 1.45F);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.0D, at.z, 10, 0.35D, 0.35D, 0.35D, 0.12D);
    }

    public static void playShieldThrow(ServerLevel sl, Vec3 at) {
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.95F, 1.25F);
    }

    public static void tickShieldTrail(ServerLevel sl, Vec3 at, int tick) {
        DustParticleOptions col = switch (tick % 3) {
            case 0 -> CAP_BLUE;
            case 1 -> CAP_WHITE;
            default -> CAP_RED;
        };
        sl.sendParticles(col, at.x, at.y, at.z, 1, 0.04D, 0.04D, 0.04D, 0.0D);
    }

    public static void playShieldHit(ServerLevel sl, Vec3 at) {
        sl.playSound(null, at.x, at.y, at.z,
                SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.45F, 1.85F);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.2D, 0.2D, 0.2D, 0.1D);
    }

    public static void playShieldCatch(ServerPlayer p) {
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.55F, 1.5F);
    }
}
