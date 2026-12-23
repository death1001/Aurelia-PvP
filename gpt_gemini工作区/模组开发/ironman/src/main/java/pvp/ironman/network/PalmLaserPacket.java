package pvp.ironman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.ironman.ability.IronManAbilities;

import java.util.function.Supplier;

/**
 * 客户端空手右键 C2S 请求：Forge 1.20.1 的 RightClickEmpty 只在客户端触发，
 * 必须由客户端发包到服务端再执行 firePalmLaser，否则技能永远无法触发。
 */
public class PalmLaserPacket {
    public static void encode(PalmLaserPacket pkt, FriendlyByteBuf buf) {}
    public static PalmLaserPacket decode(FriendlyByteBuf buf) { return new PalmLaserPacket(); }

    public static void handle(PalmLaserPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            // 服务端二次校验主副手为空：防改包或切槽竞态下持武器发激光
            if (p != null && IronManAbilities.isTransformed(p)
                    && p.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()
                    && p.getItemInHand(InteractionHand.OFF_HAND).isEmpty()) {
                IronManAbilities.firePalmLaser(p);
            }
        });
        c.setPacketHandled(true);
    }
}
