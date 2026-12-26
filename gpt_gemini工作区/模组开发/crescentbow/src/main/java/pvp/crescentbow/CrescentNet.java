package pvp.crescentbow;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import pvp.crescentbow.client.MoonFx;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.crescentbow.client.CrescentHud;

public final class CrescentNet {
    public static final String PROTO = "3";
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(CrescentBowMod.ID, "net"),
        () -> PROTO, PROTO::equals, PROTO::equals);

    private CrescentNet() {}

    public static void register() {
        int id = 0;
        NET.messageBuilder(Fx.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Fx::encode).decoder(Fx::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MoonFx.receive(m))).add();
        NET.messageBuilder(C2SDrawPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder((m, b) -> b.writeBoolean(m.drawing()).writeBoolean(m.cancel()))
            .decoder(b -> new C2SDrawPacket(b.readBoolean(), b.readBoolean()))
            .consumerMainThread((m, ctx) -> {
                ServerPlayer p = ctx.get().getSender();
                if (p == null) return;
                if (m.cancel()) CrescentEngine.cancelDraw(p);
                else CrescentEngine.onDrawPacket(p, m.drawing());
            }).add();

        NET.messageBuilder(C2SAttackPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder((m, b) -> {})
            .decoder(b -> new C2SAttackPacket())
            .consumerMainThread((m, ctx) -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null) CrescentEngine.onFanAttackPacket(p);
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
                if (p != null) CrescentEngine.onSkillPacket(p, m.slot(), m.moveForward(), m.moveStrafe());
            }).add();

        NET.messageBuilder(S2CHudPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CHudPacket::encode)
            .decoder(S2CHudPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> CrescentHud.receive(m)))
            .add();
    }

    // kind 0: bow pose, 1: leap, 2/3: impacts, 4: shards, 5: fan, 6: zone, 7: wave, 9/10: perfect release/hit, 11: starfall opening, 12: fan, 13: ricochet, 14: release.
    public record Fx(int kind, int owner, Vec3 pos, Vec3 axis, float radius, int life, int stage) {
        void encode(FriendlyByteBuf b) {
            b.writeByte(kind).writeInt(owner);
            b.writeDouble(pos.x).writeDouble(pos.y).writeDouble(pos.z);
            b.writeFloat((float) axis.x).writeFloat((float) axis.y).writeFloat((float) axis.z);
            b.writeFloat(radius).writeInt(life).writeInt(stage);
        }
        static Fx decode(FriendlyByteBuf b) {
            return new Fx(b.readByte(), b.readInt(), new Vec3(b.readDouble(), b.readDouble(), b.readDouble()),
                new Vec3(b.readFloat(), b.readFloat(), b.readFloat()), b.readFloat(), b.readInt(), b.readInt());
        }
    }

    public static void burst(ServerLevel level, Vec3 pos, Vec3 axis, int kind) {
        nearby(level, null, new Fx(kind, 0, pos, axis, 1, 9, 0));
    }

    public static void nearby(ServerLevel level, ServerPlayer caster, Fx fx) {
        for (ServerPlayer viewer : level.players()) {
            if (viewer.position().distanceToSqr(fx.pos) > 96 * 96) continue;
            boolean hostile = caster != null && fx.kind == 6 && BattleAccess.validTarget(caster, viewer);
            NET.send(PacketDistributor.PLAYER.with(() -> viewer), hostile
                ? new Fx(6, fx.owner, fx.pos, fx.axis, fx.radius, fx.life, -1) : fx);
        }
    }

    // Private feedback. 1 damage, 2 shield broken, 3 invalid target, 4 blocked.
    static void feedback(ServerPlayer player, int result) {
        NET.send(PacketDistributor.PLAYER.with(() -> player),
            new Fx(16,player.getId(),player.position(),Vec3.ZERO,1,6,result));
    }

    public static void sendHud(ServerPlayer player, S2CHudPacket pkt) {
        if (player == null || player.connection == null) return;
        NET.send(PacketDistributor.PLAYER.with(() -> player), pkt);
    }

    public record C2SDrawPacket(boolean drawing, boolean cancel) {}

    public record C2SAttackPacket() {}

    public record C2SSkillPacket(byte slot, byte moveForward, byte moveStrafe) {}

    public record S2CHudPacket(
        int drawTicks, int maxDrawTicks, int fullTicks, int perfectStart, int perfectEnd, boolean drawing, int phase,
        int hoverRem, int hoverTotal,
        int fanRem, int fanTotal,
        int cd1, int max1, int cd2, int max2, int cd3, int max3
    ) {
        void encode(FriendlyByteBuf b) {
            b.writeVarInt(drawTicks);
            b.writeVarInt(maxDrawTicks);
            b.writeVarInt(fullTicks);
            b.writeVarInt(perfectStart);
            b.writeVarInt(perfectEnd);
            b.writeBoolean(drawing);
            b.writeByte(phase);
            b.writeVarInt(hoverRem);
            b.writeVarInt(hoverTotal);
            b.writeVarInt(fanRem);
            b.writeVarInt(fanTotal);
            b.writeVarInt(cd1);
            b.writeVarInt(max1);
            b.writeVarInt(cd2);
            b.writeVarInt(max2);
            b.writeVarInt(cd3);
            b.writeVarInt(max3);
        }

        static S2CHudPacket decode(FriendlyByteBuf b) {
            return new S2CHudPacket(
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readByte(),
                b.readVarInt(), b.readVarInt(),
                b.readVarInt(), b.readVarInt(),
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()
            );
        }
    }
}
