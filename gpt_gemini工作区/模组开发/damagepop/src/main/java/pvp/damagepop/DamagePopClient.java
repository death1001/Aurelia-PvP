package pvp.damagepop;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class DamagePopClient {
    public static final KeyMapping TOGGLE_KEY = new KeyMapping(
        "key.damagepop.toggle",
        InputConstants.Type.KEYSYM,
        InputConstants.UNKNOWN.getValue(),
        "key.categories.damagepop"
    );

    private static boolean runtimeEnabled = true;

    private DamagePopClient() {}

    public static boolean isEnabled() {
        return runtimeEnabled && DamagePopConfig.clientEnabled();
    }

    public static void handlePopup(DamagePopNetwork.S2CPopupPacket packet) {
        if (!isEnabled()) {
            return;
        }
        DamagePopRenderer.onPopup(packet);
        if (packet.dealtByViewer() && packet.kind().isDamage()) {
            DamageFeedOverlay.onDamageDealt(packet);
        }
    }

    @Mod.EventBusSubscriber(modid = DamagePopMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_KEY);
        }

        @SubscribeEvent
        public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "damage_feed", DamageFeedOverlay.OVERLAY);
        }
    }

    @Mod.EventBusSubscriber(modid = DamagePopMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ForgeBusEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            DamageFeedOverlay.tick();

            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) {
                return;
            }
            while (TOGGLE_KEY.consumeClick()) {
                runtimeEnabled = !runtimeEnabled;
                if (!runtimeEnabled) {
                    DamagePopRenderer.clear();
                    DamageFeedOverlay.clear();
                }
                Component msg = Component.translatable(
                    runtimeEnabled ? "damagepop.toggle.on" : "damagepop.toggle.off"
                );
                mc.player.displayClientMessage(msg, true);
            }
        }
    }
}
