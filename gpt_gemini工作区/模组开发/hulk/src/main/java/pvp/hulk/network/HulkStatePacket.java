package pvp.hulk.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import pvp.hulk.client.ClientHulkState;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * S2C：同步指定玩家的浩克变身状态、狂暴剩余 tick、强制触发动作及其序列号。
 * 广播给该玩家本人及所有追踪该玩家的客户端，保证多人联机视角动作完全一致。
 */
public record HulkStatePacket(
        UUID playerId,
        boolean transformed,
        int rageRemainingTicks,
        int action,
        int actionDurationTicks,
        int actionSeq
) {
    public static final int ACTION_NONE       = 0;
    public static final int ACTION_ATTACK     = 1;
    public static final int ACTION_SMASH      = 2;
    public static final int ACTION_ROAR       = 3;
    public static final int ACTION_SUPER_JUMP = 4;

    public static void encode(HulkStatePacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.playerId);
        buf.writeBoolean(msg.transformed);
        buf.writeVarInt(msg.rageRemainingTicks);
        buf.writeVarInt(msg.action);
        buf.writeVarInt(msg.actionDurationTicks);
        buf.writeVarInt(msg.actionSeq);
    }

    public static HulkStatePacket decode(FriendlyByteBuf buf) {
        return new HulkStatePacket(
                buf.readUUID(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt());
    }

    public static void handle(HulkStatePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHulkState.applyPacket(msg)));
        ctx.get().setPacketHandled(true);
    }
}
