package pvp.pvpbattle.client.mixin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.Recap;
@Mixin(value=ServerPlayer.class,remap=false)
abstract class ActualDeathMixin {
    @Inject(method={"die","m_6667_"},at=@At("TAIL"))
    private void aurelia$dead(DamageSource src,CallbackInfo ci){var p=(ServerPlayer)(Object)this;pvp.pvpbattle.MatchStats.commitDeath(p);if(p.getHealth()<=0)pvp.pvpbattle.HolyBell.confirmPlayerDeath(p);Recap.commit(p);}
}