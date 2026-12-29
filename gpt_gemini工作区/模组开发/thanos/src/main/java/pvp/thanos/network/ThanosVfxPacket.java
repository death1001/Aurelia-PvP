package pvp.thanos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import pvp.thanos.client.ThanosVfxClient;

import java.util.function.Supplier;

/**
 * 服务端 -> 客户端广播灭霸技能视觉特效（含六宝石汇聚主射线、Effekseer 1.70e 触发与粒子/震屏）。
 */
public record ThanosVfxPacket(
        int type,
        double x, double y, double z,
        double x2, double y2, double z2,
        float scale,
        int durationTicks,
        int casterId, boolean flag
) {
    public static final int TYPE_TRANSFORM     = 1;
    public static final int TYPE_POWER_IMPACT  = 2;
    public static final int TYPE_BLINK_OUT     = 3;
    public static final int TYPE_BLINK_IN      = 4;
    public static final int TYPE_TIME_DODGE    = 5;
    public static final int TYPE_REALITY_CLONE = 6;
    public static final int TYPE_SIX_BEAM      = 7;
    public static final int TYPE_SNAP_BURST    = 8;

    public static void encode(ThanosVfxPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.type);
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
        buf.writeDouble(p.x2);
        buf.writeDouble(p.y2);
        buf.writeDouble(p.z2);
        buf.writeFloat(p.scale);
        buf.writeVarInt(p.durationTicks);
        if (p.type >= PLAYER_FX_BASE) buf.writeVarInt(p.casterId);
        buf.writeBoolean(p.flag);
    }

    public static ThanosVfxPacket decode(FriendlyByteBuf buf) {
        int type = buf.readVarInt();
        return new ThanosVfxPacket(
                type,
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(),
                buf.readVarInt(),
                type >= PLAYER_FX_BASE ? buf.readVarInt() : -1, buf.readBoolean());
    }

    public static void handle(ThanosVfxPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ThanosVfxClient.receive(msg)));
        ctx.get().setPacketHandled(true);
    }

    // Dedicated player timeline. Legacy 1..8 continue to render NPCs unchanged.
    public static final int PLAYER_FX_BASE = 16;
    public static void player(net.minecraft.server.level.ServerPlayer caster, int kind, Vec3 start, Vec3 end, int ticks) {
        if (kind < 0 || kind > 11) throw new IllegalArgumentException("player gem effect " + kind);
        Vec3 mid = start.add(end).scale(0.5);
        ThanosVfxPacket pkt = new ThanosVfxPacket(PLAYER_FX_BASE + kind, start.x, start.y, start.z,
                end.x, end.y, end.z, 1F, Math.max(1, Math.min(ticks, 100)), caster.getId(), false);
        ModPackets.CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                mid.x, mid.y, mid.z, 80D, caster.level().dimension())), pkt);
    }

    public static void sendToTracking(ServerLevel level, Vec3 pos, int type, float scale, Vec3 dir) {
        Vec3 d = dir != null ? dir : new Vec3(0, 0, 1);
        ThanosVfxPacket pkt = new ThanosVfxPacket(type, pos.x, pos.y, pos.z, d.x, d.y, d.z, scale, 0, -1, false);
        ModPackets.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        pos.x, pos.y, pos.z, 72.0D, level.dimension())),
                pkt);
    }

    public static void sendBeamToTracking(ServerLevel level, Vec3 start, Vec3 end, boolean hitBlock, int durationTicks) {
        ThanosVfxPacket pkt = new ThanosVfxPacket(
                TYPE_SIX_BEAM, start.x, start.y, start.z, end.x, end.y, end.z, 1.0F, durationTicks, -1, hitBlock);
        Vec3 mid = start.add(end).scale(0.5D);
        ModPackets.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        mid.x, mid.y, mid.z, 72.0D, level.dimension())),
                pkt);
    }
}
