package pvp.spiderman.client;

import net.minecraft.client.Minecraft;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 客户端缓存：哪些玩家处于变身状态（由服务端 AbilityStatePacket 同步）。 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="spiderman", value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class ClientAbilityState {
    private static final Set<UUID> TRANSFORMED = new HashSet<>();

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void disconnected(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) { TRANSFORMED.clear(); }

    public static void set(UUID id, boolean on) {
        if (on) TRANSFORMED.add(id); else TRANSFORMED.remove(id);
    }

    /** 本地玩家是否已变身。 */
    public static boolean localTransformed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        return TRANSFORMED.contains(mc.player.getUUID());
    }
}
