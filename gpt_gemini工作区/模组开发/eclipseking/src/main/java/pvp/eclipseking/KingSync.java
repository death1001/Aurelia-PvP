package pvp.eclipseking;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Only server snapshots. Item use and commands already travel over vanilla C2S. */
public record KingSync(UUID id, boolean transformed) {
    private static final Set<UUID> CLIENT = new HashSet<>();
    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(EclipseKing.ID,"state"), () -> "1", "1"::equals, "1"::equals);
    static void register() {
        NET.messageBuilder(KingSync.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg,b) -> { b.writeUUID(msg.id); b.writeBoolean(msg.transformed); })
            .decoder(b -> new KingSync(b.readUUID(),b.readBoolean()))
            .consumerMainThread((msg,ctx) -> {
                if (msg.transformed) CLIENT.add(msg.id); else CLIENT.remove(msg.id);
                ctx.get().setPacketHandled(true);
            }).add();
    }
    public static boolean clientActive(UUID id) { return CLIENT.contains(id); }
    static void broadcast(ServerPlayer p, boolean on) {
        if (!(p instanceof net.minecraftforge.common.util.FakePlayer) && p.connection != null)
            NET.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),new KingSync(p.getUUID(),on));
    }
    static void send(ServerPlayer watcher, ServerPlayer subject, boolean on) {
        NET.send(PacketDistributor.PLAYER.with(() -> watcher),new KingSync(subject.getUUID(),on));
    }

    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="eclipseking",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
    public static class Reset {
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
            CLIENT.clear();
        }
    }
}
