package pvp.eclipseking.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.eclipseking.Transformation;

@Pseudo
@Mixin(targets="pvp.classskills.ClassSkillsMod",remap=false)
abstract class SkillLock {
    @Inject(method="handleCast",at=@At("HEAD"),cancellable=true)
    private static void eclipseCast(ServerPlayer p,int slot,java.util.UUID target,CallbackInfo ci) {
        if (p!=null && Transformation.pending(p)) ci.cancel();
    }
    @Inject(method="handleRequestTargets",at=@At("HEAD"),cancellable=true)
    private static void eclipseTargets(ServerPlayer p,int slot,CallbackInfo ci) {
        if (p!=null && Transformation.pending(p)) ci.cancel();
    }
}
