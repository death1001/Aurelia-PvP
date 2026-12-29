package pvp.spiderman.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.spiderman.SpidermanMod;

/** 客户端 <-> 服务端网络包注册。 */
public final class ModPackets {
    private static final String PROTOCOL = "3";
    public static SimpleChannel CHANNEL;

    private ModPackets() {}

    public static void init() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(SpidermanMod.MODID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

        int id = 0;
        CHANNEL.messageBuilder(FxPacket.class, id++, net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FxPacket::encode)
                .decoder(FxPacket::decode)
                .consumerMainThread(FxPacket::handle).add();
        CHANNEL.messageBuilder(SuperJumpPacket.class, id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
                .encoder(SuperJumpPacket::encode)
                .decoder(SuperJumpPacket::decode)
                .consumerMainThread(SuperJumpPacket::handle).add();
        CHANNEL.messageBuilder(EmotePacket.class, id++)
                .encoder(EmotePacket::encode)
                .decoder(EmotePacket::decode)
                .consumerMainThread(EmotePacket::handle).add();
        CHANNEL.messageBuilder(AbilityPacket.class, id++)
                .encoder(AbilityPacket::encode)
                .decoder(AbilityPacket::decode)
                .consumerMainThread(AbilityPacket::handle).add();
        CHANNEL.messageBuilder(CooldownPacket.class, id++)
                .encoder(CooldownPacket::encode)
                .decoder(CooldownPacket::decode)
                .consumerMainThread(CooldownPacket::handle).add();
        CHANNEL.messageBuilder(AbilityStatePacket.class, id++)
                .encoder(AbilityStatePacket::encode)
                .decoder(AbilityStatePacket::decode)
                .consumerMainThread(AbilityStatePacket::handle).add();
        CHANNEL.messageBuilder(DomainSyncPacket.class, id++)
                .encoder(DomainSyncPacket::encode)
                .decoder(DomainSyncPacket::decode)
                .consumerMainThread(DomainSyncPacket::handle).add();
    }
}
