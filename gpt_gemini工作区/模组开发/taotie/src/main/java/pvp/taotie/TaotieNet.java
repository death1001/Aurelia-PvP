package pvp.taotie;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/**
 * 魔武饕餮网络同步通道：
 * - ClawCastC2S: 客户端按下 Z/X/C 触发炼狱爪武器技
 * - DevourHoldC2S: 客户端同步按住右键吞噬自制武器状态
 * - HudSyncS2C: 服务端同步炼狱爪 Z/X/C 冷却、吞噬层数、吞噬进度与变身状态
 * - VfxS2C: 服务端广播特效钩子给附近客户端（供后续 GPT 接入 AAA Particles / Photon）
 */
public final class TaotieNet {
    private TaotieNet() {}

    private static final String PROTOCOL = "3";
    public static final SimpleChannel BUS = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(TaotieMod.MOD_ID, "main"),
        () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals
    );

    private static boolean initialized = false;

    public static void init() {
        if (initialized) return;
        initialized = true;
        int id = 0;
        BUS.registerMessage(id++, ClawCastC2S.class, ClawCastC2S::encode, ClawCastC2S::decode, ClawCastC2S::handle);
        BUS.registerMessage(id++, DevourHoldC2S.class, DevourHoldC2S::encode, DevourHoldC2S::decode, DevourHoldC2S::handle);
        BUS.registerMessage(id++, HudSyncS2C.class, HudSyncS2C::encode, HudSyncS2C::decode, HudSyncS2C::handle);
        BUS.registerMessage(id++, VfxS2C.class, VfxS2C::encode, VfxS2C::decode, VfxS2C::handle);
        BUS.registerMessage(id++, HarvestAuraS2C.class, HarvestAuraS2C::encode, HarvestAuraS2C::decode, HarvestAuraS2C::handle);
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        if (player != null) {
            BUS.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }
    }

    public static void sendToTracking(ServerPlayer source, Object packet) {
        if (source != null) {
            BUS.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> source), packet);
        }
    }

    public record ClawCastC2S(int slot) {
        static void encode(ClawCastC2S msg, FriendlyByteBuf buf) { buf.writeVarInt(msg.slot); }
        static ClawCastC2S decode(FriendlyByteBuf buf) { return new ClawCastC2S(buf.readVarInt()); }
        static void handle(ClawCastC2S msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp != null) ClawSkills.tryCast(sp, msg.slot);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record DevourHoldC2S(boolean holding) {
        static void encode(DevourHoldC2S msg, FriendlyByteBuf buf) { buf.writeBoolean(msg.holding); }
        static DevourHoldC2S decode(FriendlyByteBuf buf) { return new DevourHoldC2S(buf.readBoolean()); }
        static void handle(DevourHoldC2S msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp != null) TaotieManager.setDevourHolding(sp, msg.holding);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record HudSyncS2C(boolean active, int stacks, int devourTicks, int cdZ, int cdX, int cdC) {
        static void encode(HudSyncS2C msg, FriendlyByteBuf buf) {
            buf.writeBoolean(msg.active);
            buf.writeVarInt(msg.stacks);
            buf.writeVarInt(msg.devourTicks);
            buf.writeVarInt(msg.cdZ);
            buf.writeVarInt(msg.cdX);
            buf.writeVarInt(msg.cdC);
        }
        static HudSyncS2C decode(FriendlyByteBuf buf) {
            return new HudSyncS2C(
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt()
            );
        }
        static void handle(HudSyncS2C msg, Supplier<NetworkEvent.Context> ctx) {
            if (ctx.get().getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
                ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TaotieClient.onHudSync(msg)));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public record VfxS2C(int effectId, double x, double y, double z, double dx, double dy, double dz, int extra) {
        static void encode(VfxS2C msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.effectId);
            buf.writeDouble(msg.x);
            buf.writeDouble(msg.y);
            buf.writeDouble(msg.z);
            buf.writeDouble(msg.dx);
            buf.writeDouble(msg.dy);
            buf.writeDouble(msg.dz);
            buf.writeVarInt(msg.extra);
        }
        static VfxS2C decode(FriendlyByteBuf buf) {
            return new VfxS2C(
                buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readVarInt()
            );
        }
        static void handle(VfxS2C msg, Supplier<NetworkEvent.Context> ctx) {
            if (ctx.get().getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
                ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TaotieClientVfx.playClient(msg)));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** 服务端 -> 周围观察者及自身：R「天饥·夺势」6 秒势能持续态光环同步（power=0 立即清除） */
    public record HarvestAuraS2C(int entityId, int power, int durationTicks) {
        static void encode(HarvestAuraS2C msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.entityId);
            buf.writeVarInt(msg.power);
            buf.writeVarInt(msg.durationTicks);
        }
        static HarvestAuraS2C decode(FriendlyByteBuf buf) {
            return new HarvestAuraS2C(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }
        static void handle(HarvestAuraS2C msg, Supplier<NetworkEvent.Context> ctx) {
            if (ctx.get().getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
                ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TaotieDynamicVfx.onHarvestAura(msg)));
            }
            ctx.get().setPacketHandled(true);
        }
    }
}
