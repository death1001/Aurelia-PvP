package pvp.captainamerica.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import pvp.captainamerica.ability.SkillCooldowns;

import java.util.function.Supplier;

/** S2C：把服务端真实盾牌冷却秒数同步到客户端 HUD，避免客户端假重置。 */
public class ShieldCooldownPacket {
    private final int throwSec, wallSec, bounceSec;

    public ShieldCooldownPacket(int throwSec, int wallSec, int bounceSec) {
        this.throwSec = throwSec;
        this.wallSec = wallSec;
        this.bounceSec = bounceSec;
    }

    public static void send(ServerPlayer p) {
        long now = p.level().getGameTime();
        int a = (int) ((SkillCooldowns.remaining(p, "throw", now) + 19L) / 20L);
        int b = (int) ((SkillCooldowns.remaining(p, "wall", now) + 19L) / 20L);
        int c = (int) ((SkillCooldowns.remaining(p, "bounce", now) + 19L) / 20L);
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new ShieldCooldownPacket(a, b, c));
    }

    public static void encode(ShieldCooldownPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.throwSec).writeVarInt(pkt.wallSec).writeVarInt(pkt.bounceSec);
    }

    public static ShieldCooldownPacket decode(FriendlyByteBuf buf) {
        return new ShieldCooldownPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(ShieldCooldownPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> pvp.captainamerica.client.ShieldKeys.setCooldowns(
                        pkt.throwSec, pkt.wallSec, pkt.bounceSec)));
        c.setPacketHandled(true);
    }
}
