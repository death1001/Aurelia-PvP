package battleblockguard.mixin;
import battleblockguard.GuardApi;
import battleblockguard.client.GuardClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lumenstaff left mouse is owned by guard, not Epic Fight's independent basic-attack polling. */
@Pseudo @Mixin(targets="yesman.epicfight.client.events.engine.ControlEngine",remap=false)
abstract class GuardControlMixin {
    @Inject(method="maybeAttack",at=@At("HEAD"),cancellable=true,require=0)
    private void aurelia$left(CallbackInfo ci){
        var m=Minecraft.getInstance();var p=GuardApi.profile(m.player);if(p==null)return;
        if(p.button()==GuardApi.Button.LEFT){ci.cancel();}
        else if(m.options.keyAttack.isDown()&&GuardClient.input(m.player))GuardClient.cancelForAction();
    }
}
