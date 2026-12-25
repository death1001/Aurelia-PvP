package pvp.hulk.network;

import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.hulk.HulkMod;

import java.util.Optional;

public final class ModPackets {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            HulkMod.rl("main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals);

    private static int nextId = 0;

    private ModPackets() {}

    public static void init() {
        CHANNEL.registerMessage(nextId++, HulkStatePacket.class,
                HulkStatePacket::encode, HulkStatePacket::decode, HulkStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, HulkActionSyncPacket.class,
                HulkActionSyncPacket::encode, HulkActionSyncPacket::decode, HulkActionSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HulkVfxPacket.class,
                HulkVfxPacket::encode, HulkVfxPacket::decode, HulkVfxPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
