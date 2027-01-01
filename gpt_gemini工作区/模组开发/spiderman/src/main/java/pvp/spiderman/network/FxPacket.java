package pvp.spiderman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import java.util.function.Supplier;
import pvp.spiderman.client.ClientDomainHandler;

public record FxPacket(int id, int kind, int data) {
    public static final int WEAVE=0, RELEASE=1, JUMP=2, LAND=3, SLOW=4, PULL=5,
            DASH=6, WALL_KICK=7, CLIMB=8, SENSE=9, MARK=10;

    /** Local warning only: never broadcasts a threat ID, coordinates or direction. */
    public static void sendSense(net.minecraft.server.level.ServerPlayer owner) {
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> owner),new FxPacket(owner.getId(), SENSE, 0));
    }

    public static void send(Entity actor, int kind, int data) {
        ModPackets.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> actor),
                new FxPacket(actor.getId(), kind, data));
    }

    static void encode(FxPacket fx, FriendlyByteBuf buf) {
        buf.writeVarInt(fx.id);
        buf.writeByte(fx.kind);
        buf.writeVarInt(fx.data);
    }

    static FxPacket decode(FriendlyByteBuf buf) {
        return new FxPacket(buf.readVarInt(), buf.readUnsignedByte(), buf.readVarInt());
    }

    static void handle(FxPacket fx, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientDomainHandler.play(fx));
        ctx.get().setPacketHandled(true);
    }
}
