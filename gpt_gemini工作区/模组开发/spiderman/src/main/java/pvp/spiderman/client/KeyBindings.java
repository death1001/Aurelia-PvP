package pvp.spiderman.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.network.EmotePacket;
import pvp.spiderman.network.GrapplePacket;
import pvp.spiderman.network.ModPackets;
import pvp.spiderman.network.SuperJumpPacket;

/** 按键绑定：G 蛛丝（按住摆荡/松开甩出）、R 超级跳、H/J/K/L 滑稽动作。 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class KeyBindings {

    public static final KeyMapping GRAPPLE = new KeyMapping(
            "key.spiderman.grapple", InputConstants.KEY_G, "key.categories.spiderman");
    public static final KeyMapping SUPER_JUMP = new KeyMapping(
            "key.spiderman.superjump", InputConstants.KEY_R, "key.categories.spiderman");

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(GRAPPLE);
        event.register(SUPER_JUMP);
    }

    // 客户端 Input 事件需单独一个 FORGE bus 订阅类
    @Mod.EventBusSubscriber(modid = SpidermanMod.MODID, value = Dist.CLIENT)
    public static final class Handler {
        private static boolean grappleHeld = false;

        @SubscribeEvent
        public static void onKey(InputEvent.Key event) {
            if (!ClientAbilityState.localTransformed()) return;
            int key = event.getKey();

            // G：按下=发射/按住，松开=脱离
            if (key == GRAPPLE.getKey().getValue()) {
                if (event.getAction() == InputConstants.PRESS && !grappleHeld) {
                    grappleHeld = true;
                    fireGrapple();
                } else if (event.getAction() == InputConstants.RELEASE) {
                    grappleHeld = false;
                    ModPackets.CHANNEL.sendToServer(GrapplePacket.detach());
                }
                return;
            }

            if (event.getAction() != InputConstants.PRESS) return;
            if (key == SUPER_JUMP.getKey().getValue()) {
                ModPackets.CHANNEL.sendToServer(new SuperJumpPacket());
            } else if (key == InputConstants.KEY_H) {
                emote("taunt");
            } else if (key == InputConstants.KEY_J) {
                emote("victory");
            } else if (key == InputConstants.KEY_K) {
                emote("angry");
            } else if (key == InputConstants.KEY_L) {
                emote("confused");
            }
        }

        private static void emote(String name) {
            ModPackets.CHANNEL.sendToServer(new EmotePacket(name));
        }

        private static void fireGrapple() {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == null) return;
            net.minecraft.world.phys.HitResult hit = mc.player.pick(30.0, 1.0F, false);
            if (hit != null && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                net.minecraft.world.phys.BlockHitResult bhr = (net.minecraft.world.phys.BlockHitResult) hit;
                ModPackets.CHANNEL.sendToServer(new GrapplePacket(bhr.getBlockPos()));
            }
        }
    }
}
