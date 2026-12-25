package pvp.thanos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import pvp.thanos.client.ClientThanosState;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 服务端 -> 客户端同步玩家灭霸变身状态、锁定槽位、动作序列、预知状态及 Z/X/C 冷却。
 */
public record ThanosStatePacket(
        UUID playerId,
        boolean transformed,
        boolean untransforming,
        int lockedSlot,
        int timeBuffRemain,
        int realityCdRemain,
        int beamCdRemain,
        int snapCdRemain,
        boolean beamActive,
        boolean snapWindup,
        int action,
        int actionDuration,
        int actionSeq
) {
    public static final int ACTION_NONE   = 0;
    public static final int ACTION_ATTACK = 1;
    public static final int ACTION_BEAM   = 2;
    public static final int ACTION_BLINK  = 3;
    public static final int ACTION_SNAP   = 4;

    public static void encode(ThanosStatePacket p, FriendlyByteBuf buf) {
        buf.writeUUID(p.playerId);
        buf.writeBoolean(p.transformed);
        buf.writeBoolean(p.untransforming);
        buf.writeVarInt(p.lockedSlot);
        buf.writeVarInt(p.timeBuffRemain);
        buf.writeVarInt(p.realityCdRemain);
        buf.writeVarInt(p.beamCdRemain);
        buf.writeVarInt(p.snapCdRemain);
        buf.writeBoolean(p.beamActive);
        buf.writeBoolean(p.snapWindup);
        buf.writeVarInt(p.action);
        buf.writeVarInt(p.actionDuration);
        buf.writeVarInt(p.actionSeq);
    }

    public static ThanosStatePacket decode(FriendlyByteBuf buf) {
        return new ThanosStatePacket(
                buf.readUUID(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt());
    }

    public static void handle(ThanosStatePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientThanosState.apply(msg)));
        ctx.get().setPacketHandled(true);
    }
}
