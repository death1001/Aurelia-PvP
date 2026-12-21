package pvp.infinitygauntlet;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.infinitygauntlet.client.ClientFx;

/** 无限手套服务端 -> 客户端单包粒子触发通道，替代逐点 sendParticles。 */
public final class FxNet {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
            Gauntlet.id("fx"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public static final byte SNAP = 0;
    public static final byte POWER = 1;
    public static final byte HIT = 2;
    public static final byte GATE = 3;
    public static final byte TRANSIT = 4;
    public static final byte BLOCK = 5;
    public static final byte BIND = 6;
    public static final byte WARD = 7;
    public static final byte RESCUE = 8;
    public static final byte CLOCK = 9;
    public static final byte RECALL = 10;
    public static final byte MIND = 11;

    public record Packet(byte kind, float x1, float y1, float z1,
                         float x2, float y2, float z2,
                         float p1, float p2, int i1, boolean flag) {
        static void encode(Packet m, FriendlyByteBuf b) {
            b.writeByte(m.kind);
            b.writeFloat(m.x1); b.writeFloat(m.y1); b.writeFloat(m.z1);
            b.writeFloat(m.x2); b.writeFloat(m.y2); b.writeFloat(m.z2);
            b.writeFloat(m.p1); b.writeFloat(m.p2);
            b.writeVarInt(m.i1);
            b.writeBoolean(m.flag);
        }

        static Packet decode(FriendlyByteBuf b) {
            return new Packet(
                    b.readByte(),
                    b.readFloat(), b.readFloat(), b.readFloat(),
                    b.readFloat(), b.readFloat(), b.readFloat(),
                    b.readFloat(), b.readFloat(),
                    b.readVarInt(),
                    b.readBoolean()
            );
        }
    }

    static void register() {
        NET.registerMessage(0, Packet.class, Packet::encode, Packet::decode, (m, sup) -> {
            var ctx = sup.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFx.play(m)));
            ctx.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void near(ServerLevel w, Vec3 at, Packet pkt) {
        NET.send(PacketDistributor.NEAR.with(() ->
                new PacketDistributor.TargetPoint(at.x, at.y, at.z, 96.0, w.dimension())), pkt);
    }

    static void to(ServerPlayer viewer, Packet pkt) {
        if (viewer != null && viewer.connection != null) {
            NET.send(PacketDistributor.PLAYER.with(() -> viewer), pkt);
        }
    }

    private FxNet() {}
}
