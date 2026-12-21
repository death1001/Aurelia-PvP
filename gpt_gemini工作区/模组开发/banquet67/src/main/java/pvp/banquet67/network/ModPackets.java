package pvp.banquet67.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.banquet67.Banquet67Mod;

public final class ModPackets {
    private static final String PROTOCOL = "5";
    public static SimpleChannel CHANNEL;

    private ModPackets() {}

    public static void init() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(Banquet67Mod.MODID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

        int id = 0;
        CHANNEL.messageBuilder(DomainSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DomainSyncPacket::encode)
                .decoder(DomainSyncPacket::decode)
                .consumerMainThread(DomainSyncPacket::handle)
                .add();
        CHANNEL.messageBuilder(DomainCuePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DomainCuePacket::encode)
                .decoder(DomainCuePacket::decode)
                .consumerMainThread(DomainCuePacket::handle)
                .add();
    }
}
