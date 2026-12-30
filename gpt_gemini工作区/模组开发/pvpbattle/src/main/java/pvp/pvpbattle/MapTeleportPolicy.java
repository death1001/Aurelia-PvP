package pvp.pvpbattle;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/** Server policy for one FTB Chunks packet only; never affects vanilla commands or match teleporters. */
public final class MapTeleportPolicy {
    private MapTeleportPolicy(){}
    public record Status(boolean allowed){}
    private static Boolean announced;
    public static boolean serverAllowed(){
        try{return PvpBattleConfig.ALLOW_MAP_TELEPORT.get();}
        catch(IllegalStateException unavailable){return false;}
    }
    static void sync(ServerPlayer p){PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(()->p),new Status(serverAllowed()));}
    static void tick(MinecraftServer s){
        boolean enabled=serverAllowed();if(announced==null||announced!=enabled){announced=enabled;for(ServerPlayer p:s.getPlayerList().getPlayers())sync(p);}
    }
    static void reset(){announced=null;}
}