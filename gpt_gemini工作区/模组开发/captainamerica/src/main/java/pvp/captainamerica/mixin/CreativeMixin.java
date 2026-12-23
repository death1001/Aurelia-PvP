package pvp.captainamerica.mixin;

import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static pvp.captainamerica.item.CaptainAmericaArmor.locked;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeMixin {
    @Inject(method = {"handleSetCreativeModeSlot", "m_5964_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void captainamericaCreative(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        var p = ((ServerGamePacketListenerImpl) (Object) this).player;
        if (!p.serverLevel().getServer().isSameThread()) return;
        int slot = packet.getSlotNum();
        if (locked(packet.getItem())
                || (slot >= 0 && slot < p.inventoryMenu.slots.size()
                && locked(p.inventoryMenu.getSlot(slot).getItem()))) {
            p.inventoryMenu.sendAllDataToRemote();
            ci.cancel();
        }
    }
}
