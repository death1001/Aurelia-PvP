package pvp.spiderman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.spiderman.ability.SpiderAbilities;

import java.util.function.Supplier;

/** 客户端普通跳跃键：服务器核验实际地面/滞空状态。 */
public record SuperJumpPacket(boolean groundIntent) {
    public static void encode(SuperJumpPacket pkt, FriendlyByteBuf buf) { buf.writeBoolean(pkt.groundIntent()); }
    public static SuperJumpPacket decode(FriendlyByteBuf buf) { return new SuperJumpPacket(buf.readBoolean()); }

    public static void handle(SuperJumpPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p != null) SpiderAbilities.superJump(p, pkt.groundIntent());
        });
        c.setPacketHandled(true);
    }
}
