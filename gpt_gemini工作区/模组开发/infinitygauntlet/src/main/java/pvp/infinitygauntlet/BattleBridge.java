package pvp.infinitygauntlet;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.ModList;

/** Versioned Forge IMC contract; no shared mod classes or reflection. Absent battle mod = normal play. */
final class BattleBridge {
    static final String CONTRACT="aurelia.infinity_battle_v1";
    private static volatile Bridge bridge;
    private record Bridge(ToLongFunction<ServerPlayer> scope, Predicate<ServerPlayer> claim,
                          BiConsumer<Boolean,List<ServerPlayer>> resolve){}
    @SuppressWarnings("unchecked")
    static void receive() {
        InterModComms.getMessages(Gauntlet.ID,CONTRACT::equals)
          .filter(m->m.senderModId().equals("pvpbattle")).findFirst().ifPresent(m->{
            Object value=m.messageSupplier().get();
            if(value instanceof Map<?,?> spec && spec.get("scope") instanceof ToLongFunction<?> sc
                && spec.get("claim") instanceof Predicate<?> cl && spec.get("resolve") instanceof BiConsumer<?,?> re) {
                bridge=new Bridge((ToLongFunction<ServerPlayer>)sc,(Predicate<ServerPlayer>)cl,(BiConsumer<Boolean,List<ServerPlayer>>)re);
            }
        });
    }
    static boolean ready(){return bridge!=null || !ModList.get().isLoaded("pvpbattle");}
    static long scope(ServerPlayer p){return bridge==null ? (ready()?0:-1) : bridge.scope.applyAsLong(p);}
    static boolean claim(ServerPlayer p,long scope){return scope==0 || bridge!=null && scope>0 && bridge.claim.test(p);}
    static void resolve(boolean match,List<ServerPlayer> victims){
        if(bridge!=null)bridge.resolve.accept(match,victims);
        else if(!victims.isEmpty()){
            var origin=victims.get(0).serverLevel();
            for(var victim:victims)if(victim.serverLevel()==origin && Snap.online(victim) && victim.isAlive() && !victim.isSpectator())victim.kill();
        }
    }
    private BattleBridge(){}
}
