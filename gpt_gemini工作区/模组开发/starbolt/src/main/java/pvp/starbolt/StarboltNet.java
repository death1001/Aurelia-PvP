package pvp.starbolt;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.starbolt.client.StarboltHud;
import pvp.starbolt.client.StarboltVfxRenderer;

public final class StarboltNet {
    public static final String PROTO = "1";
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(StarboltMod.ID, "net"),
        () -> PROTO, PROTO::equals, PROTO::equals);

    public static final byte VFX_MUZZLE_LIGHT = 1;
    public static final byte VFX_MUZZLE_HEAVY = 2;
    public static final byte VFX_HIT_LIGHT = 3;
    public static final byte VFX_HIT_HEAVY = 4;
    public static final byte VFX_HIT_OVERDRIVE = 5;
    public static final byte VFX_SKILL_SLIDE = 6;
    public static final byte VFX_SKILL_TETHER = 7;
    public static final byte VFX_SKILL_OVERDRIVE = 8;

    private StarboltNet() {}

    public static void register() {
        int id = 0;
        NET.messageBuilder(C2SHoldPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder((m, b) -> b.writeBoolean(m.holding()))
            .decoder(b -> new C2SHoldPacket(b.readBoolean()))
            .consumerMainThread((m, ctx) -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null) StarboltEngine.onHoldPacket(p, m.holding());
            }).add();

        NET.messageBuilder(C2SSkillPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder((m, b) -> {
                b.writeByte(m.slot());
                b.writeByte(m.moveForward());
                b.writeByte(m.moveStrafe());
            })
            .decoder(b -> new C2SSkillPacket(b.readByte(), b.readByte(), b.readByte()))
            .consumerMainThread((m, ctx) -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null) StarboltEngine.onSkillPacket(p, m.slot(), m.moveForward(), m.moveStrafe());
            }).add();

        NET.messageBuilder(S2CHudPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CHudPacket::encode)
            .decoder(S2CHudPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> StarboltHud.receive(m)))
            .add();

        NET.messageBuilder(S2CVfxPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CVfxPacket::encode)
            .decoder(S2CVfxPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> StarboltVfxRenderer.onPacket(m)))
            .add();
    }

    public static void sendHud(ServerPlayer player, S2CHudPacket pkt) {
        if (player == null || player.connection == null) return;
        NET.send(PacketDistributor.PLAYER.with(() -> player), pkt);
    }

    public static void broadcastVfx(ServerLevel level, byte type,
                                    double x, double y, double z,
                                    double tx, double ty, double tz,
                                    float radius, int durationTicks, int casterId, int targetId) {
        var pkt = new S2CVfxPacket(type, x, y, z, tx, ty, tz, radius, durationTicks, casterId, targetId);
        NET.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(x, y, z, 96.0, level.dimension())), pkt);
    }

    public record C2SHoldPacket(boolean holding) {}

    public record C2SSkillPacket(byte slot, byte moveForward, byte moveStrafe) {}

    public record S2CHudPacket(
        int ammo, int maxAmmo, int rechargeRem, int rechargeTotal,
        int heavyRem, int heavyTotal,
        int cd1, int max1, int cd2, int max2, int cd3, int max3,
        int overdriveRem, int overdriveTotal
    ) {
        void encode(FriendlyByteBuf b) {
            b.writeVarInt(ammo);
            b.writeVarInt(maxAmmo);
            b.writeVarInt(rechargeRem);
            b.writeVarInt(rechargeTotal);
            b.writeVarInt(heavyRem);
            b.writeVarInt(heavyTotal);
            b.writeVarInt(cd1);
            b.writeVarInt(max1);
            b.writeVarInt(cd2);
            b.writeVarInt(max2);
            b.writeVarInt(cd3);
            b.writeVarInt(max3);
            b.writeVarInt(overdriveRem);
            b.writeVarInt(overdriveTotal);
        }

        static S2CHudPacket decode(FriendlyByteBuf b) {
            return new S2CHudPacket(
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                b.readVarInt(), b.readVarInt(),
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                b.readVarInt(), b.readVarInt()
            );
        }
    }

    public record S2CVfxPacket(
        byte type,
        double x, double y, double z,
        double tx, double ty, double tz,
        float radius,
        int durationTicks,
        int casterId,
        int targetId
    ) {
        void encode(FriendlyByteBuf b) {
            b.writeByte(type);
            b.writeDouble(x);
            b.writeDouble(y);
            b.writeDouble(z);
            b.writeDouble(tx);
            b.writeDouble(ty);
            b.writeDouble(tz);
            b.writeFloat(radius);
            b.writeVarInt(durationTicks);
            b.writeVarInt(casterId);
            b.writeVarInt(targetId);
        }

        static S2CVfxPacket decode(FriendlyByteBuf b) {
            return new S2CVfxPacket(
                b.readByte(),
                b.readDouble(), b.readDouble(), b.readDouble(),
                b.readDouble(), b.readDouble(), b.readDouble(),
                b.readFloat(),
                b.readVarInt(),
                b.readVarInt(),
                b.readVarInt()
            );
        }
    }
}
