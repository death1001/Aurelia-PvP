package pvp.lumenstaff.client.mixin;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.lumenstaff.client.Motion;

@Mixin(HumanoidModel.class)
abstract class HumanoidHook {
    @org.spongepowered.asm.mixin.Unique private boolean lumenstaff$reset;
    @Inject(method={"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V","m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},at=@At("HEAD"),remap=false)
    private void lumenstaff$restore(LivingEntity owner,float stride,float speed,float age,float yaw,float pitch,CallbackInfo ci){
        if(lumenstaff$reset){
            HumanoidModel<?> m=(HumanoidModel<?>)(Object)this;
            m.head.zRot=m.body.zRot=0;
            lumenstaff$reset=false;
        }
    }
    @Inject(method={"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V","m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},at=@At("TAIL"),remap=false)
    private void lumenstaff$pose(LivingEntity owner,float stride,float speed,float age,float yaw,float pitch,CallbackInfo ci){
        lumenstaff$reset=owner instanceof net.minecraft.world.entity.player.Player p && pvp.lumenstaff.StaffHand.active(p);
        Motion.vanilla((HumanoidModel<?>)(Object)this,owner);
    }
}

