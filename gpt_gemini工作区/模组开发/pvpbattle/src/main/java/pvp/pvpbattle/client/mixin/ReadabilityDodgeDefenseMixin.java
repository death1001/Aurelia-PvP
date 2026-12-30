package pvp.pvpbattle.client.mixin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.CombatReadability;

/** Observes only the aureliadodge branch that actually canceled incoming damage. No damage/animation mutation. */
@Pseudo
@Mixin(targets="pvp.dodge.Server", remap=false)
abstract class ReadabilityDodgeDefenseMixin {
    @Unique private static final ResourceLocation aurelia$DodgeDefenseId=new ResourceLocation("aureliadodge","directional_dodge");

    @Inject(method="attack(Lnet/minecraftforge/event/entity/living/LivingAttackEvent;)V",
            slice=@Slice(from=@At(value="INVOKE",target="Lpvp/dodge/Server;canDodge(Lnet/minecraft/world/damagesource/DamageSource;)Z")),
            at=@At(value="INVOKE", target="Lnet/minecraftforge/event/entity/living/LivingAttackEvent;setCanceled(Z)V", shift=At.Shift.AFTER),
            require=0, remap=false)
    private static void aurelia$DodgeDefense(LivingAttackEvent e, CallbackInfo ci) {
        if (e.isCanceled() && e.getAmount()>0 && e.getEntity() instanceof ServerPlayer target) {
            try {
                CombatReadability.defensive(target,aurelia$DodgeDefenseId,CombatReadability.Result.DODGED);
            } catch (RuntimeException | LinkageError ex) {
                CombatReadability.failure(aurelia$DodgeDefenseId,ex);
            }
        }
    }
}