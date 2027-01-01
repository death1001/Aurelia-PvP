package pvp.ironman.network;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;
public record ReactorPacket(int energy, boolean flying) {
    public static void encode(ReactorPacket p,FriendlyByteBuf b){b.writeByte(p.energy);b.writeBoolean(p.flying);}
    public static ReactorPacket decode(FriendlyByteBuf b){return new ReactorPacket(Math.min(100,b.readUnsignedByte()),b.readBoolean());}
    public static void handle(ReactorPacket p,Supplier<NetworkEvent.Context> c){c.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->pvp.ironman.client.ReactorHud.update(p.energy,p.flying)));c.get().setPacketHandled(true);}
}
