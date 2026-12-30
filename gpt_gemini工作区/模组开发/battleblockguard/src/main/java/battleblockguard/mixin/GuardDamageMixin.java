package battleblockguard.mixin;
import battleblockguard.GuardServer;
import java.util.ArrayDeque;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Actual shield/health settle only; no attack-event cancellation or new damage source. */
@Mixin(value=Player.class,remap=false)
abstract class GuardDamageMixin {
    @Unique private ArrayDeque<float[]> aurelia$guardFrames;
    @Inject(method={"actuallyHurt","m_6475_"},at=@At("HEAD"))
    private void aurelia$start(DamageSource source,float damage,CallbackInfo ci){
        if(!((Object)this instanceof ServerPlayer p))return;
        if(aurelia$guardFrames==null)aurelia$guardFrames=new ArrayDeque<>();
        aurelia$guardFrames.push(new float[]{p.getHealth(),p.getAbsorptionAmount(),0,0,0});
    }
    // Third store of amount: after Forge onLivingHurt, armor and magic reductions, before absorption.
    @ModifyVariable(method={"actuallyHurt","m_6475_"},at=@At(value="STORE",ordinal=2),ordinal=0,argsOnly=true)
    private float aurelia$mitigate(float amount,DamageSource source,float original){
        if(!((Object)this instanceof ServerPlayer p)||aurelia$guardFrames==null||aurelia$guardFrames.isEmpty())return amount;
        float f=GuardServer.qualifyingReduction(p,source,amount);aurelia$guardFrames.peek()[4]=f;
        return amount*(1-f);
    }
    @Inject(method={"actuallyHurt","m_6475_"},at=@At("RETURN"))
    private void aurelia$finish(DamageSource source,float original,CallbackInfo ci){
        if(!((Object)this instanceof ServerPlayer p)||aurelia$guardFrames==null||aurelia$guardFrames.isEmpty())return;
        var frame=aurelia$guardFrames.pop();float hp=frame[0]-p.getHealth(),gold=frame[1]-p.getAbsorptionAmount();
        if(!aurelia$guardFrames.isEmpty()){aurelia$guardFrames.peek()[2]+=hp;aurelia$guardFrames.peek()[3]+=gold;}
        GuardServer.settled(p,frame[4],Math.max(0,hp-frame[2]),Math.max(0,gold-frame[3]));
    }
}
