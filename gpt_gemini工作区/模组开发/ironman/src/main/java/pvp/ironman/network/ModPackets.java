package pvp.ironman.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.ironman.IronManMod;

/** 客户端 <-> 服务端网络包注册。 */
public final class ModPackets {
    private static final String PROTOCOL = "2";
    public static SimpleChannel CHANNEL;

    private ModPackets() {}

    public static void init() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(IronManMod.MODID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

        int id = 0;
        CHANNEL.messageBuilder(ShowCue.class,id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShowCue::encode).decoder(ShowCue::decode)
                .consumerMainThread(ShowCue::handle).add();
        CHANNEL.messageBuilder(SwingPacket.class, id++)
                .encoder(SwingPacket::encode)
                .decoder(SwingPacket::decode)
                .consumerMainThread(SwingPacket::handle).add();
        CHANNEL.messageBuilder(SuperJumpPacket.class, id++)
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
