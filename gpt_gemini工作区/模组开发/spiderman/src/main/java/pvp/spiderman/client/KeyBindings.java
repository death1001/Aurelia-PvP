package pvp.spiderman.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.network.AbilityPacket;
import pvp.spiderman.network.ModPackets;
import pvp.spiderman.network.SuperJumpPacket;

/**
 * 最终按键：变身期间接管职业技能 3 个键位 V / B / R，并用普通跳跃键（默认空格）触发超级跳（空中最多 2 下）。
 * 不再占用武器技能键 Z / X / C。
 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class KeyBindings {

    public static final KeyMapping WEB_SLOW = new KeyMapping(
            "key.spiderman.webslow", InputConstants.KEY_V, "key.categories.spiderman");
    public static final KeyMapping WEB_PULL = new KeyMapping(
            "key.spiderman.webpull", InputConstants.KEY_B, "key.categories.spiderman");
    public static final KeyMapping DOMAIN = new KeyMapping(
            "key.spiderman.domain", InputConstants.KEY_R, "key.categories.spiderman");

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(WEB_SLOW);
        event.register(WEB_PULL);
        event.register(DOMAIN);
    }

    @Mod.EventBusSubscriber(modid = SpidermanMod.MODID, value = Dist.CLIENT)
    public static final class Handler {
        @SubscribeEvent
        public static void onKey(InputEvent.Key event) {
            if (!ClientAbilityState.localTransformed()) return;
            if (event.getAction() != InputConstants.PRESS) return;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.screen != null) return; // 聊天/菜单输入时不触发

            int key = event.getKey();
            if (key == WEB_SLOW.getKey().getValue()) {
                ModPackets.CHANNEL.sendToServer(new AbilityPacket("slow"));
            } else if (key == WEB_PULL.getKey().getValue()) {
                ModPackets.CHANNEL.sendToServer(new AbilityPacket("pull"));
            } else if (key == DOMAIN.getKey().getValue()) {
                ModPackets.CHANNEL.sendToServer(new AbilityPacket("domain"));
            } else if (key == mc.options.keyJump.getKey().getValue()) {
                ModPackets.CHANNEL.sendToServer(new SuperJumpPacket());
            }
        }
    }
}
