package pvp.pvpbattle;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class VineParticles {
    private VineParticles() {}
    static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES,PvpBattleMod.MOD_ID);
    static final RegistryObject<SimpleParticleType> VINE = TYPES.register("violet_vine", () -> new SimpleParticleType(false));
}
