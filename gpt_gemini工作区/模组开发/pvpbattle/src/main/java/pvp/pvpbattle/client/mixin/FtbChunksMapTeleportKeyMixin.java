package pvp.pvpbattle.client.mixin;
import dev.ftb.mods.ftblibrary.ui.input.Key;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.pvpbattle.MapTeleportClient;
@Mixin(targets="dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen",remap=false)
public abstract class FtbChunksMapTeleportKeyMixin {
    @Inject(method="keyPressed(Ldev/ftb/mods/ftblibrary/ui/input/Key;)Z",at=@At("HEAD"),cancellable=true,remap=false)
    private void aurelia$blockT(Key key,CallbackInfoReturnable<Boolean> ci){
        if(!MapTeleportClient.allowed()&&key.is(84))ci.setReturnValue(true);
    }
}