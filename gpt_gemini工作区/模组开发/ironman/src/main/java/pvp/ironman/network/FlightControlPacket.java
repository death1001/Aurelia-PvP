package pvp.ironman.network;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import pvp.ironman.ability.IronManAbilities;
import java.util.function.Supplier;
/** Input intent only. Position, velocity, duration, and power are decided by the game server. */
public record FlightControlPacket(int keys) {
    public static void encode(FlightControlPacket p,FriendlyByteBuf b){b.writeByte(p.keys&63);}
    public static FlightControlPacket decode(FriendlyByteBuf b){return new FlightControlPacket(b.readUnsignedByte()&63);}
    public static void handle(FlightControlPacket p,Supplier<NetworkEvent.Context> ctx){
        var c=ctx.get();c.enqueueWork(()->{var player=c.getSender();if(player!=null&&IronManAbilities.isTransformed(player))IronManAbilities.controls(player,p.keys);});c.setPacketHandled(true);}
}
