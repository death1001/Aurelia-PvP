package pvp.taotie;

import static pvp.taotie.TaotieVfx.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 客户端特效渲染入口：优先通过 AAA Particles (Effekseer 1.70e) 播放 .efkefc，无 AAA 时自动回退原版粒子。 */
final class TaotieClientVfx {
    private TaotieClientVfx() {}
    private static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.85F, 0.08F, 0.12F), 1.35F);
    private static final DustParticleOptions MOLTEN = new DustParticleOptions(new Vector3f(1.00F, 0.72F, 0.25F), 1.15F);
    private static final DustParticleOptions ABYSS_PURPLE = new DustParticleOptions(new Vector3f(0.55F, 0.08F, 0.85F), 1.35F);
    private static final DustParticleOptions SOUL_TEAL = new DustParticleOptions(new Vector3f(0.31F, 0.95F, 0.82F), 1.10F);

    public static void playClient(TaotieNet.VfxS2C msg) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        double x = msg.x(), y = msg.y(), z = msg.z();
        double dx = msg.dx(), dy = msg.dy(), dz = msg.dz();
        Vec3 pos = new Vec3(x, y, z);
        Vec3 dir = new Vec3(dx, dy, dz);

        switch (msg.effectId()) {
            case AWAKEN -> {
                if (!TaotieAaaBridge.spawn(level, "awaken", pos, null, 0F, 1.0F)) {
                    ring(level, x, y, z, 2.2, 36, CRIMSON);
                    ring(level, x, y + 0.5, z, 1.5, 24, ABYSS_PURPLE);
                    burst(level, x, y, z, 25, ParticleTypes.SOUL_FIRE_FLAME, 0.25);
                }
            }
            case DEVOUR_CHANNEL -> {
                // 持续吞噬引导：随 devourTicks (4..24) 加速旋入的深渊吸力丝
                float prog = Math.min(1.0F, Math.max(0.15F, msg.extra() / 24.0F));
                int count = 6 + (int) (prog * 6);
                double r = 1.65 - prog * 0.45;
                double baseAng = level.getGameTime() * (0.28 + prog * 0.22);
                for (int i = 0; i < count; i++) {
                    double ang = baseAng + (Math.PI * 2.0 * i) / count;
                    double ox = Math.cos(ang) * r;
                    double oz = Math.sin(ang) * r;
                    double oy = (level.random.nextDouble() - 0.5) * 0.7;
                    level.addParticle((i & 1) == 0 ? ABYSS_PURPLE : MOLTEN,
                        x + ox, y + oy, z + oz,
                        -ox * 0.14, -oy * 0.08 + 0.03, -oz * 0.14);
                }
            }
            case DEVOUR_COMPLETE -> {
                float sc = msg.extra() >= TaotieStats.MAX_DEVOUR_STACKS ? 1.18F : 1.0F;
                if (!TaotieAaaBridge.spawn(level, "devour_complete", pos, null, 0F, sc)) {
                    ring(level, x, y, z, 1.8, 28, CRIMSON);
                    burst(level, x, y, z, 16, ParticleTypes.REVERSE_PORTAL, 0.2);
                }
            }
            case CLAW_BASIC_HIT -> {
                TaotieDynamicVfx.spawnBasicSlash(pos, dir);
                burst(level, x, y, z, 4, ParticleTypes.FLAME, 0.10);
                level.addParticle(MOLTEN, x, y, z, 0, 0.04, 0);
            }
            case CLAW_Z_DASH -> {
                if (!TaotieAaaBridge.spawn(level, "claw_z_dash", pos, dir, 0F, 1.0F)) {
                    for (int i = 0; i < 18; i++) {
                        double t = i * 0.35;
                        level.addParticle(CRIMSON, x + dx * t, y + dy * t, z + dz * t, 0, 0.02, 0);
                        level.addParticle(ParticleTypes.FLAME, x + dx * t, y + dy * t, z + dz * t, 0, 0.01, 0);
                    }
                }
            }
            case CLAW_X_CAST -> {
                if (!TaotieAaaBridge.spawn(level, "claw_x_cast", pos, dir, 0F, 1.0F)) {
                    ring(level, x, y, z, 1.5, 18, ABYSS_PURPLE);
                }
            }
            case CLAW_X_HIT -> {
                if (!TaotieAaaBridge.spawn(level, "claw_x_hit", pos, dir, 0F, 1.0F)) {
                    burst(level, x, y, z, 8, ParticleTypes.FLAME, 0.12);
                    level.addParticle(ABYSS_PURPLE, x, y, z, 0, 0.05, 0);
                }
            }
            case CLAW_C_START -> {
                if (!TaotieAaaBridge.spawn(level, "claw_c_start", pos, null, 0F, 1.0F)) {
                    ring(level, x, y, z, 1.5, 18, CRIMSON);
                }
            }
            case CLAW_C_SLASH -> {
                // 四连斩按服务端 step (2/7/12/17) 交替切换倾角与递进缩放；倾角控制在 ±18° 且略微抬高，避免 4m 宽弧刃一侧插地
                float rollDeg;
                float scale;
                switch (msg.extra()) {
                    case 2 -> { rollDeg = -14.0F; scale = 0.96F; }
                    case 7 -> { rollDeg = 14.0F; scale = 1.02F; }
                    case 12 -> { rollDeg = -7.0F; scale = 1.06F; }
                    default -> { rollDeg = 18.0F; scale = 1.12F; }
                }
                if (!TaotieAaaBridge.spawn(level, "claw_c_slash", pos.add(0.0, 0.35, 0.0), dir, (float) Math.toRadians(rollDeg), scale)) {
                    for (int i = -4; i <= 4; i++) {
                        level.addParticle(CRIMSON, x + dx * 2.2 + i * 0.25, y, z + dz * 2.2 - i * 0.25, 0, 0.03, 0);
                    }
                }
            }
            case CLAW_C_SLAM -> {
                if (!TaotieAaaBridge.spawn(level, "claw_c_slam", pos, null, 0F, 1.0F)) {
                    ring(level, x, y + 0.1, z, 4.8, 42, CRIMSON);
                    burst(level, x, y + 0.3, z, 24, ParticleTypes.FLAME, 0.3);
                }
            }
            case SKILL_V_DEVOUR -> {
                Vec3 horiz = new Vec3(dx, 0.0, dz);
                if (horiz.lengthSqr() < 1.0e-5) horiz = new Vec3(0.0, 0.0, 1.0);
                float scale = 1.0F + Math.min(0.12F, Math.max(0, msg.extra()) * 0.003F);
                if (!TaotieAaaBridge.spawn(level, "skill_v_devour", pos, horiz, 0F, scale)) {
                    ring(level, x + dx * 2.5, y, z + dz * 2.5, 3.0, 32, ABYSS_PURPLE);
                    ring(level, x + dx * 2.5, y + 0.2, z + dz * 2.5, 2.2, 20, SOUL_TEAL);
                    burst(level, x + dx * 2.5, y, z + dz * 2.5, 20, ParticleTypes.REVERSE_PORTAL, 0.28);
                }
            }
            case SKILL_B_ECHO -> {
                // 保持残影剪影清晰：仅在脚底补一圈极淡暗紫步印，绝不遮盖角色轮廓
                ShadowEchoClient.spawn(msg);
                ring(level, x, y + 0.06, z, 0.50, 8, ABYSS_PURPLE);
            }
            case SKILL_B_ARRIVE -> {
                if (!TaotieAaaBridge.spawn(level, "skill_b_arrive", pos, null, 0F, 1.0F)) {
                    burst(level, x, y + 0.8, z, 7, ParticleTypes.REVERSE_PORTAL, 0.10);
                    ring(level, x, y + 0.05, z, 0.5, 14, ABYSS_PURPLE);
                }
            }
            case SKILL_R_SIPHON -> {
                TaotieDynamicVfx.spawnSiphon(pos, dir);
                for (int i = 0; i < 8; i++) {
                    double u = (i + 0.5) / 8.0, lift = 0.45 * Math.sin(Math.PI * u);
                    level.addParticle(ABYSS_PURPLE, x + dx * u, y + dy * u + lift, z + dz * u,
                        dx * 0.015, dy * 0.015, dz * 0.015);
                }
            }
            case SKILL_R_ABSORB -> {
                int n = Math.max(1, Math.min(HungerRules.MAX_POWER, msg.extra()));
                float scale = 0.78F + n * 0.07F;
                if (!TaotieAaaBridge.spawn(level, "skill_r_absorb", pos, null, 0F, scale)) {
                    ring(level, x, y, z, 0.5 + n * 0.09, 12 + 2 * n, CRIMSON);
                    burst(level, x, y, z, 6 + n, ParticleTypes.REVERSE_PORTAL, 0.12);
                }
            }
            default -> {}
        }
    }

    private static void ring(Level level, double cx, double cy, double cz, double r, int count, DustParticleOptions opt) {
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0 * i) / count;
            level.addParticle(opt, cx + Math.cos(ang) * r, cy, cz + Math.sin(ang) * r, 0, 0.02, 0);
        }
    }

    private static void burst(Level level, double cx, double cy, double cz, int count, net.minecraft.core.particles.ParticleOptions opt, double speed) {
        for (int i = 0; i < count; i++) {
            double vx = (level.random.nextDouble() - 0.5) * speed * 2.0;
            double vy = (level.random.nextDouble() - 0.2) * speed * 2.0;
            double vz = (level.random.nextDouble() - 0.5) * speed * 2.0;
            level.addParticle(opt, cx, cy, cz, vx, vy, vz);
        }
    }
}
