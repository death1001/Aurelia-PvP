package pvp.eclipseking.mixin;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.eclipseking.RaidLink;

@Pseudo
@Mixin(targets={
    "pvp.banquet67.AllyCheck$Ftb",
    "pvp.zulantitan.ZulanAllyUtil$Ftb",
    "abyss.AllyCheck$Ftb",
    "pvp.flashbang.FlashbangExplosion"
},remap=false)
abstract class RaidFriends {
    @Inject(method={"sameTeam","friendly","isFtbSameTeam"},at=@At("HEAD"),cancellable=true,require=0)
    private static void eclipseking$relation(UUID a,UUID b,CallbackInfoReturnable<Boolean> cir) {
        if(a==null || b==null) return;
        int r=RaidLink.combatRelation(a,b);
        if(r!=0) cir.setReturnValue(r>0);
    }
}
