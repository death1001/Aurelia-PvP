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

/** Observes only the eclipseking branch that actually canceled incoming damage. No damage/animation mutation. */
@Pseudo
@Mixin(targets="pvp.eclipseking.KingCombat", remap=false)
abstract class ReadabilityKingImmunityMixin {
    @Unique private static final ResourceLocation aurelia$KingImmunityId=new ResourceLocation("eclipseking","royal_immunity");

    @Inject(method="immune(Lnet/minecraftforge/event/entity/living/LivingAttackEvent;)V",
            at=@At(value="INVOKE", target="Lnet/minecraftforge/event/entity/living/LivingAttackEvent;setCanceled(Z)V", shift=At.Shift.AFTER),
            require=0, remap=false)
    private static void aurelia$KingImmunity(LivingAttackEvent e, CallbackInfo ci) {
        if (e.isCanceled() && e.getAmount()>0 && e.getEntity() instanceof ServerPlayer target &&
                (e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || e.getSource().is(net.minecraft.world.damagesource.DamageTypes.FALL))) {
            try {
                CombatReadability.defensive(target,aurelia$KingImmunityId,CombatReadability.Result.IMMUNE);
            } catch (RuntimeException | LinkageError ex) {
                CombatReadability.failure(aurelia$KingImmunityId,ex);
            }
        }
    }
}