package pvp.pvpbattle;

import java.util.List;
import java.util.Map;
import java.util.function.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;

/** Optional source-compatible contract; no compile-time or runtime gauntlet dependency. */
final class GauntletIntegration {
    static void offer(InterModEnqueueEvent event) {
        InterModComms.sendTo("infinitygauntlet","aurelia.infinity_battle_v1",()->Map.of(
            "scope",(ToLongFunction<ServerPlayer>)BattleManager::gauntletScope,
            "claim",(Predicate<ServerPlayer>)BattleManager::claimGauntlet,
            "resolve",(BiConsumer<Boolean,List<ServerPlayer>>)BattleManager::resolveGauntlet));
    }
    private GauntletIntegration(){}
}
