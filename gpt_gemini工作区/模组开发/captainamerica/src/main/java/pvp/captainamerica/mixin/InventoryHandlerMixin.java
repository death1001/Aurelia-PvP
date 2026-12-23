package pvp.captainamerica.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import static pvp.captainamerica.item.CaptainAmericaArmor.locked;

@Mixin(value = InvWrapper.class, remap = false)
abstract class InventoryHandlerMixin {
    @Inject(method = "extractItem", at = @At("HEAD"), cancellable = true)
    private void captainamericaExtract(int slot, int amount, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        var wrapper = (InvWrapper) (Object) this;
        if (wrapper.getInv() instanceof Inventory && locked(wrapper.getStackInSlot(slot))) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "setStackInSlot", at = @At("HEAD"), cancellable = true)
    private void captainamericaSet(int slot, ItemStack stack, CallbackInfo ci) {
        var wrapper = (InvWrapper) (Object) this;
        if (locked(stack) || (wrapper.getInv() instanceof Inventory && locked(wrapper.getStackInSlot(slot)))) {
            ci.cancel();
        }
    }

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void captainamericaInsert(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (locked(stack)) {
            cir.setReturnValue(stack);
        }
    }
}
