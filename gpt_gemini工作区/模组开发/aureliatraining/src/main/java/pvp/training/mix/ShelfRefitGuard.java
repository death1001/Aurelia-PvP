package pvp.training.mix;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.training.ShelfCustody;

/** Only governs marked training loans. Native virtual refit still validates request token, selected slot and compatibility. */
@Pseudo @Mixin(targets="net.aurelia.virtualrefit.VirtualRefit",remap=false)
abstract class ShelfRefitGuard {
    @Inject(method="apply",at=@At("HEAD"),cancellable=true,remap=false)
    private static void aurelia$trialScope(ServerPlayer p,@Coerce Object req,CallbackInfoReturnable<Boolean> cir){
        if(p!=null&&ShelfCustody.denyVirtualRefit(p))cir.setReturnValue(false);
    }
}