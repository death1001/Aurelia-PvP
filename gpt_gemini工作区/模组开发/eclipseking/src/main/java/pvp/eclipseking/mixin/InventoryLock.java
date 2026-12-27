package pvp.eclipseking.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.eclipseking.Transformation;

@Mixin(value=ServerGamePacketListenerImpl.class,remap=false)
abstract class InventoryLock {
    @Inject(method={"handlePlaceRecipe","m_7191_"},at=@At("HEAD"),cancellable=true)
    private void eclipseRecipe(CallbackInfo ci) { eclipseReject(ci); }
    // On Netty, let vanilla enqueue the packet. Only inspect the player on the main thread.
    @Inject(method={"handleContainerClick","m_5914_"},at=@At("HEAD"),cancellable=true)
    private void eclipseClick(CallbackInfo ci) { eclipseReject(ci); }
    @Inject(method={"handleSetCreativeModeSlot","m_5964_"},at=@At("HEAD"),cancellable=true)
    private void eclipseCreative(CallbackInfo ci) { eclipseReject(ci); }
    @Inject(method={"handleSetCarriedItem","m_7798_"},at=@At("HEAD"),cancellable=true)
    private void eclipseSelect(CallbackInfo ci) { eclipseReject(ci); }
    @Inject(method={"handlePickItem","m_7965_"},at=@At("HEAD"),cancellable=true)
    private void eclipsePick(CallbackInfo ci) { eclipseReject(ci); }
    @Inject(method={"handlePlayerAction","m_7502_"},at=@At("HEAD"),cancellable=true)
    private void eclipseSwap(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        var a=packet.getAction();
        if(a==ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND ||
            a==ServerboundPlayerActionPacket.Action.DROP_ITEM ||
            a==ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS) eclipseReject(ci);
    }
    @org.spongepowered.asm.mixin.Unique
    private void eclipseReject(CallbackInfo ci) {
        var p=((ServerGamePacketListenerImpl)(Object)this).player;
        if (p.server.isSameThread() && Transformation.pending(p)) {
            ci.cancel();
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(p.getInventory().selected));
            p.containerMenu.sendAllDataToRemote();
        }
    }
}
