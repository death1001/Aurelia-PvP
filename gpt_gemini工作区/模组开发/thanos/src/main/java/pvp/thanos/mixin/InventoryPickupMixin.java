package pvp.thanos.mixin;

import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.thanos.ability.ThanosAbilities;

/**
 * 拾取物品时跳过被锁定的主手槽，使拾取到的任何物品都只进入背包其他空位存放，不会落入主手生效。
 */
@Mixin(Inventory.class)
abstract class InventoryPickupMixin {
    @Inject(method = {"getFreeSlot", "m_36062_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void thanosSkipLockedSlot(CallbackInfoReturnable<Integer> cir) {
        Inventory inv = (Inventory) (Object) this;
        if (!ThanosAbilities.isWeaponLocked(inv.player)) return;
        int lockedSlot = ThanosAbilities.getLockedSlot(inv.player);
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
