package pvp.eclipseking.mixin;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.eclipseking.RaidLink;

@Pseudo
@Mixin(targets={
    "pvp.captainamerica.AllyCheck$Ftb",
    "pvp.ironman.AllyCheck$Ftb",
    "pvp.joker.AllyCheck$Ftb",
    "pvp.hulk.AllyCheck$Ftb",
    "pvp.saiyan.AllyCheck$Ftb",
    "pvp.spiderman.AllyCheck$Ftb",
    "pvp.thanos.AllyCheck$Ftb",
    "pvp.crescentbow.BattleAccess$Ftb",
    "pvp.eastaff.BattleAccess$Ftb",
    "pvp.excalibur.BattleAccess$Ftb",
    "pvp.guandao.BattleAccess$Ftb",
    "pvp.starbolt.BattleAccess$Ftb",
    "pvp.lumenstaff.BattleAccess$Ftb"
},remap=false)
abstract class RaidOpponents {
    @Inject(method={"opponents"},at=@At("HEAD"),cancellable=true,require=0)
    private static void eclipseking$relation(UUID a,UUID b,CallbackInfoReturnable<Boolean> cir) {
        if(a==null || b==null) return;
        int r=RaidLink.combatRelation(a,b);
        if(r!=0) cir.setReturnValue(r<0);
    }
}
