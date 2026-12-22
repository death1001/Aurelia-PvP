package pvp.crescentbow.client.mixin;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.crescentbow.client.Motion;

@Mixin(HumanoidModel.class)
abstract class HumanoidHook {
    @Inject(method={"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V","m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},at=@At("TAIL"),remap=false)
    private void crescentbow$pose(LivingEntity owner,float stride,float speed,float age,float yaw,float pitch,CallbackInfo ci){
        Motion.vanilla((HumanoidModel<?>)(Object)this,owner);
    }
}

