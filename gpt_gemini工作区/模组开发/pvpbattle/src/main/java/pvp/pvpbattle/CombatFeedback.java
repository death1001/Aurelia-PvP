package pvp.pvpbattle;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/** Personal defensive result, never a fabricated damage amount or public target locator. */
public final class CombatFeedback {
    record Packet(CombatReadability.Result result,String label){
        static void write(Packet p,FriendlyByteBuf b){b.writeEnum(p.result);b.writeUtf(p.label,48);}
        static Packet read(FriendlyByteBuf b){return new Packet(b.readEnum(CombatReadability.Result.class),b.readUtf(48));}
    }
    private record Last(long tick,CombatReadability.Result result){}
    private static final Map<UUID,Last> last=new HashMap<>();
    static void defensive(ServerPlayer p,CombatReadability.Result result,String skill){
        if(p.isSpectator()||!p.isAlive())return;
        long now=p.server.overworld().getGameTime();var prev=last.get(p.getUUID());
        if(prev!=null&&now-prev.tick<10&&(prev.result==result||now-prev.tick<4))return;
        last.put(p.getUUID(),new Last(now,result));PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(()->p),new Packet(result,skill==null?"":skill));
    }
    static void clear(UUID p){last.remove(p);}
    static void reset(){last.clear();}
}
