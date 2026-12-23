package pvp.captainamerica.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.captainamerica.CaptainAmericaMod;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 客户端缓存：哪些玩家处于变身状态（由服务端 AbilityStatePacket 同步）。 */
@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID, value = Dist.CLIENT)
public final class ClientAbilityState {
    private static final Set<UUID> TRANSFORMED = new HashSet<>();

    public static void set(UUID id, boolean on) {
        if (on) TRANSFORMED.add(id); else TRANSFORMED.remove(id);
    }

    /** 断线/换服时清空缓存，避免残留 UUID 导致误发 SuperJumpPacket / PalmLaserPacket。 */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        TRANSFORMED.clear();
    }

    /** 本地玩家是否已变身。 */
    public static boolean localTransformed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        return TRANSFORMED.contains(mc.player.getUUID());
    }
}
