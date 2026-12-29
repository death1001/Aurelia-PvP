package pvp.training.mix;
import net.minecraft.world.inventory.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.training.ShelfCustody;

/** Ordinary private inventory remains vanilla; only trial items are barred from crafting/storage. */
@Mixin(AbstractContainerMenu.class)
abstract class ShelfInventoryGuard {
    @Inject(method={"clicked","m_150399_"},at=@At("HEAD"),cancellable=true,remap=false)
    private void aurelia$shelfCustody(int slot,int mouse,ClickType type,Player who,CallbackInfo ci){
        if(who instanceof ServerPlayer p && ShelfCustody.reject((AbstractContainerMenu)(Object)this,p,slot,mouse,type)){
            ((AbstractContainerMenu)(Object)this).sendAllDataToRemote();ci.cancel();
        }
    }
}
