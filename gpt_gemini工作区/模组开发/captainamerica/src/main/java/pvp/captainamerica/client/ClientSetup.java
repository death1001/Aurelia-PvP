package pvp.captainamerica.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import pvp.captainamerica.CaptainAmericaMod;

@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CaptainAmericaMod.CAPTAIN.get(), CaptainAmericaRenderer::new);
        event.registerEntityRenderer(CaptainAmericaMod.SHIELD_PROJECTILE.get(), CaptainShieldRenderer::new);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        // 身体技 V/B/R 由 ClassSkillsAPI 接管，盾牌技 Z/X/C 由 ShieldKeys 处理
    }
}
