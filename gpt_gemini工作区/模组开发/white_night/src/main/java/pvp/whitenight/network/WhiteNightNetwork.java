package pvp.whitenight.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.whitenight.WhiteNightMod;
import pvp.whitenight.client.WhiteNightClientVfx;
import pvp.whitenight.entity.VesperBladeTrajectory.Vec3d;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 白夜·圣骸骑士轻量级事件网络层：
 * - SwordCastSyncS2C：仅在悬剑施法开始、单次巡猎修正、取消与迟加入（StartTracking）时发送快照；
 * - VisualCueS2C：一次性视觉事件（圣裁银白剑气、反刃火花、归一冲击、转阶爆发），严禁逐 tick 发送骨骼包。
 */
public final class WhiteNightNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(WhiteNightMod.MOD_ID, "main"),
        () -> PROTOCOL,
        PROTOCOL::equals,
        PROTOCOL::equals
    );

    private static int nextId = 0;

    private WhiteNightNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(
            nextId++,
            SwordCastSyncS2C.class,
            SwordCastSyncS2C::encode,
            SwordCastSyncS2C::decode,
            SwordCastSyncS2C::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
            nextId++,
            VisualCueS2C.class,
            VisualCueS2C::encode,
            VisualCueS2C::decode,
            VisualCueS2C::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
    }

    public static void sendSwordCastToTracking(net.minecraft.world.entity.Entity boss, SwordCastSyncS2C pkt) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> boss), pkt);
    }

    public static void sendSwordCastToPlayer(ServerPlayer player, SwordCastSyncS2C pkt) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), pkt);
    }

    public static void sendVisualCue(ServerLevel level, int kind, Vec3 pos, Vec3 dir, float radius, boolean phase2) {
        PacketDistributor.TargetPoint tp = new PacketDistributor.TargetPoint(
            pos.x, pos.y, pos.z, 72.0, level.dimension()
        );
        CHANNEL.send(PacketDistributor.NEAR.with(() -> tp), new VisualCueS2C(
            kind,
            pos.x, pos.y, pos.z,
            (float) dir.x, (float) dir.y, (float) dir.z,
            radius,
            phase2
        ));
    }

    /**
     * 悬剑施法快照同步包：客户端根据 (clientGameTime - localStartTick) 与 actionSeq 幂等还原 6 柄飞剑轨迹。
     */
    public record SwordCastSyncS2C(
        int entityId,
        UUID castId,
        int sequenceId,
        int skillId,
        int elapsedAtSend,
        int phase,
        int activeSlotsMask,
        boolean cancelled,
        double originX, double originY, double originZ,
        float headingRad,
        Vec3d[] floorVertices,
        Vec3d[] huntStrikes,
        Vec3d[] huntRefreshes,
        boolean[] huntHasRefresh
    ) {
        public static void encode(SwordCastSyncS2C m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entityId);
            buf.writeUUID(m.castId);
            buf.writeVarInt(m.sequenceId);
            buf.writeVarInt(m.skillId);
            buf.writeVarInt(m.elapsedAtSend);
            buf.writeVarInt(m.phase);
            buf.writeVarInt(m.activeSlotsMask);
            buf.writeBoolean(m.cancelled);
            buf.writeDouble(m.originX);
            buf.writeDouble(m.originY);
            buf.writeDouble(m.originZ);
            buf.writeFloat(m.headingRad);

            for (int i = 0; i < 6; i++) {
                Vec3d v = (m.floorVertices != null && i < m.floorVertices.length && m.floorVertices[i] != null)
                    ? m.floorVertices[i] : Vec3d.ZERO;
                buf.writeDouble(v.x());
                buf.writeDouble(v.y());
                buf.writeDouble(v.z());
            }
            for (int i = 0; i < 3; i++) {
                boolean hasS = m.huntStrikes != null && i < m.huntStrikes.length && m.huntStrikes[i] != null;
                buf.writeBoolean(hasS);
                if (hasS) {
                    buf.writeDouble(m.huntStrikes[i].x());
                    buf.writeDouble(m.huntStrikes[i].y());
                    buf.writeDouble(m.huntStrikes[i].z());
                }
                boolean hasR = m.huntHasRefresh != null && i < m.huntHasRefresh.length && m.huntHasRefresh[i]
                    && m.huntRefreshes != null && i < m.huntRefreshes.length && m.huntRefreshes[i] != null;
                buf.writeBoolean(hasR);
                if (hasR) {
                    buf.writeDouble(m.huntRefreshes[i].x());
                    buf.writeDouble(m.huntRefreshes[i].y());
                    buf.writeDouble(m.huntRefreshes[i].z());
                }
            }
        }

        public static SwordCastSyncS2C decode(FriendlyByteBuf buf) {
            int entityId = buf.readVarInt();
            UUID castId = buf.readUUID();
            int sequenceId = buf.readVarInt();
            int skillId = buf.readVarInt();
            int elapsedAtSend = buf.readVarInt();
            int phase = buf.readVarInt();
            int activeSlotsMask = buf.readVarInt();
            boolean cancelled = buf.readBoolean();
            double ox = buf.readDouble();
            double oy = buf.readDouble();
            double oz = buf.readDouble();
            float heading = buf.readFloat();

            Vec3d[] verts = new Vec3d[6];
            for (int i = 0; i < 6; i++) {
                verts[i] = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            }
            Vec3d[] strikes = new Vec3d[3];
            Vec3d[] refreshes = new Vec3d[3];
            boolean[] hasRef = new boolean[3];
            for (int i = 0; i < 3; i++) {
                if (buf.readBoolean()) {
                    strikes[i] = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
                }
                hasRef[i] = buf.readBoolean();
                if (hasRef[i]) {
                    refreshes[i] = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
                }
            }
            return new SwordCastSyncS2C(
                entityId, castId, sequenceId, skillId, elapsedAtSend, phase,
                activeSlotsMask, cancelled, ox, oy, oz, heading,
                verts, strikes, refreshes, hasRef
            );
        }

        public static void handle(SwordCastSyncS2C m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                WhiteNightClientVfx.handleSwordCastSync(m)
            ));
            ctx.get().setPacketHandled(true);
        }
    }

    /**
     * 离散视觉事件包：
     * kind=0 圣裁银白剑气波（8格直线刀弧）
     * kind=1 白夜反刃格挡火花
     * kind=2 六剑归一落点十字光爆
     * kind=3 二阶段无冕圣骸爆发光环
     * kind=4 普通斩/圣裁剑弧刀光
     */
    public record VisualCueS2C(
        int kind,
        double x, double y, double z,
        float dx, float dy, float dz,
        float radius,
        boolean phase2
    ) {
        public static final int KIND_SILVER_WAVE = 0;
        public static final int KIND_GUARD_CLANG = 1;
        public static final int KIND_CONVERGENCE_IMPACT = 2;
        public static final int KIND_PHASE2_BURST = 3;
        public static final int KIND_SLASH_ARC = 4;

        public static void encode(VisualCueS2C m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.kind);
            buf.writeDouble(m.x);
            buf.writeDouble(m.y);
            buf.writeDouble(m.z);
            buf.writeFloat(m.dx);
            buf.writeFloat(m.dy);
            buf.writeFloat(m.dz);
            buf.writeFloat(m.radius);
            buf.writeBoolean(m.phase2);
        }

        public static VisualCueS2C decode(FriendlyByteBuf buf) {
            return new VisualCueS2C(
                buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean()
            );
        }

        public static void handle(VisualCueS2C m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                WhiteNightClientVfx.handleVisualCue(m)
            ));
            ctx.get().setPacketHandled(true);
        }
    }
}
