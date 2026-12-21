package pvp.banquet67;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;
import java.util.*;

public final class StageAudio {
    private static final Map<String, RegistryObject<SoundEvent>> EVENTS = new HashMap<>();
    static void register() {
        for (String id : "resonance welcome curtain plates blink clone milk sausage shell frost crack count judgment slam bow accept rain serve".split(" ")) {
            EVENTS.put(id, Banquet67Mod.SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(
                    new ResourceLocation(Banquet67Mod.MODID, id))));
        }
    }
    public static void play(ServerLevel level, Vec3 pos, String key, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, EVENTS.get(key).get(), SoundSource.HOSTILE, volume, pitch);
    }
}
