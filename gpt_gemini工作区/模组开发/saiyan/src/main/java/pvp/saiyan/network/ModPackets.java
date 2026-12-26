package pvp.saiyan.network;

import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.saiyan.SaiyanMod;

public final class ModPackets {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            SaiyanMod.rl("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private ModPackets() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(SaiyanStatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SaiyanStatePacket::encode)
                .decoder(SaiyanStatePacket::decode)
                .consumerMainThread(SaiyanStatePacket::handle)
                .add();
        CHANNEL.messageBuilder(SaiyanActionRequestPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SaiyanActionRequestPacket::encode)
                .decoder(SaiyanActionRequestPacket::decode)
                .consumerMainThread(SaiyanActionRequestPacket::handle)
                .add();
        CHANNEL.messageBuilder(SaiyanVfxPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SaiyanVfxPacket::encode)
                .decoder(SaiyanVfxPacket::decode)
                .consumerMainThread(SaiyanVfxPacket::handle)
                .add();
    }
}
