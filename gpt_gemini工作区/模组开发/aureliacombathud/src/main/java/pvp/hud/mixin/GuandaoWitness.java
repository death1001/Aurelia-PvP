package pvp.hud.mixin;
import pvp.hud.client.ResourceBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="pvp.guandao.client.Client",remap=false)
abstract class GuandaoWitness {
 @Inject(method="receive(Ljava/lang/Object;)V",at=@At("TAIL"),remap=false,require=0)
 private static void unified$observe(Object p,CallbackInfo ci){if(p!=null&&p.getClass().getName().equals("pvp.guandao.Net$Hud"))ResourceBridge.note("guandao");}
}