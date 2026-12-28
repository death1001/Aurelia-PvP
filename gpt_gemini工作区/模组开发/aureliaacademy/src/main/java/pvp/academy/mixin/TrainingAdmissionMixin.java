package pvp.academy.mixin;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.academy.Academy;

/** Keep legacy automatic loans and Practice lifecycle out of opted-in academy sessions only. */
@Pseudo
@Mixin(targets="pvp.training.Training",remap=false)
abstract class TrainingAdmissionMixin {
 @Inject(method="allowed",at=@At("HEAD"),cancellable=true,remap=false)
 private static void whitecourtAdmission(ServerPlayer p,CallbackInfoReturnable<Boolean> ci){
  if(Academy.active(p))ci.setReturnValue(false);
 }
}