package pvp.captainamerica.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static pvp.captainamerica.item.CaptainAmericaArmor.locked;

@Mixin(AbstractContainerMenu.class)
abstract class MenuMixin {
    @Inject(method = {"clicked", "m_150399_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void captainamericaClick(int index, int button, ClickType type, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (locked(menu.getCarried())
                || (index >= 0 && index < menu.slots.size() && locked(menu.getSlot(index).getItem()))
                || (type == ClickType.SWAP && button >= 0 && button <= 40 && locked(player.getInventory().getItem(button)))) {
            if (!player.level().isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.containerMenu.sendAllDataToRemote(); // 与 CreativeMixin 一致，取消后同步避免幽灵格
            }
            ci.cancel();
        }
    }
}
