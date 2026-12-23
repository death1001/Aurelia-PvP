package pvp.ironman.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import pvp.ironman.IronManMod;

@Mod.EventBusSubscriber(modid = IronManMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(IronManMod.IRONMAN.get(), IronManRenderer::new);
        event.registerEntityRenderer(IronManMod.LASER.get(), RepulsorBoltRenderer::new);
        event.registerEntityRenderer(IronManMod.MICRO_MISSILE.get(), MicroMissileRenderer::new);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        // 变身期间按键由 KeyBindings 处理，技能栏由 ClassSkillsAPI 渲染
    }
}
