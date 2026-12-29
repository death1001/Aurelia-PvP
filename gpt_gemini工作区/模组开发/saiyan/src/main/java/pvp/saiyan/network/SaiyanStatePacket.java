package pvp.saiyan.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import pvp.saiyan.client.ClientSaiyanState;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 服务端权威全量状态快照包（仅状态变化或重连/新观察者时发送，绝不每 tick 广播）。
 */
public final class SaiyanStatePacket {
    public static final int FLAG_KAIOKEN        = 1;
    public static final int FLAG_SSJ3_BOOST     = 1 << 1;
    public static final int FLAG_SSJ4_LIMIT     = 1 << 2;
    public static final int FLAG_FLYING         = 1 << 3;
    public static final int FLAG_RAGE_HIT_FLASH = 1 << 4;
    public static final int FLAG_SSJ4_LIMIT_USED = 1 << 5;

    public final UUID playerId;
    public final int formLevel;
    public final int renderFormLevel; // 进阶过渡中允许展示目标形态演出，但正式形态仍以 formLevel 为准
    public final int actionId;
    public final String animClip;
    public final int seq;
    public final long startTick;
    public final long endTick;
    public final int windupTicks, activeTicks;
    public final int rageHalf;
    public final int flags;
    public final int lockedSlot;
    public final int fxLayer;
    public final int flyRemainTicks;
    public final long[] extraCdEnd;   // Z, X, C 三个第二排技能冷却结束绝对 tick
    public final int[] extraCdTotal;  // Z, X, C 对应总冷却 tick

    public SaiyanStatePacket(UUID playerId, int formLevel, int renderFormLevel, int actionId,
                             String animClip, int seq, long startTick, long endTick,
                             int rageHalf, int flags, int lockedSlot, int fxLayer,
                             int flyRemainTicks, long[] extraCdEnd, int[] extraCdTotal, int windupTicks, int activeTicks) {
        this.playerId = playerId;
        this.formLevel = formLevel;
        this.renderFormLevel = renderFormLevel;
        this.actionId = actionId;
        this.animClip = animClip == null ? "" : animClip;
        this.seq = seq;
        this.startTick = startTick;
        this.windupTicks = windupTicks;
        this.activeTicks = activeTicks;
        this.endTick = endTick;
        this.rageHalf = rageHalf;
        this.flags = flags;
        this.lockedSlot = lockedSlot;
        this.fxLayer = fxLayer;
        this.flyRemainTicks = flyRemainTicks;
        this.extraCdEnd = extraCdEnd != null && extraCdEnd.length == 3 ? extraCdEnd : new long[3];
        this.extraCdTotal = extraCdTotal != null && extraCdTotal.length == 3 ? extraCdTotal : new int[3];
    }

    public static void encode(SaiyanStatePacket pkt, FriendlyByteBuf buf) {
        buf.writeUUID(pkt.playerId);
        buf.writeVarInt(pkt.formLevel);
        buf.writeVarInt(pkt.renderFormLevel);
        buf.writeVarInt(pkt.actionId);
        buf.writeUtf(pkt.animClip, 96);
        buf.writeVarInt(pkt.seq);
        buf.writeLong(pkt.startTick);
        buf.writeLong(pkt.endTick);
        buf.writeVarInt(pkt.rageHalf);
        buf.writeVarInt(pkt.flags);
        buf.writeVarInt(pkt.lockedSlot);
        buf.writeVarInt(pkt.fxLayer);
        buf.writeVarInt(pkt.flyRemainTicks);
        buf.writeVarInt(pkt.windupTicks);
        buf.writeVarInt(pkt.activeTicks);
        for (int i = 0; i < 3; i++) {
            buf.writeLong(pkt.extraCdEnd[i]);
            buf.writeVarInt(pkt.extraCdTotal[i]);
        }
    }

    public static SaiyanStatePacket decode(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        int form = buf.readVarInt();
        int renderForm = buf.readVarInt();
        int action = buf.readVarInt();
        String clip = buf.readUtf(96);
        int seq = buf.readVarInt();
        long st = buf.readLong();
        long et = buf.readLong();
        int rage = buf.readVarInt();
        int flags = buf.readVarInt();
        int slot = buf.readVarInt();
        int fx = buf.readVarInt();
        int fly = buf.readVarInt();
        int windup = buf.readVarInt(), active = buf.readVarInt();
        long[] cdEnd = new long[3];
        int[] cdTot = new int[3];
        for (int i = 0; i < 3; i++) {
            cdEnd[i] = buf.readLong();
            cdTot[i] = buf.readVarInt();
        }
        return new SaiyanStatePacket(id, form, renderForm, action, clip, seq, st, et,
                rage, flags, slot, fx, fly, cdEnd, cdTot, windup, active);
    }

    public static void handle(SaiyanStatePacket pkt, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSaiyanState.apply(pkt)));
        ctx.get().setPacketHandled(true);
    }
}
