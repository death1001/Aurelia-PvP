package pvp.saiyan.mixin;

import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.saiyan.ability.SaiyanManager;

@Mixin(Inventory.class)
abstract class InventoryPickupMixin {
    @Inject(method = {"getFreeSlot", "m_36062_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void saiyanSkipLockedSlot(CallbackInfoReturnable<Integer> cir) {
        Inventory inv = (Inventory) (Object) this;
        if (!SaiyanManager.isWeaponLocked(inv.player)) return;
        int lockedSlot = SaiyanManager.getLockedSlot(inv.player);
        for (int i = 0; i < inv.items.size(); i++) {
            if (i == lockedSlot) continue;
            if (inv.items.get(i).isEmpty()) {
                cir.setReturnValue(i);
                return;
            }
        }
        cir.setReturnValue(-1);
    }
}
