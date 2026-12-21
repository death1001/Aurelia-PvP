package pvp.banquet67.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import pvp.banquet67.client.ClientDomainHandler;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 同步激活中的 67 会员制餐厅领域信息到客户端，用于世界空间光环与核心光柱渲染。
 */
public record DomainSyncPacket(byte op, UUID domainId, double x, double y, double z,
                               float radius, int age, float coreHpRatio, PlayerStatePacket state, ServiceStatus status) {
    public static final byte OP_SYNC = 0;
    public static final byte OP_REMOVE = 1;
    public static final byte OP_CLEAR_ALL = 2;

    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static DomainSyncPacket sync(UUID domainId, double x, double y, double z,
                                        float radius, int age, float coreHpRatio, PlayerStatePacket state, ServiceStatus status) {
        return new DomainSyncPacket(OP_SYNC, domainId, x, y, z, radius, age, coreHpRatio, state, status);
    }

    public static DomainSyncPacket remove(UUID domainId) {
        return new DomainSyncPacket(OP_REMOVE, domainId, 0, 0, 0, 0, 0, 0, PlayerStatePacket.OUTSIDE, ServiceStatus.EMPTY);
    }

    public static DomainSyncPacket clearAll() {
        return new DomainSyncPacket(OP_CLEAR_ALL, ZERO_UUID, 0, 0, 0, 0, 0, 0, PlayerStatePacket.OUTSIDE, ServiceStatus.EMPTY);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeByte(op);
        buf.writeUUID(domainId);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(radius);
        buf.writeVarInt(age);
        buf.writeFloat(coreHpRatio);
        state.encode(buf);
        status.encode(buf);
    }

    public static DomainSyncPacket decode(FriendlyByteBuf buf) {
        return new DomainSyncPacket(
                buf.readByte(),
                buf.readUUID(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readFloat(), PlayerStatePacket.decode(buf), ServiceStatus.decode(buf)
        );
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientDomainHandler.onDomainSync(this)));
        ctx.get().setPacketHandled(true);
    }
}
