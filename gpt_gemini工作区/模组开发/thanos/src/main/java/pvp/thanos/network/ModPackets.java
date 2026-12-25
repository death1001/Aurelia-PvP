package pvp.thanos.network;

import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.thanos.ThanosMod;

import java.util.Optional;

public final class ModPackets {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ThanosMod.rl("net"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals);

    private ModPackets() {}

    public static void init() {
        int id = 0;
        CHANNEL.registerMessage(id++, ThanosStatePacket.class,
                ThanosStatePacket::encode, ThanosStatePacket::decode,
                ThanosStatePacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, ThanosVfxPacket.class,
                ThanosVfxPacket::encode, ThanosVfxPacket::decode,
                ThanosVfxPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, ThanosCastExtraPacket.class,
                ThanosCastExtraPacket::encode, ThanosCastExtraPacket::decode,
                ThanosCastExtraPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, ThanosUntransformPacket.class,
                ThanosUntransformPacket::encode, ThanosUntransformPacket::decode,
                ThanosUntransformPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
}
