package net.aurelia.virtualrefit.mixins;
import net.aurelia.virtualrefit.VirtualRefit;
import com.tacz.guns.network.message.*;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
// The native virtual, physical-refit and detach entrypoints cannot be used to bypass the validated session path.
@Mixin(targets={"com.tacz.guns.network.message.ClientMessageInstallVirtualAttachment","com.tacz.guns.network.message.ClientMessageRefitGun","com.tacz.guns.network.message.ClientMessageUnloadAttachment"},remap=false)
public abstract class NativeRefitGuard {
    @Inject(method="lambda$handle$0",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private static void aurelia$onlyValidatedRefit(CallbackInfo ci){ci.cancel();}
}