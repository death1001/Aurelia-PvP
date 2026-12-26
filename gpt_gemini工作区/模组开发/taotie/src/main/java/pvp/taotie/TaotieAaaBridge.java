package pvp.taotie;

import mod.chloeprime.aaaparticles.api.common.AAALevel;
import mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/**
 * 软依赖 AAA Particles 2.2.3 (Effekseer 1.70e) 桥接代理：
 * - 客户端已安装 aaa_particles 时加载播放 assets/taotie/effeks/*.efkefc；
 * - 空白 QA 服或未装 aaa_particles 环境自动返回 false，交由原版粒子优雅回退。
 */
public final class TaotieAaaBridge {
    private static final boolean LOADED = ModList.get().isLoaded("aaa_particles");
    private static boolean fabulousNeedsComposite;

    private TaotieAaaBridge() {}

    public static boolean available() {
        return LOADED;
    }

    public static void markFabulousNeedsComposite() {
        fabulousNeedsComposite = true;
    }

    public static boolean consumeFabulousNeedsComposite() {
        if (!fabulousNeedsComposite) return false;
        fabulousNeedsComposite = false;
        return true;
    }

    static boolean spawn(Level level, String effectName, Vec3 pos, Vec3 forward, float rollRad, float scale) {
        if (!LOADED || level == null) return false;
        Impl.spawn(level, effectName, pos, forward, rollRad, scale);
        return true;
    }

    private static final class Impl {
        private static void spawn(Level level, String effectName, Vec3 pos, Vec3 forward, float rollRad, float scale) {
            ParticleEmitterInfo info = ParticleEmitterInfo.create(
                level, new ResourceLocation(TaotieMod.MOD_ID, effectName)
            ).position(pos).scale(scale);
            if (forward != null && forward.lengthSqr() > 1.0e-5) {
                info.rotationFromForward(forward.normalize(), rollRad);
            } else if (Math.abs(rollRad) > 1.0e-4F) {
                info.rotation(0F, 0F, rollRad);
            }
            AAALevel.addParticle(level, true, info);
        }
    }
}
