package pvp.ironman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.ironman.ability.IronManAbilities;

import java.util.function.Supplier;

/** 客户端跳跃键按住/松开同步，供服务端喷气飞行判断上升或悬停/缓降。 */
public class FlightControlPacket {
    private final boolean ascending;

    public FlightControlPacket(boolean ascending) {
        this.ascending = ascending;
    }

    public static void encode(FlightControlPacket pkt, FriendlyByteBuf buf) {
        buf.writeBoolean(pkt.ascending);
    }

    public static FlightControlPacket decode(FriendlyByteBuf buf) {
        return new FlightControlPacket(buf.readBoolean());
    }

    public static void handle(FlightControlPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p != null && IronManAbilities.isTransformed(p)) {
                IronManAbilities.setFlightAscending(p.getUUID(), pkt.ascending);
            }
        });
        c.setPacketHandled(true);
    }
}
