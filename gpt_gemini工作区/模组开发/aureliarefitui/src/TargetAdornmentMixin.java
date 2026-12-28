package net.aurelia.refit.mixins;
import net.aurelia.refit.Gate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets={"yesman.epicfight.client.gui.TargetIndicator", "yesman.epicfight.client.gui.HealthBar"}, remap=false)
public abstract class TargetAdornmentMixin {
    @Inject(method="shouldDraw",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void aurelia$hideWorldGuideDuringRefit(CallbackInfoReturnable<Boolean> cir) {
        if (Gate.isRefitOpen()) cir.setReturnValue(false);
    }
}