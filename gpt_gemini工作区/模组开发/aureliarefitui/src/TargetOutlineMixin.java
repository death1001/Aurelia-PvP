package net.aurelia.refit.mixins;
import net.aurelia.refit.Gate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets={"yesman.epicfight.api.client.camera.EpicFightCameraAPI"}, remap=false)
public abstract class TargetOutlineMixin {
    @Inject(method="shouldHighlightTarget",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void aurelia$hideWorldGuideDuringRefit(CallbackInfoReturnable<Boolean> cir) {
        if (Gate.isRefitOpen()) cir.setReturnValue(false);
    }
}