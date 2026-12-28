package pvp.eclipseking.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import pvp.eclipseking.KingCombat;

// Group requires exactly one final health setter in development AND production namespaces.
@Mixin(value=LivingEntity.class,remap=false)
abstract class KingMobDamageSettlement {
    @Group(name="eclipsekingHealth",min=1,max=1)
    @Redirect(method={"actuallyHurt","m_6475_"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"),require=0)
    private void eclipseking$official(LivingEntity target,float hp,DamageSource source,float raw){KingCombat.settleHealth(target,hp,source);}
    @Group(name="eclipsekingHealth",min=1,max=1)
    @Redirect(method={"actuallyHurt","m_6475_"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;m_21153_(F)V"),require=0)
    private void eclipseking$srg(LivingEntity target,float hp,DamageSource source,float raw){KingCombat.settleHealth(target,hp,source);}
}
