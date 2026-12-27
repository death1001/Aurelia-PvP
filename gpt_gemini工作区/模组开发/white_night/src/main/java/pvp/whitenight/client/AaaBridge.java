package pvp.whitenight.client;

import mod.chloeprime.aaaparticles.api.common.AAALevel;
import mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/**
 * Soft-dependency bridge to AAA Particles (Effekseer 1.70e).
 * Falls back cleanly to procedural Sword geometry if aaa_particles is not installed.
 */
final class AaaBridge {
    private static final boolean LOADED = ModList.get().isLoaded("aaa_particles");

    private AaaBridge() {}

    static boolean available() {
        // Fabulous composites a separate particles target. The bundled render stack
        // can drop AAA even after a successful load. Use Sword geometry for this mode.
        return LOADED && net.minecraft.client.Minecraft.getInstance().options.graphicsMode().get()
            != net.minecraft.client.GraphicsStatus.FABULOUS;
    }

    static void spawn(Level level, String effectName, Vec3 pos, Vec3 forward, float scale) {
        if (!available() || level == null) return;
        Impl.spawn(level, effectName, pos, forward, scale);
    }

    private static final class Impl {
        private static void spawn(Level level, String effectName, Vec3 pos, Vec3 forward, float scale) {
            ParticleEmitterInfo info = ParticleEmitterInfo.create(
                level, new ResourceLocation("white_night", effectName)
            ).position(pos).scale(scale);
            if (forward != null && forward.lengthSqr() > 1.0e-5) {
                info.rotationFromForward(forward.normalize());
            }
            AAALevel.addParticle(level, true, info);
        }
    }
}
