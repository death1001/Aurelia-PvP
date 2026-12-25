package pvp.thanos.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.thanos.ability.ThanosAbilities;
import pvp.thanos.item.ThanosMorphStorage;

import static pvp.thanos.item.ThanosMorphStorage.locked;

/**
 * 拦截容器点击与热键交换：
 *  - 禁止操作绑定战甲
 *  - 宝石形态及 1 秒还原过渡期内，禁止往主手锁定槽、副手槽、护甲槽拖拽/点击/Swap 任何物品
 */
@Mixin(AbstractContainerMenu.class)
abstract class MenuMixin {
    @Inject(method = {"clicked", "m_150399_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void thanosClick(int index, int button, ClickType type, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (locked(menu.getCarried())
                || (index >= 0 && index < menu.slots.size() && locked(menu.getSlot(index).getItem()))
                || (type == ClickType.SWAP && button >= 0 && button <= 40 && locked(player.getInventory().getItem(button)))) {
            ci.cancel();
            return;
        }

        if (!ThanosAbilities.isWeaponLocked(player)) return;
        int lockedSlot = ThanosAbilities.getLockedSlot(player);
        if (lockedSlot < 0) return;

        // 禁止通过数字键或 F 键与主手锁定槽/副手槽交换物品
        if (type == ClickType.SWAP && (button == lockedSlot || button == 40)) {
            ThanosMorphStorage.notifyBlocked(player);
            ci.cancel();
            return;
        }

        // 禁止直接点击主手锁定槽、护甲槽（36..39）或副手槽（40）
        if (index >= 0 && index < menu.slots.size()) {
            Slot slot = menu.getSlot(index);
            if (slot.container == player.getInventory()) {
                int invIdx = slot.getContainerSlot();
                if (invIdx == lockedSlot || invIdx == 40 || (invIdx >= 36 && invIdx <= 39)) {
                    ThanosMorphStorage.notifyBlocked(player);
                    ci.cancel();
                }
            }
        }
    }
}
