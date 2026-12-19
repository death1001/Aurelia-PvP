package pvp.spiderman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import pvp.spiderman.client.ClientCooldowns;

import java.util.function.Supplier;

/** 服务端 -> 客户端：同步技能剩余冷却（tick），用于 HUD 图标倒计时。 */
public final class CooldownPacket {
    private final String action;
    private final int ticks;

    public CooldownPacket(String action, int ticks) {
        this.action = action;
        this.ticks = ticks;
    }

    public static void encode(CooldownPacket pkt, FriendlyByteBuf buf) {
        buf.writeUtf(pkt.action, 16);
        buf.writeVarInt(Math.max(0, pkt.ticks));
    }

    public static CooldownPacket decode(FriendlyByteBuf buf) {
        return new CooldownPacket(buf.readUtf(16), buf.readVarInt());
    }

    public static void handle(CooldownPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientCooldowns.set(pkt.action, pkt.ticks)));
        c.setPacketHandled(true);
    }
}
