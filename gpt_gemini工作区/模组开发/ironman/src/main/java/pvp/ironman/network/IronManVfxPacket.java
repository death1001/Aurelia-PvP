package pvp.ironman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import pvp.ironman.client.IronManVfxClient;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 服务端 -> 客户端轻量视觉特效指令包（96 格广播，替代服务端 tick 级红石粉发包）。
 */
public final class IronManVfxPacket {
    public static final byte TRANSFORM_ON = 0;
    public static final byte TRANSFORM_OFF = 1;
    public static final byte JETPACK_STATE = 2;   // param: 0=停, 1=悬停/缓降, 2=上升; b.y>0.5 触发起飞爆发环
    public static final byte PALM_SHOT = 3;       // a=出膛点, b=方向, param: 0=重炮, 1=火力全开速射
    public static final byte LASER_HIT = 4;       // a=命中点, param=强度
    public static final byte SPIN_START = 5;      // entityId>=0 跟随施法者，否则固定在 a; b.x=半径, b.y=持续tick
    public static final byte SPIN_STOP = 6;       // 提前中止该 owner 的旋转激光
    public static final byte MISSILE_SALVO = 7;   // a=发射基点, b=视线方向
    public static final byte MISSILE_IMPACT = 8;  // a=爆炸点
    public static final byte CLEAR_OWNER = 9;     // 清理该 owner 的所有持续特效

    public static final UUID EMPTY_UUID = new UUID(0L, 0L);

    public final UUID owner;
    public final int entityId;
    public final byte type;
    public final Vec3 a;
    public final Vec3 b;
    public final float param;

    public IronManVfxPacket(UUID owner, int entityId, byte type, Vec3 a, Vec3 b, float param) {
        this.owner = owner == null ? EMPTY_UUID : owner;
        this.entityId = entityId;
        this.type = type;
        this.a = a == null ? Vec3.ZERO : a;
        this.b = b == null ? Vec3.ZERO : b;
        this.param = param;
    }

    public static void encode(IronManVfxPacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.owner);
        buf.writeVarInt(msg.entityId);
        buf.writeByte(msg.type);
        buf.writeDouble(msg.a.x);
        buf.writeDouble(msg.a.y);
        buf.writeDouble(msg.a.z);
        buf.writeDouble(msg.b.x);
        buf.writeDouble(msg.b.y);
        buf.writeDouble(msg.b.z);
        buf.writeFloat(msg.param);
    }

    public static IronManVfxPacket decode(FriendlyByteBuf buf) {
        UUID owner = buf.readUUID();
        int entityId = buf.readVarInt();
        byte type = buf.readByte();
        Vec3 a = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        Vec3 b = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        float param = buf.readFloat();
        return new IronManVfxPacket(owner, entityId, type, a, b, param);
    }

    public static void handle(IronManVfxPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> IronManVfxClient.receive(msg)));
        ctx.get().setPacketHandled(true);
    }

    public static void sendNear(ServerLevel sl, Vec3 at, IronManVfxPacket pkt) {
        if (ModPackets.CHANNEL == null) return;
        ModPackets.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        at.x, at.y, at.z, 96.0D, sl.dimension())),
                pkt);
    }

    public static void sendAll(IronManVfxPacket pkt) {
        if (ModPackets.CHANNEL == null) return;
        ModPackets.CHANNEL.send(PacketDistributor.ALL.noArg(), pkt);
    }
}
