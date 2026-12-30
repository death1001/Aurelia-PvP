package pvp.pvpbattle.client.mixin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.CombatReadability;

/** Observes only the excalibur branch that actually canceled incoming damage. No damage/animation mutation. */
@Pseudo
@Mixin(targets="pvp.excalibur.Magic", remap=false)
abstract class ReadabilitySaberDefenseMixin {
    @Unique private static final ResourceLocation aurelia$SaberDefenseId=new ResourceLocation("excalibur","instinct_guard");

    @Inject(method="guard(Lnet/minecraftforge/event/entity/living/LivingAttackEvent;)V",
            at=@At(value="INVOKE", target="Lnet/minecraftforge/event/entity/living/LivingAttackEvent;setCanceled(Z)V", shift=At.Shift.AFTER),
            require=0, remap=false)
    private static void aurelia$SaberDefense(LivingAttackEvent e, CallbackInfo ci) {
        if (e.isCanceled() && e.getAmount()>0 && e.getEntity() instanceof ServerPlayer target) {
            try {
                CombatReadability.defensive(target,aurelia$SaberDefenseId,CombatReadability.Result.BLOCKED);
            } catch (RuntimeException | LinkageError ex) {
                CombatReadability.failure(aurelia$SaberDefenseId,ex);
            }
        }
    }
}