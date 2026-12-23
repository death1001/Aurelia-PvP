package pvp.ironman.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import java.util.function.Supplier;
import pvp.ironman.client.ClientDomainHandler;

public record ShowCue(int id,int kind,Vec3 position,int suit) {
    public static final int MISS=0, HIT=1, WALL=2, SHIELD=3, CRUMBS=4, DEAL=5, DANCE=6;
    public static void send(Entity e,int kind) { send(e,kind,e.position(),0); }
    public static void send(Entity e,int kind,Vec3 p,int suit) {
        ModPackets.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->e),
                new ShowCue(e.getId(),kind,p,suit));
    }
    static void encode(ShowCue cue,FriendlyByteBuf b) {
        b.writeVarInt(cue.id);
        b.writeByte(cue.kind);
        b.writeDouble(cue.position.x);
        b.writeDouble(cue.position.y);
        b.writeDouble(cue.position.z);
        b.writeByte(cue.suit);
    }
    static ShowCue decode(FriendlyByteBuf b) {
        return new ShowCue(b.readVarInt(),b.readByte(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readByte());
    }
    static void handle(ShowCue cue,Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientDomainHandler.play(cue));
        ctx.get().setPacketHandled(true);
    }
}
