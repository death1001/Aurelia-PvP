package pvp.thanos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.thanos.ability.ThanosAbilities;

import java.util.function.Supplier;

/** 客户端 -> 服务端请求解除灭霸变身（G 键，触发 1 秒还原过渡）。 */
public record ThanosUntransformPacket() {
    public static void encode(ThanosUntransformPacket p, FriendlyByteBuf buf) {}

    public static ThanosUntransformPacket decode(FriendlyByteBuf buf) {
        return new ThanosUntransformPacket();
    }

    public static void handle(ThanosUntransformPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer sp = ctx.get().getSender();
            if (sp != null) {
                ThanosAbilities.requestUntransform(sp);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
