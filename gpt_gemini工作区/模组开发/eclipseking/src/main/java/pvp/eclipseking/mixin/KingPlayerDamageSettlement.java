package pvp.eclipseking.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import pvp.eclipseking.KingCombat;

// Group requires exactly one final health setter in development AND production namespaces.
@Mixin(value=Player.class,remap=false)
abstract class KingPlayerDamageSettlement {
    @Group(name="eclipsekingHealth",min=1,max=1)
    @Redirect(method={"actuallyHurt","m_6475_"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;setHealth(F)V"),require=0)
    private void eclipseking$official(Player target,float hp,DamageSource source,float raw){KingCombat.settleHealth(target,hp,source);}
    @Group(name="eclipsekingHealth",min=1,max=1)
    @Redirect(method={"actuallyHurt","m_6475_"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;m_21153_(F)V"),require=0)
    private void eclipseking$srg(Player target,float hp,DamageSource source,float raw){KingCombat.settleHealth(target,hp,source);}
}
