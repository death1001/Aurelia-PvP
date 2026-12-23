package pvp.ironman.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.ironman.ability.IronManAbilities;

import java.util.function.Supplier;

/** 客户端按 G：携带瞄准到的方块坐标；detach=true 表示松手脱离。 */
public class SwingPacket {
    private final BlockPos target;
    private final boolean detach;

    public SwingPacket(BlockPos target) { this.target = target; this.detach = false; }
    private SwingPacket(boolean detach) { this.target = BlockPos.ZERO; this.detach = detach; }
    public static SwingPacket detach() { return new SwingPacket(true); }

    public static void encode(SwingPacket pkt, FriendlyByteBuf buf) {
        buf.writeBoolean(pkt.detach);
        buf.writeBlockPos(pkt.target);
    }

    public static SwingPacket decode(FriendlyByteBuf buf) {
        boolean detach = buf.readBoolean();
        BlockPos pos = buf.readBlockPos();
        return detach ? SwingPacket.detach() : new SwingPacket(pos);
    }

    public static void handle(SwingPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p == null) return;
            if (pkt.detach) IronManAbilities.detachGrapple(p);
            else IronManAbilities.startGrapple(p, pkt.target);
        });
        c.setPacketHandled(true);
    }
}
