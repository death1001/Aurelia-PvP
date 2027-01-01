package pvp.joker.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.joker.JokerMod;

/** 客户端 <-> 服务端网络包注册。 */
public final class ModPackets {
    private static final String PROTOCOL = "3";
    public static SimpleChannel CHANNEL;

    private ModPackets() {}

    public static void init() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(JokerMod.MODID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

        int id = 0;
        CHANNEL.messageBuilder(ShowCue.class,id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShowCue::encode).decoder(ShowCue::decode)
                .consumerMainThread(ShowCue::handle).add();
        CHANNEL.messageBuilder(SwingPacket.class, id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
                .encoder(SwingPacket::encode)
                .decoder(SwingPacket::decode)
                .consumerMainThread(SwingPacket::handle).add();
        CHANNEL.messageBuilder(SuperJumpPacket.class, id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
                .encoder(SuperJumpPacket::encode)
                .decoder(SuperJumpPacket::decode)
                .consumerMainThread(SuperJumpPacket::handle).add();
        CHANNEL.messageBuilder(EmotePacket.class, id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
                .encoder(EmotePacket::encode)
                .decoder(EmotePacket::decode)
                .consumerMainThread(EmotePacket::handle).add();
        CHANNEL.messageBuilder(AbilityPacket.class, id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
                .encoder(AbilityPacket::encode)
                .decoder(AbilityPacket::decode)
                .consumerMainThread(AbilityPacket::handle).add();
        CHANNEL.messageBuilder(CooldownPacket.class, id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CooldownPacket::encode)
                .decoder(CooldownPacket::decode)
                .consumerMainThread(CooldownPacket::handle).add();
        CHANNEL.messageBuilder(AbilityStatePacket.class, id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AbilityStatePacket::encode)
                .decoder(AbilityStatePacket::decode)
                .consumerMainThread(AbilityStatePacket::handle).add();
        CHANNEL.messageBuilder(DomainSyncPacket.class, id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DomainSyncPacket::encode)
                .decoder(DomainSyncPacket::decode)
                .consumerMainThread(DomainSyncPacket::handle).add();
    }
}
