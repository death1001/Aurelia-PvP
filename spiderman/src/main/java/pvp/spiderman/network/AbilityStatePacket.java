package pvp.spiderman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;
import pvp.spiderman.client.ClientAbilityState;

import java.util.UUID;
import java.util.function.Supplier;

/** 服务端 -> 客户端：同步某玩家是否处于蜘蛛侠变身状态（供客户端按键/HUD 判断）。 */
public class AbilityStatePacket {
    private final UUID playerId;
    private final boolean transformed;

    public AbilityStatePacket(UUID playerId, boolean transformed) {
        this.playerId = playerId;
        this.transformed = transformed;
    }

    public static void encode(AbilityStatePacket pkt, FriendlyByteBuf buf) {
        buf.writeUUID(pkt.playerId);
        buf.writeBoolean(pkt.transformed);
    }

    public static AbilityStatePacket decode(FriendlyByteBuf buf) {
        return new AbilityStatePacket(buf.readUUID(), buf.readBoolean());
    }

    public static void handle(AbilityStatePacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> ClientAbilityState.set(pkt.playerId, pkt.transformed));
        c.setPacketHandled(true);
    }
}
