package pvp.saiyan.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.saiyan.ability.SaiyanManager;
import pvp.saiyan.item.SaiyanMorphStorage;

import static pvp.saiyan.item.SaiyanMorphStorage.locked;

@Mixin(AbstractContainerMenu.class)
abstract class MenuMixin {
    @Inject(method = {"clicked", "m_150399_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void saiyanClick(int index, int button, ClickType type, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (locked(menu.getCarried())
                || (index >= 0 && index < menu.slots.size() && locked(menu.getSlot(index).getItem()))
                || (type == ClickType.SWAP && button >= 0 && button <= 40 && locked(player.getInventory().getItem(button)))) {
            ci.cancel();
            return;
        }

        if (!SaiyanManager.isWeaponLocked(player)) return;
        int lockedSlot = SaiyanManager.getLockedSlot(player);
        if (lockedSlot < 0) return;

        if (type == ClickType.SWAP && (button == lockedSlot || button == 40)) {
            SaiyanMorphStorage.notifyBlocked(player);
            ci.cancel();
            return;
        }

        if (index >= 0 && index < menu.slots.size()) {
            Slot slot = menu.getSlot(index);
            if (slot.container == player.getInventory()) {
                int invIdx = slot.getContainerSlot();
                if (invIdx == lockedSlot || invIdx == 40 || (invIdx >= 36 && invIdx <= 39)) {
                    SaiyanMorphStorage.notifyBlocked(player);
                    ci.cancel();
                }
            }
        }
    }
}
