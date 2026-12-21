package pvp.guandao.client.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.guandao.client.BladeEffects;

@Mixin(ItemInHandRenderer.class)
abstract class BladeHook {
    @Inject(method={"renderItem","m_269530_"},at=@At("RETURN"),remap=false)
    private void guandao$hand(LivingEntity owner, ItemStack stack, ItemDisplayContext ctx, boolean left,
                               PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci){
        BladeEffects.hand(owner,stack,ctx,left,pose,buffers);
    }
}
