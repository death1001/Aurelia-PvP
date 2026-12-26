package pvp.pvpbattle.client.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.SpectateClient;

/**
 * 优先级 500，在附着观战期间接管鼠标增量并驱动 360° 背后环视镜头，
 * 避免与 Epic Fight 的 MixinMouseHandler 冲突；非附着态立即返回。
 */
@Mixin(value = MouseHandler.class, priority = 500)
abstract class SpectateMouseMixin {
    @Inject(
        method = {"turnPlayer()V", "m_91523_()V"},
        at = @At("HEAD"),
        cancellable = true,
        remap = false,
        require = 1
    )
    private void pvpbattle$turnSpectateCamera(CallbackInfo ci) {
        if (SpectateClient.handleMouseTurn((MouseHandler) (Object) this)) {
            ci.cancel();
        }
    }
}
