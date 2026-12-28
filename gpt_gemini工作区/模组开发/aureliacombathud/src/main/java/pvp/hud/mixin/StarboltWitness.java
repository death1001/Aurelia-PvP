package pvp.hud.mixin;
import pvp.hud.client.ResourceBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="pvp.starbolt.client.StarboltHud",remap=false)
abstract class StarboltWitness {
 @Inject(method="receive(Lpvp/starbolt/StarboltNet$S2CHudPacket;)V",at=@At("TAIL"),remap=false,require=0)
 private static void unified$observe(@Coerce Object p,CallbackInfo ci){if(p!=null)ResourceBridge.note("starbolt");}
}