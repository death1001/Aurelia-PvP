package pvp.pvpbattle.client.mixin;
import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import dev.ftb.mods.ftblibrary.ui.input.Key;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.pvpbattle.MapTeleportClient;
@Mixin(targets="dev.ftb.mods.ftbchunks.client.mapicon.StaticMapIcon",remap=false)
public abstract class FtbChunksStaticIconTeleportMixin {
    @Inject(method="handleKeypress(Ldev/ftb/mods/ftbchunks/api/client/icon/MapIcon;Ldev/ftb/mods/ftblibrary/ui/BaseScreen;Ldev/ftb/mods/ftblibrary/ui/input/Key;)Z",at=@At("HEAD"),cancellable=true,remap=false)
    private static void aurelia$blockIconT(MapIcon icon,BaseScreen screen,Key key,CallbackInfoReturnable<Boolean> ci){
        if(!MapTeleportClient.allowed()&&key.is(84)&&screen instanceof dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen)ci.setReturnValue(true);
    }
}