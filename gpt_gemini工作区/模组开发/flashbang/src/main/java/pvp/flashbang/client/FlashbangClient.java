package pvp.flashbang.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import pvp.flashbang.FlashbangMod;

public final class FlashbangClient {
    private FlashbangClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(FlashbangClient::onRegisterRenderers);
        modBus.addListener(FlashbangClient::onRegisterGuiOverlays);

        MinecraftForge.EVENT_BUS.addListener(FlashbangClient::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(FlashbangClient::onClientLogout);
        MinecraftForge.EVENT_BUS.addListener(FlashbangClient::onClientRespawn);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FlashbangMod.FLASHBANG_ENTITY.get(), ThrownItemRenderer::new);
    }

    private static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("flashbang_overlay", FlashOverlayRenderer::render);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()) {
            if (FlashOverlayState.isActive()) {
                FlashOverlayState.reset();
            }
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        FlashOverlayState.tick();
    }

    private static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        FlashOverlayState.reset();
    }

    private static void onClientRespawn(ClientPlayerNetworkEvent.Clone event) {
        FlashOverlayState.reset();
    }
}
