package pvp.spiderman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;
import pvp.spiderman.entity.SpiderManEntity;

import java.util.function.Supplier;

/** 客户端按表情键：让该玩家的影子实体播放对应动画。 */
public class EmotePacket {
    private final String name;

    public EmotePacket(String name) { this.name = name; }

    public static void encode(EmotePacket pkt, FriendlyByteBuf buf) {
        buf.writeUtf(pkt.name);
    }

    public static EmotePacket decode(FriendlyByteBuf buf) {
        return new EmotePacket(buf.readUtf(32));
    }

    public static void handle(EmotePacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p == null) return;
            for (Entity e : p.level().getEntitiesOfClass(SpiderManEntity.class,
                    p.getBoundingBox().inflate(16.0))) {
                SpiderManEntity sm = (SpiderManEntity) e;
                if (sm.isPlayerControlled() && p.getUUID().equals(sm.getOwnerUUID())) {
                    sm.emote(pkt.name);
                }
            }
        });
        c.setPacketHandled(true);
    }
}
