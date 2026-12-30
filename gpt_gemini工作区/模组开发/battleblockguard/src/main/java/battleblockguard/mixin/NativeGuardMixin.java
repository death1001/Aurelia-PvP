package battleblockguard.mixin;
import battleblockguard.GuardApi;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.world.entity.eventlistener.TakeDamageEvent;

/** Disable vanilla EF guard/advanced variants only for explicitly supported replacement items. */
@Pseudo @Mixin(targets="yesman.epicfight.skill.guard.GuardSkill",remap=false)
abstract class NativeGuardMixin {
    @Inject(method="canExecute",at=@At("HEAD"),cancellable=true,require=0)
    private void aurelia$oldGuardStart(SkillContainer container,CallbackInfoReturnable<Boolean> cir){
        if(GuardApi.profile(container.getExecutor().getOriginal())!=null)cir.setReturnValue(false);
    }
    @Inject(method="lambda$onInitiate$16",at=@At("HEAD"),cancellable=true,require=0)
    private void aurelia$oldGuardDamage(SkillContainer container,TakeDamageEvent.Attack event,CallbackInfo ci){
        if(GuardApi.profile(event.getPlayerPatch().getOriginal())!=null)ci.cancel();
    }
}

