package pvp.pvpbattle.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.SpectateClient;

/**
 * 优先级 500，抢在 Epic Fight (默认 1000) 与原版 Camera.setup 之前接管附着观战相机；
 * 非附着观战状态立即返回，对正常战斗与自由飞行零侵入。
 */
@Mixin(value = Camera.class, priority = 500)
abstract class SpectateCameraMixin {
    @Inject(
        method = {
            "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
            "m_90575_(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V"
        },
        at = @At("HEAD"),
        cancellable = true,
        remap = false,
        require = 1
    )
    private void pvpbattle$setupSpectateCamera(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo ci) {
        if (SpectateClient.applyCameraSetup((Camera) (Object) this, level, entity, partialTick)) {
            ci.cancel();
        }
    }
}
