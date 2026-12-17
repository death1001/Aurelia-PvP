package battleblockguard.mixin;

import battleblockguard.Guard;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch", remap=false)
abstract class AttackPreferenceMixin {
    // After vanilla-mode, entity and lock-on checks, before work preference.
    @Inject(method="canPlayAttackAnimation()Z", cancellable=true, require=0,
        at=@At(value="FIELD", target="Lyesman/epicfight/config/ClientConfig;preferenceWork:Lyesman/epicfight/config/ClientConfig$PreferenceWork;"))
    private void allowBlockAttack(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK
                && Guard.blocks(mc.player)) cir.setReturnValue(true);
    }
}
