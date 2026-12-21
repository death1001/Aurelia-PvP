package pvp.banquet67.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import pvp.banquet67.client.ClientDomainHandler;

import java.util.function.Supplier;

/**
 * 一次性视觉与音效演出信号包（开域、必杀「MJ! MJ!」全屏文字、破域爆炸）。
 */
public record DomainCuePacket(java.util.UUID domainId, byte kind, double x, double y, double z) {
    public static final byte KIND_OPEN = 0;
    public static final byte KIND_FINISHER = 1;
    public static final byte KIND_BREAK = 2;
    public static final byte KIND_FROST = 3;

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(domainId);
        buf.writeByte(kind);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
    }

    public static DomainCuePacket decode(FriendlyByteBuf buf) {
        return new DomainCuePacket(buf.readUUID(), buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientDomainHandler.onCue(this)));
        ctx.get().setPacketHandled(true);
    }
}
