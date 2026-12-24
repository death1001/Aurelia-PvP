package pvp.captainamerica.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.captainamerica.CaptainAmericaMod;

/** 客户端 <-> 服务端网络包：变身状态同步 + 振金盾牌 Z/X/C 技能请求 + 技能 VFX 同步。 */
public final class ModPackets {
    private static final String PROTOCOL = "3";
    public static SimpleChannel CHANNEL;

    private ModPackets() {}

    public static void init() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(CaptainAmericaMod.MODID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

        int id = 0;
        CHANNEL.messageBuilder(AbilityStatePacket.class, id++)
                .encoder(AbilityStatePacket::encode)
                .decoder(AbilityStatePacket::decode)
                .consumerMainThread(AbilityStatePacket::handle).add();
        CHANNEL.messageBuilder(ShieldSkillPacket.class, id++)
                .encoder(ShieldSkillPacket::encode)
                .decoder(ShieldSkillPacket::decode)
                .consumerMainThread(ShieldSkillPacket::handle).add();
        CHANNEL.messageBuilder(ShieldCooldownPacket.class, id++)
                .encoder(ShieldCooldownPacket::encode)
                .decoder(ShieldCooldownPacket::decode)
                .consumerMainThread(ShieldCooldownPacket::handle).add();
        CHANNEL.messageBuilder(CapVfxPacket.class, id++)
                .encoder(CapVfxPacket::encode)
                .decoder(CapVfxPacket::decode)
                .consumerMainThread(CapVfxPacket::handle).add();
    }
}
