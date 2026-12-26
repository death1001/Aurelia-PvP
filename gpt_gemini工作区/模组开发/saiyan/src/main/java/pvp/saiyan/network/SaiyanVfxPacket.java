package pvp.saiyan.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import pvp.saiyan.client.SaiyanVfxRenderer;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 轻量视觉演出提示包：客户端按本地时间轴与 LOD 渲染光束、爆发、瞬移闪光与冲击波，不每帧同步粒子坐标。
 */
public final class SaiyanVfxPacket {
    public static final int VFX_BEAM          = 1; // 龟派/超龟/10x/100x 能量光束
    public static final int VFX_TELEPORT      = 2; // 瞬间移动起落点白色星芒
    public static final int VFX_RADIAL_BURST  = 3; // 径向爆发黄色半圆能量波 + 闪电
    public static final int VFX_IMPACT_BURST  = 4; // 气弹/大爆炸/元气弹爆炸冲击波
    public static final int VFX_ASCEND_BURST  = 5; // 变身/进阶光柱爆发
    public static final int VFX_AZURE_BOLT    = 6; // 连续最终闪光单道电蓝光柱
    public static final int VFX_GRAVITY_PULL  = 7; // 龙拳蓄力/元气弹引力汇聚环

    public final int vfxType;
    public final UUID casterId;
    public final double x, y, z;
    public final double dx, dy, dz; // 方向或终点
    public final float radius;
    public final float length;
    public final int durationTicks;
    public final int primaryColor;
    public final int secondaryColor;

    public SaiyanVfxPacket(int vfxType, UUID casterId, double x, double y, double z,
                           double dx, double dy, double dz, float radius, float length,
                           int durationTicks, int primaryColor, int secondaryColor) {
        this.vfxType = vfxType;
        this.casterId = casterId;
        this.x = x; this.y = y; this.z = z;
        this.dx = dx; this.dy = dy; this.dz = dz;
        this.radius = radius;
        this.length = length;
        this.durationTicks = durationTicks;
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor;
    }

    public static void sendToNearby(ServerLevel level, Vec3 origin, SaiyanVfxPacket pkt) {
        ModPackets.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        origin.x, origin.y, origin.z, 96.0D, level.dimension())),
                pkt);
    }

    public static void encode(SaiyanVfxPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.vfxType);
        buf.writeBoolean(pkt.casterId != null);
        if (pkt.casterId != null) buf.writeUUID(pkt.casterId);
        buf.writeDouble(pkt.x); buf.writeDouble(pkt.y); buf.writeDouble(pkt.z);
        buf.writeDouble(pkt.dx); buf.writeDouble(pkt.dy); buf.writeDouble(pkt.dz);
        buf.writeFloat(pkt.radius);
        buf.writeFloat(pkt.length);
        buf.writeVarInt(pkt.durationTicks);
        buf.writeInt(pkt.primaryColor);
        buf.writeInt(pkt.secondaryColor);
    }

    public static SaiyanVfxPacket decode(FriendlyByteBuf buf) {
        int type = buf.readVarInt();
        UUID cid = buf.readBoolean() ? buf.readUUID() : null;
        double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
        double dx = buf.readDouble(), dy = buf.readDouble(), dz = buf.readDouble();
        float r = buf.readFloat(), l = buf.readFloat();
        int dur = buf.readVarInt();
        int c1 = buf.readInt(), c2 = buf.readInt();
        return new SaiyanVfxPacket(type, cid, x, y, z, dx, dy, dz, r, l, dur, c1, c2);
    }

    public static void handle(SaiyanVfxPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SaiyanVfxRenderer.addCue(pkt)));
        ctx.get().setPacketHandled(true);
    }
}
