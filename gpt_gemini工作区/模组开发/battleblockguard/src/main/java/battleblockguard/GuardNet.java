package battleblockguard;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** C2S only discrete button intent; S2C only actual stance and confirmed mitigation. */
public final class GuardNet {
    private static final String PROTOCOL="1";
    public static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(new ResourceLocation("battleblockguard","guard"),()->PROTOCOL,PROTOCOL::equals,PROTOCOL::equals);
    public record Input(long sequence,int action,int button,int slot){
        static void write(Input m,FriendlyByteBuf b){b.writeLong(m.sequence);b.writeByte(m.action);b.writeByte(m.button);b.writeByte(m.slot);}
        static Input read(FriendlyByteBuf b){return new Input(b.readLong(),b.readUnsignedByte(),b.readUnsignedByte(),b.readByte());}
    }
    public record State(UUID actor,boolean on,long since){
        static void write(State m,FriendlyByteBuf b){b.writeUUID(m.actor);b.writeBoolean(m.on);b.writeLong(m.since);}
        static State read(FriendlyByteBuf b){return new State(b.readUUID(),b.readBoolean(),b.readLong());}
    }
    public record Feedback(float fraction){
        static void write(Feedback m,FriendlyByteBuf b){b.writeFloat(m.fraction);}
        static Feedback read(FriendlyByteBuf b){return new Feedback(b.readFloat());}
    }
    public static void register(){
        NET.messageBuilder(Input.class,0,NetworkDirection.PLAY_TO_SERVER).encoder(Input::write).decoder(Input::read)
            .consumerMainThread((m,c)->{var p=c.get().getSender();if(p!=null)GuardServer.request(p,m);}).add();
        NET.messageBuilder(State.class,1,NetworkDirection.PLAY_TO_CLIENT).encoder(State::write).decoder(State::read)
            .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->battleblockguard.client.GuardClient.receive(m))).add();
        NET.messageBuilder(Feedback.class,2,NetworkDirection.PLAY_TO_CLIENT).encoder(Feedback::write).decoder(Feedback::read)
            .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->battleblockguard.client.GuardClient.feedback(m))).add();
    }
    static void state(ServerPlayer p,boolean on,long since){NET.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new State(p.getUUID(),on,since));}
    static void stateFor(ServerPlayer viewer,ServerPlayer p,boolean on,long since){NET.send(PacketDistributor.PLAYER.with(()->viewer),new State(p.getUUID(),on,since));}
    static void feedback(ServerPlayer p,float fraction){NET.send(PacketDistributor.PLAYER.with(()->p),new Feedback(fraction));}
    private GuardNet(){}
}
