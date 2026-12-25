package pvp.thanos.client;

import mod.chloeprime.aaaparticles.api.common.AAALevel;
import mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import pvp.thanos.ThanosMod;

/**
 * AAA Particles (Effekseer 1.70e) 软依赖桥接：
 *  - 当 aaa_particles 已加载时触发 assets/thanos/effeks/<name>.efkefc
 *  - 未安装时优雅退回至纯粒子 + Java 动态几何，绝不崩溃
 */
final class AaaBridge {
    private static final boolean LOADED = ModList.get().isLoaded("aaa_particles");

    private AaaBridge() {}

    static void spawn(Level level, String effectName, Vec3 pos, Vec3 forward, float scale) {
        if (!LOADED || level == null) return;
        Impl.spawn(level, effectName, pos, forward, scale);
    }

    private static final class Impl {
        private static void spawn(Level level, String effectName, Vec3 pos, Vec3 forward, float scale) {
            ParticleEmitterInfo info = ParticleEmitterInfo.create(
                    level, new ResourceLocation(ThanosMod.MODID, effectName)
            ).position(pos).scale(scale);
            if (forward != null && forward.lengthSqr() > 1.0e-5D) {
                info.rotationFromForward(forward.normalize());
            }
            AAALevel.addParticle(level, true, info);
        }
    }
}
