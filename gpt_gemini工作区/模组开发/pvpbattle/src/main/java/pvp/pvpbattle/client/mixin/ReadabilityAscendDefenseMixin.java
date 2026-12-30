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

/** Observes only the saiyan branch that actually canceled incoming damage. No damage/animation mutation. */
@Pseudo
@Mixin(targets="pvp.saiyan.ability.SaiyanCombatEvents", remap=false)
abstract class ReadabilityAscendDefenseMixin {
    @Unique private static final ResourceLocation aurelia$AscendDefenseId=new ResourceLocation("saiyan","ascension_protection");

    @Inject(method="onLivingHurt(Lnet/minecraftforge/event/entity/living/LivingHurtEvent;)V",
            slice=@Slice(from=@At(value="FIELD",target="Lpvp/saiyan/ability/SaiyanPlayerData;ascendProtectEndTick:J",opcode=org.objectweb.asm.Opcodes.GETFIELD)),
            at=@At(value="INVOKE", target="Lnet/minecraftforge/event/entity/living/LivingHurtEvent;setCanceled(Z)V", shift=At.Shift.AFTER),
            require=0, remap=false)
    private static void aurelia$AscendDefense(LivingHurtEvent e, CallbackInfo ci) {
        if (e.isCanceled() && e.getAmount()>0 && e.getEntity() instanceof ServerPlayer target) {
            try {
                CombatReadability.defensive(target,aurelia$AscendDefenseId,CombatReadability.Result.IMMUNE);
            } catch (RuntimeException | LinkageError ex) {
                CombatReadability.failure(aurelia$AscendDefenseId,ex);
            }
        }
    }
}