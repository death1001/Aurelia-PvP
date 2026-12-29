package pvp.thanos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.thanos.ability.ThanosAbilities;

import java.util.function.Supplier;

/** 客户端 -> 服务端触发第二排专属技能：0=Z 现实宝石 / 1=X 六宝石射线 / 2=C 打响指。 */
public record ThanosCastExtraPacket(int slot) {
    public static final int SLOT_REALITY = 0;
    public static final int SLOT_BEAM    = 1;
    public static final int SLOT_SNAP    = 2;

    public static void encode(ThanosCastExtraPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.slot);
    }

    public static ThanosCastExtraPacket decode(FriendlyByteBuf buf) {
        return new ThanosCastExtraPacket(buf.readVarInt());
    }

    public static void handle(ThanosCastExtraPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer sp = ctx.get().getSender();
            if (sp != null && msg.slot >= SLOT_REALITY && msg.slot <= SLOT_SNAP && !pvp.thanos.ability.WeaponSkillRoute.owns(sp)) {
                ThanosAbilities.castExtraSlot(sp, msg.slot);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
