package pvp.zulantitan.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.zulantitan.ZulanTitanMod;
import pvp.zulantitan.client.ZulanClientVfx;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * 祖蓝泰坦轻量级事件网络层：
 * 仅在关键特效触发、激光/引力连线、强力攻击镜头振动时发包；绝不逐 tick 同步骨骼或单粒子。
 */
public final class ZulanNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(ZulanTitanMod.MOD_ID, "main"),
        () -> PROTOCOL,
        PROTOCOL::equals,
        PROTOCOL::equals
    );

    private static int nextId = 0;

    private ZulanNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(
            nextId++,
            VfxBurstS2C.class,
            VfxBurstS2C::encode,
            VfxBurstS2C::decode,
            VfxBurstS2C::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
            nextId++,
            BeamLinkS2C.class,
            BeamLinkS2C::encode,
            BeamLinkS2C::decode,
            BeamLinkS2C::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
            nextId++,
            CameraShakeS2C.class,
            CameraShakeS2C::encode,
            CameraShakeS2C::decode,
            CameraShakeS2C::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
    }

    public static void sendVfxBurst(ServerLevel level, String effectName, Vec3 pos, Vec3 forward,
                                    float scale, float shakeIntensity, int shakeTicks) {
        PacketDistributor.TargetPoint tp = new PacketDistributor.TargetPoint(
            pos.x, pos.y, pos.z, 72.0, level.dimension()
        );
        CHANNEL.send(PacketDistributor.NEAR.with(() -> tp), new VfxBurstS2C(
            effectName, pos.x, pos.y, pos.z,
            (float) forward.x, (float) forward.y, (float) forward.z,
            scale, shakeIntensity, shakeTicks
        ));
    }

    public static void sendBeamLink(ServerLevel level, int kind, Vec3 start, Vec3 end,
                                    boolean overloaded, int durationTicks) {
        Vec3 mid = start.add(end).scale(0.5);
        PacketDistributor.TargetPoint tp = new PacketDistributor.TargetPoint(
            mid.x, mid.y, mid.z, 72.0, level.dimension()
        );
        CHANNEL.send(PacketDistributor.NEAR.with(() -> tp), new BeamLinkS2C(
            kind, start.x, start.y, start.z, end.x, end.y, end.z, overloaded, durationTicks
        ));
    }

    public static void sendCameraShake(ServerLevel level, Vec3 origin, float intensity, int durationTicks, float radius) {
        PacketDistributor.TargetPoint tp = new PacketDistributor.TargetPoint(
            origin.x, origin.y, origin.z, radius + 8.0, level.dimension()
        );
        CHANNEL.send(PacketDistributor.NEAR.with(() -> tp), new CameraShakeS2C(
            origin.x, origin.y, origin.z, intensity, durationTicks, radius
        ));
    }

    /**
     * Effekseer 爆发特效 + 可选同步屏幕振动包。
     */
    public record VfxBurstS2C(
        String effectName,
        double x, double y, double z,
        float fx, float fy, float fz,
        float scale,
        float shakeIntensity,
        int shakeTicks
    ) {
        public static void encode(VfxBurstS2C m, FriendlyByteBuf buf) {
            buf.writeUtf(m.effectName, 64);
            buf.writeDouble(m.x);
            buf.writeDouble(m.y);
            buf.writeDouble(m.z);
            buf.writeFloat(m.fx);
            buf.writeFloat(m.fy);
            buf.writeFloat(m.fz);
            buf.writeFloat(m.scale);
            buf.writeFloat(m.shakeIntensity);
            buf.writeVarInt(m.shakeTicks);
        }

        public static VfxBurstS2C decode(FriendlyByteBuf buf) {
            return new VfxBurstS2C(
                buf.readUtf(64),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readVarInt()
            );
        }

        public static void handle(VfxBurstS2C m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ZulanClientVfx.handleBurst(m)
            ));
            ctx.get().setPacketHandled(true);
        }
    }

    /**
     * 动态 3D 能量光束/牵引连线包：
     * kind=0 浮游单元高饱和激光束；kind=1 引力牵引掌心锁链光束；kind=2 扫光命中地面爆裂环。
     */
    public record BeamLinkS2C(
        int kind,
        double sx, double sy, double sz,
        double ex, double ey, double ez,
        boolean overloaded,
        int durationTicks
    ) {
        public static void encode(BeamLinkS2C m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.kind);
            buf.writeDouble(m.sx);
            buf.writeDouble(m.sy);
            buf.writeDouble(m.sz);
            buf.writeDouble(m.ex);
            buf.writeDouble(m.ey);
            buf.writeDouble(m.ez);
            buf.writeBoolean(m.overloaded);
            buf.writeVarInt(m.durationTicks);
        }

        public static BeamLinkS2C decode(FriendlyByteBuf buf) {
            return new BeamLinkS2C(
                buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readBoolean(),
                buf.readVarInt()
            );
        }

        public static void handle(BeamLinkS2C m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ZulanClientVfx.handleBeamLink(m)
            ));
            ctx.get().setPacketHandled(true);
        }
    }

    /**
     * 距离衰减屏幕振动脉冲包。
     */
    public record CameraShakeS2C(
        double x, double y, double z,
        float intensity,
        int durationTicks,
        float radius
    ) {
        public static void encode(CameraShakeS2C m, FriendlyByteBuf buf) {
            buf.writeDouble(m.x);
            buf.writeDouble(m.y);
            buf.writeDouble(m.z);
            buf.writeFloat(m.intensity);
            buf.writeVarInt(m.durationTicks);
            buf.writeFloat(m.radius);
        }

        public static CameraShakeS2C decode(FriendlyByteBuf buf) {
            return new CameraShakeS2C(
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readFloat()
            );
        }

        public static void handle(CameraShakeS2C m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ZulanClientVfx.triggerShake(new Vec3(m.x, m.y, m.z), m.intensity, m.durationTicks, m.radius)
            ));
            ctx.get().setPacketHandled(true);
        }
    }
}
