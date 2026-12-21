package pvp.guandao.compat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import pvp.guandao.Motions.Clip;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.client.animation.Layer;
import yesman.epicfight.api.client.animation.property.ClientAnimationProperties;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import java.util.EnumMap;
import java.util.Map;

/** Loaded only when the pinned optional Epic Fight provider is present. */
public final class EpicMotions {
    private static final Map<Clip,AnimationManager.AnimationAccessor<StaticAnimation>> clips=new EnumMap<>(Clip.class);
    private EpicMotions(){}
    public static void register(IEventBus bus){
        bus.addListener(EpicMotions::animations);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->EpicRender::register);
    }
    private static void animations(AnimationManager.AnimationRegistryEvent event){
        event.newBuilder("guandao",builder->{
            for(var clip:Clip.values())add(builder,clip,clip.name().toLowerCase(java.util.Locale.ROOT));
        });
    }
    private static void add(AnimationManager.AnimationBuilder builder,Clip kind,String name){
        clips.put(kind,builder.nextAccessor("biped/guandao/"+name,a->{
            var animation=new StaticAnimation(.08f,false,a,Armatures.BIPED);
            animation.addProperty(ClientAnimationProperties.LAYER_TYPE,Layer.LayerType.COMPOSITE_LAYER);
            animation.addProperty(ClientAnimationProperties.PRIORITY,Layer.Priority.HIGHEST);
            if(kind==Clip.CLEAVE){
                animation.addProperty(yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty.POSE_MODIFIER,
                    (anim,pose,patch,time,partial)->{
                        if(!patch.getOriginal().level().isClientSide||!(patch instanceof PlayerPatch<?> player))return;
                        var torso=pose.get("Torso");
                        if(torso==null)return;
                        float current=net.minecraft.util.Mth.rotLerp(partial,player.getYRotO(),player.getYRot());
                        float target=pvp.guandao.client.Dragons.lockedYaw(player.getOriginal().getId(),current);
                        float correction=net.minecraft.util.Mth.wrapDegrees(current-target);
                        float fade=net.minecraft.util.Mth.clamp((1.8f-time)/.4f,0,1);
                        torso.rotation().premul(new org.joml.Quaternionf().rotationY(correction*fade*net.minecraft.util.Mth.DEG_TO_RAD));
                    });
            }
            return animation;
        }));
    }
    public static boolean play(ServerPlayer p,Clip c){
        var patch=EpicFightCapabilities.getServerPlayerPatchAsOptional(p);
        var a=clips.get(c);
        if(a==null||patch.isEmpty())return false;
        patch.get().playAnimationInstantly(a);
        return true;
    }
    public static boolean playing(ServerPlayer p,Clip c){
        var patch=EpicFightCapabilities.getServerPlayerPatchAsOptional(p);
        var a=clips.get(c);
        return a!=null&&patch.isPresent()&&patch.get().getServerAnimator().getPlayer(a)
            .filter(ap->ap.getRealAnimation()==a&&!ap.isEnd()).isPresent();
    }
    public static void stop(ServerPlayer p,Clip c){
        var a=clips.get(c);
        if(a!=null)EpicFightCapabilities.getServerPlayerPatchAsOptional(p).ifPresent(patch->patch.stopPlaying(a));
    }
    static boolean animating(PlayerPatch<?> p){
        var animator=p.getAnimator();
        return clips.values().stream().anyMatch(a->animator.getPlayer(a)
            .filter(ap->ap.getRealAnimation()==a&&!ap.isEnd()).isPresent());
    }
}
