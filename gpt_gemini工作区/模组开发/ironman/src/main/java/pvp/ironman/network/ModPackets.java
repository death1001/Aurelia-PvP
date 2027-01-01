package pvp.ironman.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.ironman.IronManMod;

/** 客户端 <-> 服务端网络包注册：双击跳跃飞行请求 + 变身状态同步 + 技能 VFX 同步。 */
public final class ModPackets {
    private static final String PROTOCOL = "7";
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
        CHANNEL.messageBuilder(PalmLaserPacket.class, id++)
                .encoder(PalmLaserPacket::encode)
                .decoder(PalmLaserPacket::decode)
                .consumerMainThread(PalmLaserPacket::handle).add();
        CHANNEL.messageBuilder(FlightControlPacket.class, id++)
                .encoder(FlightControlPacket::encode)
                .decoder(FlightControlPacket::decode)
                .consumerMainThread(FlightControlPacket::handle).add();
        CHANNEL.messageBuilder(IronManVfxPacket.class, id++)
                .encoder(IronManVfxPacket::encode)
                .decoder(IronManVfxPacket::decode)
                .consumerMainThread(IronManVfxPacket::handle).add();
        CHANNEL.messageBuilder(ReactorPacket.class,id++,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
              .encoder(ReactorPacket::encode).decoder(ReactorPacket::decode).consumerMainThread(ReactorPacket::handle).add();
    }
}
