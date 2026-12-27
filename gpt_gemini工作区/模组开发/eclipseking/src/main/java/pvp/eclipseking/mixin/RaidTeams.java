package pvp.eclipseking.mixin;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.eclipseking.RaidLink;

@Pseudo
@Mixin(targets={
    "pvp.infinitygauntlet.Teams"
},remap=false)
abstract class RaidTeams {
    @Inject(method={"relation"},at=@At("HEAD"),cancellable=true,require=0)
    private static void eclipseking$relation(ServerPlayer a,ServerPlayer b,CallbackInfoReturnable<Integer> cir) {
        if(a==null || b==null) return;
        int r=RaidLink.relation(a.getUUID(),b.getUUID());
        if(r!=0) cir.setReturnValue(r);
    }
}
