package pvp.banquet67.network;

import net.minecraft.network.FriendlyByteBuf;
/**
 * 同步本地玩家所处的领域视觉状态（暗角强度、折磨偏紫+抖动+67喇叭循环开关）。
 */
public record PlayerStatePacket(boolean inField, boolean torment, float edgeProximity) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(inField);
        buf.writeBoolean(torment);
        buf.writeFloat(edgeProximity);
    }

    public static PlayerStatePacket decode(FriendlyByteBuf buf) {
        return new PlayerStatePacket(buf.readBoolean(), buf.readBoolean(), buf.readFloat());
    }

    public static final PlayerStatePacket OUTSIDE = new PlayerStatePacket(false, false, 0);

    public PlayerStatePacket merge(PlayerStatePacket other) {
        return new PlayerStatePacket(inField || other.inField, torment || other.torment,
                Math.max(edgeProximity, other.edgeProximity));
    }
}
