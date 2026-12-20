package pvp.starbolt.client.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.starbolt.client.EpicBridge;

@Pseudo
@Mixin(targets="yesman.epicfight.api.client.animation.ClientAnimator",remap=false)
abstract class EpicHook {
    @Inject(method="getPose(F)Lyesman/epicfight/api/animation/Pose;",at=@At("RETURN"),remap=false)
    private void starbolt$pose(float partial,CallbackInfoReturnable<Object> result){
        EpicBridge.apply(this,result.getReturnValue(),partial);
    }
}
