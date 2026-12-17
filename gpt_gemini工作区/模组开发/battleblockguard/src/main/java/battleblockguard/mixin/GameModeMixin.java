package battleblockguard.mixin;

import battleblockguard.Guard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(MultiPlayerGameMode.class)
abstract class GameModeMixin {
    @Inject(method={"startDestroyBlock", "m_105269_", "continueDestroyBlock", "m_105283_"},
            at=@At("HEAD"), cancellable=true, remap=false, require=2)
    private void guardMining(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (Guard.blocks(Minecraft.getInstance().player)) {
            MultiPlayerGameMode mode = (MultiPlayerGameMode)(Object)this;
            if (mode.isDestroying()) mode.stopDestroyBlock();
            cir.setReturnValue(false);
        }
    }
}
