package pvp.lumenstaff.client.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.lumenstaff.client.Rig;

@Mixin(ItemInHandRenderer.class)
abstract class HandHook {
    @Inject(method={"renderItem","m_269530_"},at=@At("HEAD"),remap=false,cancellable=true)
    private void lumenstaff$hand(LivingEntity owner, ItemStack stack, ItemDisplayContext ctx, boolean left,
                               PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci){
        if(Rig.hand(owner,stack,ctx,left,pose,buffers,light)) ci.cancel();
    }
}
