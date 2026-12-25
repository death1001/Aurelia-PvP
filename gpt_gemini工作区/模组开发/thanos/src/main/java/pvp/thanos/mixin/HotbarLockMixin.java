package pvp.thanos.mixin;

import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.thanos.ability.ThanosAbilities;
import pvp.thanos.client.ThanosClientKeys;

/** 客户端立即拦截鼠标滚轮切换快捷栏，避免本地快捷栏闪烁。 */
@Mixin(Inventory.class)
abstract class HotbarLockMixin {
    @Inject(method = {"swapPaint", "m_35988_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void thanosBlockScroll(double direction, CallbackInfo ci) {
        Inventory inv = (Inventory) (Object) this;
        if (ThanosAbilities.isWeaponLocked(inv.player)) {
            int locked = ThanosAbilities.getLockedSlot(inv.player);
            if (locked >= 0) inv.selected = locked;
            ThanosClientKeys.onClientWeaponBlocked();
            ci.cancel();
        }
    }
}
