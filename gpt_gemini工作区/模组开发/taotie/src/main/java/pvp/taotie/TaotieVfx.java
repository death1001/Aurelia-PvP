package pvp.taotie;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 魔武饕餮统一特效调度中心（服务端发包 -> 客户端播放）。
 * 当前使用原版粒子完整占位跑通；每个 ID 均对应独立钩子，
 * 后续 GPT 可直接按 README_ASSETS.md 替换为 AAA Particles (.efkefc) / Photon 特效。
 */
public final class TaotieVfx {
    private TaotieVfx() {}

    public static final int AWAKEN = 1;               // 右键觉醒爆发
    public static final int DEVOUR_CHANNEL = 2;       // 按住右键吞噬引导吸力
    public static final int DEVOUR_COMPLETE = 3;      // 吞噬完成强化脉冲
    public static final int CLAW_BASIC_HIT = 4;       // 炼狱爪普攻魔焰命中
    public static final int CLAW_Z_DASH = 5;          // [Z] 狱炎裂爪突进爪痕
    public static final int CLAW_X_CAST = 6;          // [X] 魔爪贯空起手
    public static final int CLAW_X_HIT = 7;           // [X] 魔爪剑气波命中
    public static final int CLAW_C_START = 8;         // [C] 炼狱乱舞起势
    public static final int CLAW_C_SLASH = 9;         // [C] 炼狱乱舞高速爪斩
    public static final int CLAW_C_SLAM = 10;         // [C] 炼狱乱舞重爪地裂
    public static final int SKILL_V_DEVOUR = 11;      // [V] 饕餮噬魂漩涡牵引
    public static final int SKILL_B_MAGMA_START = 12; // [B] 魔躯焚狱开启
    public static final int SKILL_B_MAGMA_TICK = 13;  // [B] 魔躯焚狱周身魔焰
    public static final int SKILL_R_DOMAIN_START = 14;// [R] 万兵归墟领域展开
    public static final int SKILL_R_DOMAIN_TICK = 15; // [R] 万兵归墟领域脉冲
    public static final int SKILL_R_DOMAIN_BURST = 16;// [R] 万兵归墟坍缩终爆

    private static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.85F, 0.08F, 0.12F), 1.4F);
    private static final DustParticleOptions ABYSS_PURPLE = new DustParticleOptions(new Vector3f(0.55F, 0.08F, 0.85F), 1.5F);

    public static void emit(ServerPlayer source, int effectId, Vec3 pos, Vec3 dir, int extra) {
        if (source == null || pos == null) return;
        Vec3 d = dir != null ? dir : Vec3.ZERO;
        TaotieNet.sendToTracking(source, new TaotieNet.VfxS2C(effectId, pos.x, pos.y, pos.z, d.x, d.y, d.z, extra));
    }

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
            case SKILL_B_MAGMA_START -> {
                ring(level, x, y, z, 3.0, 32, CRIMSON);
                burst(level, x, y, z, 20, ParticleTypes.LAVA, 0.2);
            }
            case SKILL_B_MAGMA_TICK -> ring(level, x, y, z, 4.2, 20, CRIMSON);
            case SKILL_R_DOMAIN_START, SKILL_R_DOMAIN_TICK -> {
                ring(level, x, y + 0.2, z, 9.0, 64, ABYSS_PURPLE);
                ring(level, x, y + 0.3, z, 6.0, 40, CRIMSON);
            }
            case SKILL_R_DOMAIN_BURST -> {
                ring(level, x, y + 0.3, z, 9.0, 72, CRIMSON);
                burst(level, x, y + 1.0, z, 45, ParticleTypes.SOUL_FIRE_FLAME, 0.45);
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
