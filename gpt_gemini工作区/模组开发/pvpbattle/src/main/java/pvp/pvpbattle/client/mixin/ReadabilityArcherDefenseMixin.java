package pvp.pvpbattle.client.mixin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.CombatReadability;

/** Observes only the classskills branch that actually canceled incoming damage. No damage/animation mutation. */
@Pseudo
@Mixin(targets="pvp.classskills.skills.ArcherSkills", remap=false)
abstract class ReadabilityArcherDefenseMixin {
    @Unique private static final ResourceLocation aurelia$ArcherDefenseId=new ResourceLocation("classskills","fall_protection");

    @Inject(method="onLivingHurt(Lnet/minecraftforge/event/entity/living/LivingHurtEvent;)V",
            slice=@Slice(from=@At(value="INVOKE",target="Lpvp/classskills/core/PvpCombatUtil;isFallImmune(Lnet/minecraft/server/level/ServerPlayer;)Z")),
            at=@At(value="INVOKE", target="Lnet/minecraftforge/event/entity/living/LivingHurtEvent;setCanceled(Z)V", shift=At.Shift.AFTER),
            require=0, remap=false)
    private void aurelia$ArcherDefense(LivingHurtEvent e, CallbackInfo ci) {
        if (e.isCanceled() && e.getAmount()>0 && e.getEntity() instanceof ServerPlayer target &&
                e.getSource().is(net.minecraft.world.damagesource.DamageTypes.FALL)) {
            try {
                CombatReadability.defensive(target,aurelia$ArcherDefenseId,CombatReadability.Result.IMMUNE);
            } catch (RuntimeException | LinkageError ex) {
                CombatReadability.failure(aurelia$ArcherDefenseId,ex);
            }
        }
    }
}