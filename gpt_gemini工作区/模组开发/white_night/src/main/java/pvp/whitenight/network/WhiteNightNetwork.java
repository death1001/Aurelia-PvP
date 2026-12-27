package pvp.whitenight.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Only handshake here. Vanilla tracked entity data carries snapshots including late join. */
public final class WhiteNightNetwork {
    private static final String PROTOCOL="2";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation("white_night","main"),()->PROTOCOL,PROTOCOL::equals,PROTOCOL::equals);
    public static void register() {}
}
