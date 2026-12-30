package pvp.pvpbattle.client.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.MatchStats;

/** Official optional bosses: only native encounter reset paths, not death or phase transitions.
 * Applied by the version-pinned PvpBattleMixinPlugin; MatchStats rejects non-server/idle calls.
 */
@Pseudo
@Mixin(targets="pvp.malga.Duke", remap=false)
abstract class MatchMalgaResetMixin {
    @Inject(method="reset()V",at=@At("RETURN"),require=0,remap=false)
    private void aurelia$encounterReset(CallbackInfo ci){MatchStats.bossReset((LivingEntity)(Object)this);}
}
@Pseudo
@Mixin(targets="pvp.whitenight.entity.VesperCantorEntity", remap=false)
abstract class MatchWhiteNightResetMixin {
    @Inject(method="resetToDormant()V",at=@At("RETURN"),require=0,remap=false)
    private void aurelia$encounterReset(CallbackInfo ci){MatchStats.bossReset((LivingEntity)(Object)this);}
}
@Pseudo
@Mixin(targets="pvp.zulantitan.entity.ZulanTitanEntity", remap=false)
abstract class MatchZulanResetMixin {
    @Inject(method={"exitCombatToHome()V","resetToDormant()V"},at=@At("RETURN"),require=0,remap=false)
    private void aurelia$encounterReset(CallbackInfo ci){MatchStats.bossReset((LivingEntity)(Object)this);}
}