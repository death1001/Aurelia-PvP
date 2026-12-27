package pvp.eclipseking.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.eclipseking.Transformation;

@Pseudo
@Mixin(targets="pvp.pvpbattle.BattleManager",remap=false)
abstract class BeforeMatch {
    @Inject(method="startMatch",at=@At("HEAD"),cancellable=true)
    private static void eclipseStopTrials(MinecraftServer server, CallbackInfo ci) {
        for (var p:server.getPlayerList().getPlayers())
            if (Transformation.pending(p) && Transformation.end(p)!=null) {
                ci.cancel();
                com.mojang.logging.LogUtils.getLogger().error("Unresolved Eclipse trial for {}",p.getUUID());
                return;
            }
    }
}
