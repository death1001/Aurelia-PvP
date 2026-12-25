package pvp.taotie;

import static pvp.taotie.TaotieVfx.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/** Loaded exclusively by the client-bound packet handler. */
final class TaotieClientVfx {
    private TaotieClientVfx() {}
    private static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.85F, 0.08F, 0.12F), 1.4F);
    private static final DustParticleOptions ABYSS_PURPLE = new DustParticleOptions(new Vector3f(0.55F, 0.08F, 0.85F), 1.5F);

    /** 客户端特效渲染入口：TODO [GPT VFX] 在此接入 AAA Particles / Photon 播放对应 .efkefc */
    public static void playClient(TaotieNet.VfxS2C msg) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        double x = msg.x(), y = msg.y(), z = msg.z();
        double dx = msg.dx(), dy = msg.dy(), dz = msg.dz();

        switch (msg.effectId()) {
            case AWAKEN -> {
                ring(level, x, y, z, 2.2, 36, CRIMSON);
                ring(level, x, y + 0.5, z, 1.5, 24, ABYSS_PURPLE);
                burst(level, x, y, z, 25, ParticleTypes.SOUL_FIRE_FLAME, 0.25);
            }
            case DEVOUR_CHANNEL -> {
                for (int i = 0; i < 8; i++) {
                    double ang = level.random.nextDouble() * Math.PI * 2.0;
                    double r = 1.4;
                    level.addParticle(ABYSS_PURPLE, x + Math.cos(ang) * r, y + (level.random.nextDouble() - 0.5), z + Math.sin(ang) * r,
                        -Math.cos(ang) * 0.15, 0.02, -Math.sin(ang) * 0.15);
                }
            }
            case DEVOUR_COMPLETE -> {
                ring(level, x, y, z, 1.8, 28, CRIMSON);
                burst(level, x, y, z, 16, ParticleTypes.REVERSE_PORTAL, 0.2);
            }
            case CLAW_BASIC_HIT, CLAW_X_HIT -> {
                burst(level, x, y, z, 8, ParticleTypes.FLAME, 0.12);
                level.addParticle(CRIMSON, x, y, z, 0, 0.05, 0);
            }
            case CLAW_Z_DASH -> {
                for (int i = 0; i < 18; i++) {
                    double t = i * 0.35;
                    level.addParticle(CRIMSON, x + dx * t, y + dy * t, z + dz * t, 0, 0.02, 0);
                    level.addParticle(ParticleTypes.FLAME, x + dx * t, y + dy * t, z + dz * t, 0, 0.01, 0);
                }
            }
            case CLAW_X_CAST, CLAW_C_START -> ring(level, x, y, z, 1.5, 18, CRIMSON);
            case CLAW_C_SLASH -> {
                for (int i = -4; i <= 4; i++) {
                    level.addParticle(CRIMSON, x + dx * 2.2 + i * 0.25, y, z + dz * 2.2 - i * 0.25, 0, 0.03, 0);
                }
            }
            case CLAW_C_SLAM -> {
                ring(level, x, y + 0.1, z, 4.2, 42, CRIMSON);
                burst(level, x, y + 0.3, z, 24, ParticleTypes.FLAME, 0.3);
            }
            case SKILL_V_DEVOUR -> {
                ring(level, x + dx * 2.5, y, z + dz * 2.5, 3.0, 32, ABYSS_PURPLE);
                burst(level, x + dx * 2.5, y, z + dz * 2.5, 20, ParticleTypes.REVERSE_PORTAL, 0.28);
            }
            case SKILL_B_ECHO -> {
                ShadowEchoClient.spawn(msg);
                ring(level,x,y+.08,z,.48,10,ABYSS_PURPLE);
            }
            case SKILL_B_ARRIVE -> {
                burst(level,x,y+.8,z,7,ParticleTypes.REVERSE_PORTAL,.10);
                ring(level,x,y+.05,z,.5,14,ABYSS_PURPLE);
            }
            case SKILL_R_SIPHON -> {
                for (int i=0; i<18; i++) {
                    double u=(i+.5)/18, lift=.35*Math.sin(Math.PI*u);
                    level.addParticle(ABYSS_PURPLE,x+dx*u,y+dy*u+lift,z+dz*u,dx*.015,dy*.015,dz*.015);
                }
            }
            case SKILL_R_ABSORB -> {
                int n=Math.max(1,Math.min(HungerRules.MAX_POWER,msg.extra()));
                ring(level,x,y,z,.5+n*.09,12+2*n,CRIMSON);
                burst(level,x,y,z,6+n,ParticleTypes.REVERSE_PORTAL,.12);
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
