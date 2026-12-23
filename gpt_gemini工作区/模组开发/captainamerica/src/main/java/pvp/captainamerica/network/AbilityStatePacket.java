package pvp.captainamerica.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.DistExecutor;
import pvp.captainamerica.client.ClientAbilityState;

import java.util.UUID;
import java.util.function.Supplier;

/** 服务端 -> 客户端：同步某玩家是否处于钢铁侠变身状态（供客户端按键/HUD 判断）。 */
public class AbilityStatePacket {
    private final UUID playerId;
    private final boolean transformed;

    public AbilityStatePacket(UUID playerId, boolean transformed) {
        this.playerId = playerId;
        this.transformed = transformed;
    }

    public static void encode(AbilityStatePacket pkt, FriendlyByteBuf buf) {
        buf.writeUUID(pkt.playerId);
        buf.writeBoolean(pkt.transformed);
    }

    public static AbilityStatePacket decode(FriendlyByteBuf buf) {
        return new AbilityStatePacket(buf.readUUID(), buf.readBoolean());
    }

    public static void handle(AbilityStatePacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        // 客户端类 ClientAbilityState 引用了 Minecraft.getInstance()，专用服上直接调用会
        // 触发 NoClassDefFoundError。用 DistExecutor 隔离，只有物理客户端才执行。
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientAbilityState.set(pkt.playerId, pkt.transformed)));
        c.setPacketHandled(true);
    }
}
