package pvp.saiyan.client;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import pvp.saiyan.SaiyanMod;
import pvp.saiyan.item.SaiyanMorpherItem;

/**
 * 客户端专属注册入口（通过 DistExecutor 严格隔离，专用服务器绝不加载）。
 */
public final class ClientSetup {
    private ClientSetup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(ClientSetup::onClientSetup);
        modBus.addListener(ClientSetup::onRegisterRenderers);
        modBus.addListener(ClientSetup::onRegisterKeys);
        modBus.addListener(ClientSetup::onRegisterOverlays);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(
                SaiyanMod.SAIYAN_MORPHER.get(),
                SaiyanMod.rl("mode"),
                (stack, level, entity, seed) -> (float) SaiyanMorpherItem.getMode(stack)
        ));
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SaiyanMod.KI_PROJECTILE.get(), KiProjectileRenderer::new);
        event.registerEntityRenderer(SaiyanMod.DRAGON_FIST.get(), DragonFistRenderer::new);
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        SaiyanClientKeys.registerKeys(event);
    }

    private static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        SaiyanClientKeys.registerOverlays(event);
    }
}
