package pvp.pvpbattle;
import net.minecraft.network.FriendlyByteBuf;
/** Unicast one post-confirmation result; no entity coordinates, UUIDs or client input. */
public record PrivateRecap(String text) {
    static void write(PrivateRecap p,FriendlyByteBuf b){b.writeUtf(p.text,1024);}
    static PrivateRecap read(FriendlyByteBuf b){return new PrivateRecap(b.readUtf(1024));}
}
