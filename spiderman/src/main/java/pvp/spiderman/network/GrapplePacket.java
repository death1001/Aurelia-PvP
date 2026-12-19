package pvp.spiderman.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.spiderman.ability.SpiderAbilities;

import java.util.function.Supplier;

/** 客户端按 G：携带瞄准到的方块坐标；detach=true 表示松手脱离。 */
public class GrapplePacket {
    private final BlockPos target;
    private final boolean detach;

    public GrapplePacket(BlockPos target) { this.target = target; this.detach = false; }
    private GrapplePacket(boolean detach) { this.target = BlockPos.ZERO; this.detach = detach; }
    public static GrapplePacket detach() { return new GrapplePacket(true); }

    public static void encode(GrapplePacket pkt, FriendlyByteBuf buf) {
        buf.writeBoolean(pkt.detach);
        buf.writeBlockPos(pkt.target);
    }

    public static GrapplePacket decode(FriendlyByteBuf buf) {
        boolean detach = buf.readBoolean();
        BlockPos pos = buf.readBlockPos();
        return detach ? GrapplePacket.detach() : new GrapplePacket(pos);
    }

    public static void handle(GrapplePacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p == null) return;
            if (pkt.detach) SpiderAbilities.detachGrapple(p);
            else SpiderAbilities.startGrapple(p, pkt.target);
        });
        c.setPacketHandled(true);
    }
}
