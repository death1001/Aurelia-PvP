package pvp.captainamerica.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.captainamerica.ability.ShieldSkills;

import java.util.function.Supplier;

/** 客户端持盾按 Z/X/C：slot 1=回旋飞盾 2=壁垒护盾 3=振金弹跳。 */
public class ShieldSkillPacket {
    private final int slot;

    public ShieldSkillPacket(int slot) {
        this.slot = slot;
    }

    public static void encode(ShieldSkillPacket pkt, FriendlyByteBuf buf) {
        buf.writeByte(pkt.slot);
    }

    public static ShieldSkillPacket decode(FriendlyByteBuf buf) {
        return new ShieldSkillPacket(buf.readUnsignedByte());
    }

    public static void handle(ShieldSkillPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p != null && pkt.slot >= 1 && pkt.slot <= 3) {
                ShieldSkills.execute(p, pkt.slot);
            }
        });
        c.setPacketHandled(true);
    }
}
