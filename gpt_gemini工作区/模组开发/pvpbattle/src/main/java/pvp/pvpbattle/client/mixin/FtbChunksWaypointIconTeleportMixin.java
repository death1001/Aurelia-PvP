package pvp.pvpbattle.client.mixin;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import pvp.pvpbattle.MapTeleportClient;
@Mixin(targets="dev.ftb.mods.ftbchunks.client.mapicon.WaypointMapIcon",remap=false)
public abstract class FtbChunksWaypointIconTeleportMixin {
    @Redirect(method="openWPContextMenu(Ldev/ftb/mods/ftbchunks/client/gui/LargeMapScreen;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;m_20310_(I)Z",remap=false),remap=false)
    private boolean aurelia$hideTeleport(LocalPlayer p,int level){return MapTeleportClient.allowed()&&p.hasPermissions(level);}
}