package pvp.spiderman.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static pvp.spiderman.item.SpiderArmor.locked;

@Mixin(AbstractContainerMenu.class)
abstract class MenuMixin {
    @Inject(method = {"clicked", "m_150399_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void spiderClick(int index, int button, ClickType type, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (locked(menu.getCarried())
                || (index >= 0 && index < menu.slots.size() && locked(menu.getSlot(index).getItem()))
                || (type == ClickType.SWAP && button >= 0 && button <= 40 && locked(player.getInventory().getItem(button)))) {
            ci.cancel();
        }
    }
}
