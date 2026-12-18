package arcane;
import net.minecraft.network.FriendlyByteBuf;
public record C2SGrapplePullPacket(int hook) {
    void encode(FriendlyByteBuf b){b.writeVarInt(hook);}
    static C2SGrapplePullPacket decode(FriendlyByteBuf b){return new C2SGrapplePullPacket(b.readVarInt());}
}