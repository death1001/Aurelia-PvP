package pvp.eclipseking.mixin;
import net.minecraft.world.entity.ai.attributes.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.eclipseking.CrownVitality;

/** Vanilla clamps MAX_HEALTH to 1024. Return the configured boss scale only for
 * the marked attribute instance; synced clients receive the same modifier. */
@Mixin(value=AttributeInstance.class,remap=false)
abstract class CrownMaximum {
 @Inject(method={"getValue()D","m_22135_()D"},at=@At("HEAD"),cancellable=true,require=1)
 private void eclipseking$max(CallbackInfoReturnable<Double> ci){
   AttributeInstance a=(AttributeInstance)(Object)this;
   if(a.getAttribute()!=Attributes.MAX_HEALTH)return;
   var duel=a.getModifier(CrownVitality.DUEL_ID);
   if(duel!=null && duel.getAmount()==100d){ci.setReturnValue(100d);return;}
   var token=a.getModifier(CrownVitality.ID);
   if(token!=null && token.getAmount()>0 && Double.isFinite(token.getAmount()))ci.setReturnValue(token.getAmount());
 }
}
