package pvp.flashbang;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class FlashbangSounds {
    public static final int MAX_VARIANTS = 20;

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, FlashbangMod.MODID);

    public static final RegistryObject<SoundEvent> BOUNCE = register("bounce");
    public static final RegistryObject<SoundEvent> DETONATE = register("detonate");

    public static final List<RegistryObject<SoundEvent>> VARIANTS;

    static {
        List<RegistryObject<SoundEvent>> list = new ArrayList<>(MAX_VARIANTS);
        for (int i = 0; i < MAX_VARIANTS; i++) {
            list.add(register("variant_" + i));
        }
        VARIANTS = Collections.unmodifiableList(list);
    }

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUND_EVENTS.register(
                name,
                () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(FlashbangMod.MODID, name))
        );
    }

    public static SoundEvent getVariantSound(int index) {
        if (index < 0 || index >= VARIANTS.size()) {
            return VARIANTS.get(0).get();
        }
        return VARIANTS.get(index).get();
    }

    private FlashbangSounds() {}
}
