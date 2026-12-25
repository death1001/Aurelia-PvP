package pvp.hulk.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import pvp.hulk.client.HulkVfxClient;

import java.util.function.Supplier;

/** S2C：浩克技能特效与镜头震动同步包（超级跳跃起跳/落地冲击波、狂暴重击、怒吼声波锥）。 */
public record HulkVfxPacket(int type, double x, double y, double z, float radius, float dirX, float dirY, float dirZ) {
    public static final int TYPE_SUPER_JUMP = 1;
    public static final int TYPE_LAND_SLAM  = 2;
    public static final int TYPE_SMASH      = 3;
    public static final int TYPE_ROAR       = 4;
    public static final int TYPE_TRANSFORM  = 5;

    public static void sendToTracking(ServerLevel level, Vec3 pos, int type, float radius, Vec3 dir) {
        Vec3 d = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        HulkVfxPacket pkt = new HulkVfxPacket(type, pos.x, pos.y, pos.z, radius, (float) d.x, (float) d.y, (float) d.z);
        ModPackets.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        pos.x, pos.y, pos.z, 64.0D, level.dimension())),
                pkt);
    }

    public static void encode(HulkVfxPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.type);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeFloat(msg.radius);
        buf.writeFloat(msg.dirX);
        buf.writeFloat(msg.dirY);
        buf.writeFloat(msg.dirZ);
    }

    public static HulkVfxPacket decode(FriendlyByteBuf buf) {
        return new HulkVfxPacket(
                buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public static void handle(HulkVfxPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HulkVfxClient.receive(msg)));
        ctx.get().setPacketHandled(true);
    }
}
