package pvp.hud.mixin;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.hud.client.BattlePanel;
/** Skip only the duplicate textual stamina readout in the gun card context, never the hotbar itself. */
@Pseudo @Mixin(targets="pvp.dodge.Client",remap=false)
abstract class DodgeReadoutMixin {
 @Inject(method="hud",at=@At("HEAD"),cancellable=true,remap=false,require=0)
 private static void unified$shooting(RenderGuiOverlayEvent.Post e,CallbackInfo cb){
     if(e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())&&BattlePanel.replaceDodgeReadout())cb.cancel();
 }
}
