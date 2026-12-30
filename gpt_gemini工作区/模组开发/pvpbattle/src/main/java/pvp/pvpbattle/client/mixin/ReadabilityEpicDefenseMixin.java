package pvp.pvpbattle.client.mixin;

import java.lang.reflect.Method;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.pvpbattle.CombatReadability;

/**
 * Only final, positively-typed server outcomes. EF 20.14 translates unrelated cancels into
 * MISSED as well; interpreting that value, raw animation, or a generic cancel would lie.
 * ImpactGuard's partially tanked SUCCESS takes the ordinary damage path, not this one.
 * No EF compile-time dependency and no ShieldBlockEvent listener or damage-number packet.
 */
@Pseudo
@Mixin(targets="yesman.epicfight.world.entity.eventlistener.PlayerEventListener",remap=false)
abstract class ReadabilityEpicDefenseMixin {
    @Unique private static final ResourceLocation aurelia$guardId=new ResourceLocation("epicfight","guard");
    @Unique private static final ResourceLocation aurelia$evadeId=new ResourceLocation("epicfight","dodge");
    @Unique private static final Method[][] aurelia$readers=new Method[2][];
    @Unique private static final Object[] aurelia$types=new Object[2];
    @Unique private static final boolean[] aurelia$unavailable=new boolean[2];

    @Inject(method="triggerEvents(Lyesman/epicfight/world/entity/eventlistener/PlayerEventListener$EventType;Lyesman/epicfight/world/entity/eventlistener/DetachablePlayerEvent;)Z",
            at=@At("RETURN"),require=0,remap=false)
    private void aurelia$observeDefense(@Coerce Object type,@Coerce Object event,CallbackInfoReturnable<Boolean> outcome) {
        if (event==null || type==null) return;
        Class<?> eventClass=event.getClass();
        String name=eventClass.getName();
        int slot;
        if(name.equals("yesman.epicfight.world.entity.eventlistener.TakeDamageEvent$Attack")) {
            if(!Boolean.TRUE.equals(outcome.getReturnValue())) return;
            slot=0;
        } else if(name.equals("yesman.epicfight.world.entity.eventlistener.DodgeSuccessEvent")) {
            slot=1;
        } else return;
        if(aurelia$unavailable[slot])return;
        ResourceLocation skill=slot==0?aurelia$guardId:aurelia$evadeId;
        try {
            Method[] read=aurelia$readers[slot];
            if(read==null) {
                Method patch=eventClass.getMethod("getPlayerPatch");
                Method original=patch.getReturnType().getMethod("getOriginal");
                aurelia$types[slot]=type.getClass().getField(slot==0?"TAKE_DAMAGE_EVENT_ATTACK":"DODGE_SUCCESS_EVENT").get(null);
                aurelia$readers[slot]=read=slot==0?
                        new Method[]{patch,original,eventClass.getMethod("isCanceled"),eventClass.getMethod("getResult"),eventClass.getMethod("getDamage")}:
                        new Method[]{patch,original};
            }
            if(type!=aurelia$types[slot])return;
            if(slot==0 && (!Boolean.TRUE.equals(read[2].invoke(event)) ||
                    !(read[3].invoke(event) instanceof Enum<?> reason) || !reason.name().equals("BLOCKED") ||
                    !(read[4].invoke(event) instanceof Number amount) || !(amount.floatValue()>0))) return;
            Object playerPatch=read[0].invoke(event);
            if(playerPatch!=null && read[1].invoke(playerPatch) instanceof ServerPlayer player)
                CombatReadability.defensive(player,skill,slot==0?CombatReadability.Result.BLOCKED:CombatReadability.Result.DODGED);
        } catch(ReflectiveOperationException | RuntimeException | LinkageError ex) {
            aurelia$unavailable[slot]=true;
            CombatReadability.failure(skill,ex);
        }
    }
}