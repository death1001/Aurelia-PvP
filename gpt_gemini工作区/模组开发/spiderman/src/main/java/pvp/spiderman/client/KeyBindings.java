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
 * 最终按键：3 个技能 Z / X / C，外加 R 超级跳（空中最多 2 下）。
 * 原先 G 摆荡、H/J/K/L 表情按键已移除，避免与整合包其它模组技能冲突。
 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class KeyBindings {

    public static final KeyMapping WEB_SLOW = new KeyMapping(
            "key.spiderman.webslow", InputConstants.KEY_Z, "key.categories.spiderman");
    public static final KeyMapping WEB_PULL = new KeyMapping(
            "key.spiderman.webpull", InputConstants.KEY_X, "key.categories.spiderman");
    public static final KeyMapping DOMAIN = new KeyMapping(
            "key.spiderman.domain", InputConstants.KEY_C, "key.categories.spiderman");
    public static final KeyMapping SUPER_JUMP = new KeyMapping(
            "key.spiderman.superjump", InputConstants.KEY_R, "key.categories.spiderman");

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(WEB_SLOW);
        event.register(WEB_PULL);
        event.register(DOMAIN);
        event.register(SUPER_JUMP);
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
            } else if (key == SUPER_JUMP.getKey().getValue()) {
                ModPackets.CHANNEL.sendToServer(new SuperJumpPacket());
            }
        }
    }
}
