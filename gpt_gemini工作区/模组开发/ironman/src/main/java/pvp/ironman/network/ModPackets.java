package pvp.ironman.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.ironman.IronManMod;

/** 客户端 <-> 服务端网络包注册：双击跳跃飞行请求 + 变身状态同步。 */
public final class ModPackets {
    private static final String PROTOCOL = "3";
    public static SimpleChannel CHANNEL;

    private ModPackets() {}

    public static void init() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(IronManMod.MODID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

        int id = 0;
        CHANNEL.messageBuilder(SuperJumpPacket.class, id++)
                .encoder(SuperJumpPacket::encode)
                .decoder(SuperJumpPacket::decode)
                .consumerMainThread(SuperJumpPacket::handle).add();
        CHANNEL.messageBuilder(AbilityStatePacket.class, id++)
                .encoder(AbilityStatePacket::encode)
                .decoder(AbilityStatePacket::decode)
                .consumerMainThread(AbilityStatePacket::handle).add();
    }
}
