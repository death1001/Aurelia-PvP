package pvp.guandao;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.*;

public final class AudioBank {
    static final DeferredRegister<SoundEvent> REG=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Saber.ID);
    static final Map<String,RegistryObject<SoundEvent>> clips=new LinkedHashMap<>();
    static {
        for(String key:"rune gain awaken spend swing slice heavy whirl circle reverse grind hooves neigh launch return_cut spirit drums roar sunder fracture".split(" ")){
            clips.put(key,REG.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Saber.ID,key))));
        }
    }
    public static SoundEvent get(String key){return clips.get(key).get();}
}
