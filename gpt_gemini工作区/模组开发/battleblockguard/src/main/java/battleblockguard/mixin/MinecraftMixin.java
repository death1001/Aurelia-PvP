package battleblockguard.mixin;

import battleblockguard.Guard;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=Minecraft.class, priority=1100)
abstract class MinecraftMixin {
    @Unique
    private boolean battleblockguard$stop(boolean tick) {
        Minecraft mc = (Minecraft)(Object)this;
        boolean active = mc.gameMode != null && mc.gameMode.isDestroying();
        boolean block = !tick && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        if ((!active && !block) || !Guard.blocks(mc.player)) return false;
        if (active) mc.gameMode.stopDestroyBlock();
        return block;
    }

    @Inject(method={"tick", "m_91398_"}, at=@At("HEAD"), remap=false)
    private void clearOldProgress(CallbackInfo ci) {
        battleblockguard$stop(true);
    }

    @Inject(method={"startAttack", "m_202354_"}, at=@At("HEAD"), cancellable=true, remap=false)
    private void guardClick(CallbackInfoReturnable<Boolean> cir) {
        if (battleblockguard$stop(false)) cir.setReturnValue(false);
    }

    @Inject(method={"continueAttack", "m_91386_"}, at=@At("HEAD"), cancellable=true, remap=false)
    private void guardHold(boolean leftClick, CallbackInfo ci) {
        if (leftClick && battleblockguard$stop(false)) ci.cancel();
    }
}
