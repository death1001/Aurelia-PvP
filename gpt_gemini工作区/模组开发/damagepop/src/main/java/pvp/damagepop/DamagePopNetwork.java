package pvp.damagepop;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class DamagePopNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(DamagePopMod.MOD_ID, "main"),
        () -> PROTOCOL,
        PROTOCOL::equals,
        PROTOCOL::equals
    );

    public record S2CPopupPacket(
        int targetEntityId,
        double x,
        double y,
        double z,
        float amount,
        byte kindOrdinal,
        boolean critical,
        boolean selfFeedback
    ) {
        public static void encode(S2CPopupPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.targetEntityId);
            buf.writeDouble(msg.x);
            buf.writeDouble(msg.y);
            buf.writeDouble(msg.z);
            buf.writeFloat(msg.amount);
            buf.writeByte(msg.kindOrdinal);
            byte flags = (byte) ((msg.critical ? 1 : 0) | (msg.selfFeedback ? 2 : 0));
            buf.writeByte(flags);
        }

        public static S2CPopupPacket decode(FriendlyByteBuf buf) {
            int entityId = buf.readVarInt();
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            float amount = buf.readFloat();
            byte kind = buf.readByte();
            byte flags = buf.readByte();
            return new S2CPopupPacket(
                entityId,
                x,
                y,
                z,
                amount,
                kind,
                (flags & 1) != 0,
                (flags & 2) != 0
            );
        }

        public DamageKind kind() {
            return DamageKind.byOrdinal(kindOrdinal);
        }
    }

    private DamagePopNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(S2CPopupPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CPopupPacket::encode)
            .decoder(S2CPopupPacket::decode)
            .consumerMainThread((msg, ctx) ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DamagePopClient.handlePopup(msg)))
            .add();
    }

    public static void sendToPlayer(ServerPlayer player, S2CPopupPacket packet) {
        if (player == null || player.hasDisconnected()) {
            return;
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
