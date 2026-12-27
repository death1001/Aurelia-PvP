package pvp.saiyan.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.saiyan.ability.SaiyanManager;

import java.util.function.Supplier;

/**
 * 客户端向服务端发出的意图请求包（服务端全权校验形态、冷却、状态与合法性，绝不信任客户端伤害或形态）。
 */
public final class SaiyanActionRequestPacket {
    public static final int TYPE_CAST_EXTRA_SLOT = 1; // arg: 3=Z, 4=X, 5=C
    public static final int TYPE_TOGGLE_MORPHER  = 2; // Ctrl+右键切换变身器模式
    public static final int TYPE_DOUBLE_JUMP_FLY = 3; // 双击空格触发限时飞行
    public static final int TYPE_JUMP_HOLD       = 4; // arg: 1=按住空格上升, 0=松开
    public static final int TYPE_BARRAGE_HOLD    = 5; // arg: 1=按住连射键, 0=松开
    public static final int TYPE_COMBO_SWING     = 6; // 左键普攻三连（普通与 Epic Fight 共用）

    public final int type;
    public final int arg;

    public SaiyanActionRequestPacket(int type, int arg) {
        this.type = type;
        this.arg = arg;
    }

    public static void encode(SaiyanActionRequestPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.type);
        buf.writeVarInt(pkt.arg);
    }

    public static SaiyanActionRequestPacket decode(FriendlyByteBuf buf) {
        return new SaiyanActionRequestPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(SaiyanActionRequestPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sp = ctx.get().getSender();
        if (sp != null) {
            ctx.get().enqueueWork(() -> SaiyanManager.handleClientRequest(sp, pkt.type, pkt.arg));
        }
        ctx.get().setPacketHandled(true);
    }
}
