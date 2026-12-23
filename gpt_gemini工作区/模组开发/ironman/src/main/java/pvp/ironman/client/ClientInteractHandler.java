package pvp.ironman.client;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.ironman.IronManMod;
import pvp.ironman.network.ModPackets;
import pvp.ironman.network.PalmLaserPacket;

/** 客户端空手右键转发：RightClickEmpty 只在客户端触发，发包给服务端发射掌心激光。 */
@Mod.EventBusSubscriber(modid = IronManMod.MODID, value = Dist.CLIENT)
public final class ClientInteractHandler {
    private ClientInteractHandler() {}

    @SubscribeEvent
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty evt) {
        if (!ClientAbilityState.localTransformed()) return;
        if (evt.getHand() != InteractionHand.MAIN_HAND) return; // 避免双手重复发包
        Player p = evt.getEntity();
        if (!p.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()
                || !p.getItemInHand(InteractionHand.OFF_HAND).isEmpty()) return;
        ModPackets.CHANNEL.sendToServer(new PalmLaserPacket());
    }
}
