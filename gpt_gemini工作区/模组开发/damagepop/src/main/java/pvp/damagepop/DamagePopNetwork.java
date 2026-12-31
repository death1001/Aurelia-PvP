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
    private static final String PROTOCOL = "4";
    private static final int MAX_SOURCE_LEN = 48;
    private static final int MAX_TARGET_LEN = 40;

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
        boolean selfFeedback,
        boolean dealtByViewer,
        String sourceName,
        String targetName,
        String sourceKey
    ) {
        // Existing world-only and literal-name producers need no translation key.
        public S2CPopupPacket(int entity,double x,double y,double z,float amount,byte kind,boolean critical,
                boolean self,boolean dealt,String source,String target){
            this(entity,x,y,z,amount,kind,critical,self,dealt,source,target,"");
        }
        public static S2CPopupPacket worldOnly(
            int targetEntityId,
            double x,
            double y,
            double z,
            float amount,
            byte kindOrdinal,
            boolean critical,
            boolean selfFeedback
        ) {
            return new S2CPopupPacket(
                targetEntityId, x, y, z, amount, kindOrdinal, critical, selfFeedback, false, "", ""
            );
        }

        public static void encode(S2CPopupPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.targetEntityId);
            buf.writeDouble(msg.x);
            buf.writeDouble(msg.y);
            buf.writeDouble(msg.z);
            buf.writeFloat(msg.amount);
            buf.writeByte(msg.kindOrdinal);
            byte flags = (byte) ((msg.critical ? 1 : 0)
                | (msg.selfFeedback ? 2 : 0)
                | (msg.dealtByViewer ? 4 : 0));
            buf.writeByte(flags);
            if (msg.dealtByViewer) {
                buf.writeUtf(msg.sourceName == null ? "" : msg.sourceName, MAX_SOURCE_LEN);
                buf.writeUtf(msg.targetName == null ? "" : msg.targetName, MAX_TARGET_LEN);
                buf.writeUtf(msg.sourceKey == null ? "" : msg.sourceKey, 160);
            }
        }

        public static S2CPopupPacket decode(FriendlyByteBuf buf) {
            int entityId = buf.readVarInt();
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            float amount = buf.readFloat();
            byte kind = buf.readByte();
            byte flags = buf.readByte();
            boolean critical = (flags & 1) != 0;
            boolean selfFeedback = (flags & 2) != 0;
            boolean dealtByViewer = (flags & 4) != 0;
            String sourceName = dealtByViewer ? buf.readUtf(MAX_SOURCE_LEN) : "";
            String targetName = dealtByViewer ? buf.readUtf(MAX_TARGET_LEN) : "";
            String sourceKey = dealtByViewer ? buf.readUtf(160) : "";
            return new S2CPopupPacket(
                entityId,
                x,
                y,
                z,
                amount,
                kind,
                critical,
                selfFeedback,
                dealtByViewer,
                sourceName,
                targetName,
                sourceKey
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

