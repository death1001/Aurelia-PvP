package pvp.spiderman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.spiderman.ability.SkillActions;

import java.util.function.Supplier;

/** 客户端技能键（slow / pull / domain）→ 服务端执行。 */
public final class AbilityPacket {
    private final String action;

    public AbilityPacket(String action) { this.action = action; }

    public static void encode(AbilityPacket pkt, FriendlyByteBuf buf) {
        buf.writeUtf(pkt.action, 16);
    }

    public static AbilityPacket decode(FriendlyByteBuf buf) {
        return new AbilityPacket(buf.readUtf(16));
    }

    public static void handle(AbilityPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            // Retired packet route: transformed skills are exclusively dispatched by ClassSkillsAPI.
            // Keep wire registration for deterministic protocol IDs, but never cast through this route.
        });
        c.setPacketHandled(true);
    }
}
