package pvp.saiyan.mixin;

import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.saiyan.ability.SaiyanManager;
import pvp.saiyan.client.SaiyanClientKeys;

@Mixin(Inventory.class)
abstract class HotbarLockMixin {
    @Inject(method = {"swapPaint", "m_35988_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void saiyanBlockScroll(double direction, CallbackInfo ci) {
        Inventory inv = (Inventory) (Object) this;
        if (SaiyanManager.isWeaponLocked(inv.player)) {
            int locked = SaiyanManager.getLockedSlot(inv.player);
            if (locked >= 0) inv.selected = locked;
            SaiyanClientKeys.onClientWeaponBlocked();
            ci.cancel();
        }
    }
}
