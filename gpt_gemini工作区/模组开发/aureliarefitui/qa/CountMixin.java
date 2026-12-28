package net.aurelia.inputqa.mix;
import com.tacz.guns.client.input.ReloadKey;
import net.aurelia.inputqa.Probe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=ReloadKey.class,remap=false) public class CountMixin {
 @Inject(method="onReloadPress",at=@At("HEAD")) private static void count(CallbackInfoReturnable<Boolean> ci){Probe.reloadCalls++;}
}
