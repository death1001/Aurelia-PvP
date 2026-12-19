package pvp.spiderman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.spiderman.ability.SpiderAbilities;

import java.util.function.Supplier;

/** 客户端按 R：超级跳。 */
public class SuperJumpPacket {
    public static void encode(SuperJumpPacket pkt, FriendlyByteBuf buf) {}
    public static SuperJumpPacket decode(FriendlyByteBuf buf) { return new SuperJumpPacket(); }

    public static void handle(SuperJumpPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p != null) SpiderAbilities.superJump(p);
        });
        c.setPacketHandled(true);
    }
}
