package pvp.spiderman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import pvp.spiderman.client.ClientDomainHandler;

import java.util.function.Supplier;

/**
 * 服务端 -> 客户端 领域屏障状态同步包。
 * 替代服务端每 3 tick 发送 320 个独立粒子包，由客户端按实体位置本地渲染。
 * remainingTicks > 0: 启用/刷新领域；remainingTicks == 0: 移除指定领域；ownerEntityId < 0: 清空全部。
 */
public record DomainSyncPacket(int ownerEntityId, float radius, int remainingTicks) {

    public static void encode(DomainSyncPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.ownerEntityId);
        buf.writeFloat(pkt.radius);
        buf.writeVarInt(pkt.remainingTicks);
    }

    public static DomainSyncPacket decode(FriendlyByteBuf buf) {
        return new DomainSyncPacket(buf.readVarInt(), buf.readFloat(), buf.readVarInt());
    }

    public static void handle(DomainSyncPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        ClientDomainHandler.onSync(pkt.ownerEntityId, pkt.radius, pkt.remainingTicks)));
        ctx.get().setPacketHandled(true);
    }
}
