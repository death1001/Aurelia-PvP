package pvp.thanos;

import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.thanos.ability.ThanosAbilities;
import pvp.thanos.item.ThanosMorphStorage;

@Mod.EventBusSubscriber(modid = ThanosMod.MODID)
public final class LifecycleCleanup {
    private LifecycleCleanup() {}

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ThanosAbilities.clearAll();
        ThanosMorphStorage.clearAll();
    }
}
