package pvp.pvpbattle.client.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.CombatReadability;
import pvp.pvpbattle.HitFrames;

/** Observer only: no redirect, no event mutation; compatible with King's setHealth redirect. */
@Mixin(value=Player.class,remap=false)
abstract class ActualDamageMixin {
    @Unique private HitFrames aurelia$frames;
    @Inject(method={"actuallyHurt","m_6475_"},at=@At("HEAD"))
    private void aurelia$begin(DamageSource source,float raw,CallbackInfo ci){
        if(!((Object)this instanceof ServerPlayer p))return;


        if(aurelia$frames==null)aurelia$frames=new HitFrames();
        aurelia$frames.enter(p.getHealth(),p.getAbsorptionAmount());
    }
    @Inject(method={"actuallyHurt","m_6475_"},at=@At("RETURN"))
    private void aurelia$end(DamageSource source,float raw,CallbackInfo ci){
        if(!((Object)this instanceof ServerPlayer p)||aurelia$frames==null||!aurelia$frames.open())return;
        var loss=aurelia$frames.exit(p.getHealth(),p.getAbsorptionAmount());CombatReadability.settled(p,source,loss.hp(),loss.shield());
    }
}
