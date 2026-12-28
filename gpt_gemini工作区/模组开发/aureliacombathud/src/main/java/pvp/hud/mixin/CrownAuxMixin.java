package pvp.hud.mixin;
import pvp.hud.client.KingAux;
import net.minecraftforge.client.event.RenderGuiEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="pvp.eclipseking.client.CrownHUD",remap=false)
abstract class CrownAuxMixin {
 @Inject(method="draw",at=@At("HEAD"),cancellable=true,remap=false,require=0)
 private static void unified$aux(RenderGuiEvent.Post e,CallbackInfo ci){if(KingAux.draw(e.getGuiGraphics()))ci.cancel();}
}