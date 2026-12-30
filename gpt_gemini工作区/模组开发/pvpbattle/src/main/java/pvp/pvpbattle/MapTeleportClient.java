package pvp.pvpbattle;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID,value=Dist.CLIENT)
public final class MapTeleportClient {
    private static boolean allowed;
    public static boolean allowed(){return allowed;}
    public static void receive(boolean enabled){allowed=enabled;}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){allowed=false;}
}