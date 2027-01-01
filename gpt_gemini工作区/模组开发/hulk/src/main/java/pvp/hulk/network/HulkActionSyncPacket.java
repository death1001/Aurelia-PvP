package pvp.hulk.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.hulk.ability.HulkAbilities;

import java.util.function.Supplier;

/**
 * C2S：客户端在变身浩克左键空挥/基础攻击时通知服务端广播 attack 动画，确保自己和他人都能看到完整出拳动作。
 */
public record HulkActionSyncPacket(int action) {
    public static final int DIVE=10, HOLD=11, RELEASE=12, CANCEL=13;
    public static void encode(HulkActionSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.action);
    }

    public static HulkActionSyncPacket decode(FriendlyByteBuf buf) {
        return new HulkActionSyncPacket(buf.readVarInt());
    }

    public static void handle(HulkActionSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sp = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (sp != null && HulkAbilities.isTransformed(sp)
                    && msg.action == HulkStatePacket.ACTION_ATTACK) {
                HulkAbilities.triggerAttackAnim(sp);
            } else if (sp!=null && HulkAbilities.isTransformed(sp)) {
                pvp.hulk.ability.GammaCombat.input(sp,msg.action);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
