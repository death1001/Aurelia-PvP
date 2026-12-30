package pvp.pvpbattle.client.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.*;

@Mixin(value=LivingEntity.class,remap=false)
abstract class ActualLivingDamageMixin {
    @Unique private HitFrames aurelia$settlementFrames;
    @Inject(method={"actuallyHurt","m_6475_"},at=@At("HEAD"))
    private void aurelia$beginFrame(DamageSource source,float raw,CallbackInfo ci){
        var self=(LivingEntity)(Object)this;
        if(!(self.level() instanceof ServerLevel)||self instanceof Player)return;
        if(aurelia$settlementFrames==null)aurelia$settlementFrames=new HitFrames();
        aurelia$settlementFrames.enter(self.getHealth(),self.getAbsorptionAmount());
    }
    @Inject(method={"actuallyHurt","m_6475_"},at=@At("RETURN"))
    private void aurelia$endFrame(DamageSource source,float raw,CallbackInfo ci){
        var self=(LivingEntity)(Object)this;
        if(!(self.level() instanceof ServerLevel)||self instanceof Player||aurelia$settlementFrames==null||!aurelia$settlementFrames.open())return;
        var loss=aurelia$settlementFrames.exit(self.getHealth(),self.getAbsorptionAmount());
        CombatReadability.settled(self,source,loss.hp(),loss.shield());
    }
}
