package pvp.pvpbattle.client.mixin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.CombatReadability;

/** Observes only the captainamerica branch that actually canceled incoming damage. No damage/animation mutation. */
@Pseudo
@Mixin(targets="pvp.captainamerica.ability.ShieldSkills", remap=false)
abstract class ReadabilityShieldWallDefenseMixin {
    @Unique private static final ResourceLocation aurelia$ShieldWallDefenseId=new ResourceLocation("captainamerica","shield_wall");

    @Inject(method="onWallHurt(Lnet/minecraftforge/event/entity/living/LivingHurtEvent;)V",
            at=@At(value="INVOKE", target="Lnet/minecraftforge/event/entity/living/LivingHurtEvent;setCanceled(Z)V", shift=At.Shift.AFTER),
            require=0, remap=false)
    private static void aurelia$ShieldWallDefense(LivingHurtEvent e, CallbackInfo ci) {
        if (e.isCanceled() && e.getAmount()>0 && e.getEntity() instanceof ServerPlayer target &&
                e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile) {
            try {
                CombatReadability.defensive(target,aurelia$ShieldWallDefenseId,CombatReadability.Result.BLOCKED);
            } catch (RuntimeException | LinkageError ex) {
                CombatReadability.failure(aurelia$ShieldWallDefenseId,ex);
            }
        }
    }
}