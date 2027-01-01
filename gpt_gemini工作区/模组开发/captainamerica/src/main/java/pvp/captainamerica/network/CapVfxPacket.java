package pvp.captainamerica.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import pvp.captainamerica.client.CapVfxClient;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 美国队长服务端 -> 客户端轻量视觉特效指令包（96 格广播）。
 */
public final class CapVfxPacket {
    public static final byte TRANSFORM_ON = 0;
    public static final byte TRANSFORM_OFF = 1;
    public static final byte RUSH = 2;            // a=起点, b=终点
    public static final byte PARRY_START = 3;     // entityId=玩家, param=持续tick(24)
    public static final byte PARRY_END = 4;       // 结束持续防反光盾
    public static final byte PARRY_COUNTER = 5;   // a=玩家位置, b=攻击者位置
    public static final byte RALLY = 6;           // a=中心, param=半径(9)
    public static final byte RALLY_BUFF = 7;      // entityId=受增益友方, a=位置
    public static final byte WALL_START = 8;      // a=中心, b.x=半径(6), b.y=持续tick(40)
    public static final byte WALL_STOP = 9;       // 提前清除壁垒护盾
    public static final byte WALL_BLOCK = 10;     // a=受击点, b=壁垒中心
    public static final byte SHIELD_HIT = 11;     // a=命中点, b=上一跳点(链式弹跳), param: 1=弹跳, 0=普通命中
    public static final byte SHIELD_CATCH = 12;   // entityId=接盾玩家, a=位置
    public static final byte CLEAR_OWNER = 13;    // 清理该玩家全部持续特效

    public static final byte RESONANCE=14, OVERLOAD=15;
    public static final UUID EMPTY_UUID = new UUID(0L, 0L);

    public final UUID owner;
    public final int entityId;
    public final byte type;
    public final Vec3 a;
    public final Vec3 b;
    public final float param;

    public CapVfxPacket(UUID owner, int entityId, byte type, Vec3 a, Vec3 b, float param) {
        this.owner = owner == null ? EMPTY_UUID : owner;
        this.entityId = entityId;
        this.type = type;
        this.a = a == null ? Vec3.ZERO : a;
        this.b = b == null ? Vec3.ZERO : b;
        this.param = param;
    }

    public static void encode(CapVfxPacket msg, FriendlyByteBuf buf) {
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

    public static CapVfxPacket decode(FriendlyByteBuf buf) {
        UUID owner = buf.readUUID();
        int entityId = buf.readVarInt();
        byte type = buf.readByte();
        Vec3 a = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        Vec3 b = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        float param = buf.readFloat();
        return new CapVfxPacket(owner, entityId, type, a, b, param);
    }

    public static void handle(CapVfxPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> CapVfxClient.receive(msg)));
        ctx.get().setPacketHandled(true);
    }

    public static void sendNear(ServerLevel sl, Vec3 at, CapVfxPacket pkt) {
        if (ModPackets.CHANNEL == null) return;
        ModPackets.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        at.x, at.y, at.z, 96.0D, sl.dimension())),
                pkt);
    }
}
