package pvp.ironman.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.ironman.IronManMod;
import pvp.ironman.network.ModPackets;
import pvp.ironman.network.SuperJumpPacket;

/**
 * 变身期间：
 *  - 3 个主动技能（V/B/R）与 HUD 由 ClassSkillsAPI 统一接管，不再自建按键；
 *  - 双击跳跃键（默认空格，350ms 内两次按下）触发 5 秒喷气飞行。
 */
@Mod.EventBusSubscriber(modid = IronManMod.MODID, value = Dist.CLIENT)
public final class KeyBindings {

    /** 双击判定窗口（毫秒）。 */
    public static final long DOUBLE_TAP_MS = 350L;
    private static long lastJumpPress = -1L;

    private KeyBindings() {}

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (!ClientAbilityState.localTransformed()) return;
        if (event.getAction() != InputConstants.PRESS) return;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.screen != null) return;
        if (event.getKey() != mc.options.keyJump.getKey().getValue()) return;

        long now = System.currentTimeMillis();
        if (lastJumpPress > 0 && now - lastJumpPress <= DOUBLE_TAP_MS) {
            lastJumpPress = -1L;
            ModPackets.CHANNEL.sendToServer(new SuperJumpPacket());
        } else {
            lastJumpPress = now;
        }
    }
}
