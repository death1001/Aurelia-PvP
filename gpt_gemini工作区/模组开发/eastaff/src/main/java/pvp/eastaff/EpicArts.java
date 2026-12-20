package pvp.eastaff;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.animation.AnimationManager.*;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

final class EpicArts {
    private static AnimationAccessor<ActionAnimation> rift,chains,crown;
    static void init(IEventBus bus){bus.addListener(EpicArts::register);}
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
}
