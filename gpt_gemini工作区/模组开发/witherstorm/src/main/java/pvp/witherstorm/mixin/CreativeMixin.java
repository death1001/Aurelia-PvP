package pvp.witherstorm.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static pvp.witherstorm.WitherStormManager.shouldCancelCreativeSlot;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeMixin {
    @Inject(method={"handleSetCreativeModeSlot","m_5964_"},at=@At("HEAD"),cancellable=true,remap=false)
    private void stormCreative(ServerboundSetCreativeModeSlotPacket packet,CallbackInfo ci) {
        var p=((ServerGamePacketListenerImpl)(Object)this).player;
        if (!p.serverLevel().getServer().isSameThread()) return;
        if (shouldCancelCreativeSlot(p, packet.getSlotNum(), packet.getItem())) {
            p.inventoryMenu.sendAllDataToRemote();
            ci.cancel();
        }
    }
}
