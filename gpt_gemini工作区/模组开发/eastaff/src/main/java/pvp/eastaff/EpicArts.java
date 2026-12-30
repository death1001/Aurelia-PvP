package pvp.eastaff;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.animation.AnimationManager.*;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.effect.EpicFightMobEffects;

final class EpicArts {
    private static AnimationAccessor<ActionAnimation> rift,chains,crown;
    static void init(IEventBus bus){bus.addListener(EpicArts::register);net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(EpicArts::bindServer);}
    private static final java.util.UUID KEY=java.util.UUID.fromString("5316437c-0552-493f-b31c-8b82ab577d44");
    private static final java.util.Set<ServerPlayerPatch> bound=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    static void bindServer(net.minecraftforge.event.TickEvent.PlayerTickEvent e){
        if(e.phase!=net.minecraftforge.event.TickEvent.Phase.START || !(e.player instanceof ServerPlayer p) || !Ea.holding(p))return;
        var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
        if(patch==null||!bound.add(patch))return;
        // AttackAnimation.end emits this server-only event only for completed, not cancelled clips.
        patch.getEventListener().addEventListener(yesman.epicfight.world.entity.eventlistener.PlayerEventListener.EventType.ATTACK_ANIMATION_END_EVENT,KEY,ev->{
            if(!Ea.holding(p)||p.isPassenger()||!patch.isEpicFightMode())return;
            var moves=patch.getHoldingItemCapability(net.minecraft.world.InteractionHand.MAIN_HAND).getAutoAttackMotion(patch);
            // BasicAttack stores ground combo, dash, aerial in this order.
            if(moves!=null && moves.size()>=3 && moves.get(moves.size()-3)==ev.getAnimation()) GateSword.volley(p);
        });
    }
    private static void register(AnimationRegistryEvent event){
        event.newBuilder("eastaff",b->{
            rift=b.nextAccessor("rift",a->new ActionAnimation(.08f,a,Armatures.BIPED));
            chains=b.nextAccessor("chains",a->new ActionAnimation(.08f,a,Armatures.BIPED));
            crown=b.nextAccessor("crown",a->new ActionAnimation(.12f,a,Armatures.BIPED));
        });
    }
    static void play(ServerPlayer player,int slot){
        var patch=EpicFightCapabilities.getEntityPatch(player,ServerPlayerPatch.class);
        if(patch!=null && rift!=null)
            patch.playAnimationSynchronized(slot==1?rift:slot==2?chains:crown,0f);
    }
    static void superArmor(ServerPlayer player){
        var effect=EpicFightMobEffects.STUN_IMMUNITY.get();
        if(effect!=null)player.addEffect(new MobEffectInstance(effect,6,0,false,false,false));
    }
}
