package pvp.pvpbattle.client.mixin;
import dev.architectury.networking.NetworkManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.MapTeleportPolicy;
/** This is a common-side mixin despite the legacy package name. Stop before permission/position/height handling. */
@Mixin(targets="dev.ftb.mods.ftbchunks.net.TeleportFromMapPacket",remap=false)
public abstract class FtbChunksTeleportPacketMixin {
    @Inject(method="handle(Ldev/architectury/networking/NetworkManager$PacketContext;)V",at=@At("HEAD"),cancellable=true,remap=false)
    private void aurelia$blockMapTeleport(NetworkManager.PacketContext context, CallbackInfo ci){
        if(MapTeleportPolicy.serverAllowed())return;
        ci.cancel();
        if(context.getPlayer() instanceof ServerPlayer p)p.displayClientMessage(Component.literal("§c本服已关闭地图与标点传送。"),true);
    }
}