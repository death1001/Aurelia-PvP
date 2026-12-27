package pvp.eclipseking.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import pvp.eclipseking.KingCombat;

@Mixin(value=LivingEntity.class,remap=false)
abstract class KingHealth {
    @ModifyVariable(method={"setHealth","m_21153_"},at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float eclipseking$project(float hp) {
        return (Object)this instanceof ServerPlayer p ? KingCombat.project(p,hp) : hp;
    }
}
