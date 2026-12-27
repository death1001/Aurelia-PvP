package pvp.saiyan.mixin;

import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.saiyan.ability.SaiyanManager;
import pvp.saiyan.item.SaiyanMorphStorage;

import static pvp.saiyan.item.SaiyanMorphStorage.locked;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeMixin {
    @Inject(method = {"handleSetCreativeModeSlot", "m_5964_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void saiyanCreative(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        ServerPlayer p = ((ServerGamePacketListenerImpl) (Object) this).player;
        if (!p.serverLevel().getServer().isSameThread()) return;
        int slot = packet.getSlotNum();
        if (locked(packet.getItem())
                || (slot >= 0 && slot < p.inventoryMenu.slots.size()
                && locked(p.inventoryMenu.getSlot(slot).getItem()))) {
            p.inventoryMenu.sendAllDataToRemote();
            ci.cancel();
            return;
        }
    }

    @Inject(method = {"handlePlayerAction", "m_7502_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void saiyanBlockOffhandSwap(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        ServerPlayer p = ((ServerGamePacketListenerImpl) (Object) this).player;
        if (!p.serverLevel().getServer().isSameThread()) return;
        if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
                && (locked(p.getMainHandItem()) || locked(p.getOffhandItem()))) {
            SaiyanMorphStorage.notifyBlocked(p);
            p.inventoryMenu.sendAllDataToRemote();
            ci.cancel();
        }
    }
}
