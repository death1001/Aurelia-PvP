package pvp.flashbang;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import pvp.flashbang.client.FlashOverlayState;

import java.util.function.Supplier;

public record FlashEffectS2CPacket(
        int variantIndex,
        int totalTicks,
        int holdTicks,
        float maxAlpha,
        float soundVolume
) {
    public static void encode(FlashEffectS2CPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.variantIndex);
        buf.writeVarInt(msg.totalTicks);
        buf.writeVarInt(msg.holdTicks);
        buf.writeFloat(msg.maxAlpha);
        buf.writeFloat(msg.soundVolume);
    }

    public static FlashEffectS2CPacket decode(FriendlyByteBuf buf) {
        return new FlashEffectS2CPacket(
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readFloat(),
                buf.readFloat()
        );
    }

    public static void handle(FlashEffectS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                FlashOverlayState.trigger(
                        msg.variantIndex,
                        msg.totalTicks,
                        msg.holdTicks,
                        msg.maxAlpha,
                        msg.soundVolume
                )
        ));
        ctx.setPacketHandled(true);
    }
}
