package pvp.thanos.mixin;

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
import pvp.thanos.ability.ThanosAbilities;
import pvp.thanos.item.ThanosMorphStorage;

import static pvp.thanos.item.ThanosMorphStorage.locked;

/**
 * 服务端数据包级拦截：
 *  1. 禁止创造模式修改绑定战甲与锁定的主/副手槽
 *  2. 宝石形态期间拦截快捷栏切换包（滚轮/数字键）并立即纠正回 lockedSlot
 *  3. 宝石形态期间拦截 F 键主副手交换包（SWAP_ITEM_WITH_OFFHAND）
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeMixin {
    @Inject(method = {"handleSetCreativeModeSlot", "m_5964_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void thanosCreative(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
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
        if (ThanosAbilities.isWeaponLocked(p)) {
            int lockedSlot = ThanosAbilities.getLockedSlot(p);
            int hotbarMenuSlot = 36 + lockedSlot;
            if (slot == hotbarMenuSlot || slot == 45) {
                ThanosMorphStorage.notifyBlocked(p);
                p.inventoryMenu.sendAllDataToRemote();
                ci.cancel();
            }
        }
    }

    @Inject(method = {"handleSetCarriedItem", "m_7798_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void thanosBlockHotbarSwitch(ServerboundSetCarriedItemPacket packet, CallbackInfo ci) {
        ServerPlayer p = ((ServerGamePacketListenerImpl) (Object) this).player;
        if (!p.serverLevel().getServer().isSameThread()) return;
        if (!ThanosAbilities.isWeaponLocked(p)) return;
        int lockedSlot = ThanosAbilities.getLockedSlot(p);
        if (lockedSlot >= 0 && packet.getSlot() != lockedSlot) {
            p.getInventory().selected = lockedSlot;
            p.connection.send(new ClientboundSetCarriedItemPacket(lockedSlot));
            ThanosMorphStorage.notifyBlocked(p);
            ci.cancel();
        }
    }

    @Inject(method = {"handlePlayerAction", "m_7502_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void thanosBlockOffhandSwap(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        ServerPlayer p = ((ServerGamePacketListenerImpl) (Object) this).player;
        if (!p.serverLevel().getServer().isSameThread()) return;
        if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
                && ThanosAbilities.isWeaponLocked(p)) {
            ThanosMorphStorage.notifyBlocked(p);
            p.inventoryMenu.sendAllDataToRemote();
            ci.cancel();
        }
    }
}
