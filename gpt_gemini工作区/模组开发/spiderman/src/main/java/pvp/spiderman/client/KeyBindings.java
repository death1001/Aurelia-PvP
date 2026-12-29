package pvp.spiderman.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.network.ModPackets;
import pvp.spiderman.network.SuperJumpPacket;

/**
 * 变身期间：
 *  - 3 个主动技能（V/B/R）与 HUD 由 ClassSkillsAPI 统一接管，不再自建按键；
 *  - 仅监听普通跳跃键（默认空格）触发超级跳（空中最多 2 下）。
 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID, value = Dist.CLIENT)
public final class KeyBindings {

    private KeyBindings() {}

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (!ClientAbilityState.localTransformed()) return;
        if (event.getAction() != InputConstants.PRESS) return;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        if (event.getKey() == mc.options.keyJump.getKey().getValue()) {
            ModPackets.CHANNEL.sendToServer(new SuperJumpPacket(mc.player.onGround()));
        }
    }
}
