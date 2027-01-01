package pvp.spiderman.network;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.spiderman.ability.SpiderAbilities;
import pvp.spiderman.ability.SpiderTravel;
import java.util.function.Supplier;
/** Protocol 4: single checked byte of operation and discrete directional inputs. */
public record SuperJumpPacket(int action,int forward,int left) {
    public SuperJumpPacket(boolean groundIntent){this(groundIntent?SpiderTravel.GROUND:SpiderTravel.AIR,0,0);}
    public boolean groundIntent(){return action==SpiderTravel.GROUND;}
    public static void encode(SuperJumpPacket pkt,FriendlyByteBuf buf){buf.writeByte(SpiderTravel.pack(pkt.action,pkt.forward,pkt.left));}
    public static SuperJumpPacket decode(FriendlyByteBuf buf){
        int b=buf.readUnsignedByte();
        if(!SpiderTravel.validWire(b) || buf.isReadable())return new SuperJumpPacket(-1,0,0);
        return new SuperJumpPacket(SpiderTravel.action(b),SpiderTravel.forward(b),SpiderTravel.left(b));
    }
    public static void handle(SuperJumpPacket pkt,Supplier<NetworkEvent.Context> ctx){
        NetworkEvent.Context c=ctx.get();
        ServerPlayer p=c.getSender();
        if(p!=null && SpiderTravel.valid(pkt.action,pkt.forward,pkt.left))
            SpiderAbilities.motionInput(p,pkt.action,pkt.forward,pkt.left);
        c.setPacketHandled(true);
    }
}
