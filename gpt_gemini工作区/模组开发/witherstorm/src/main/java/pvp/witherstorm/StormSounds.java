package pvp.witherstorm;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.*;

final class StormSounds {
    static final DeferredRegister<SoundEvent> EVENTS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,"witherstorm");
    private static RegistryObject<SoundEvent> add(String name) {
        return EVENTS.register(name,()->SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath("witherstorm",name)));
    }
    static final RegistryObject<SoundEvent> AWAKEN=add("awaken"), LOOP=add("vortex"),
        AIM=add("aim"), FIRE=add("fire"), ROCK=add("rock"), REND=add("rend"), COLLAPSE=add("collapse");
}
