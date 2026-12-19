package pvp.excalibur.compat;

import com.mojang.datafixers.util.Pair;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.joml.Quaternionf;
import pvp.excalibur.Motions.Clip;
import pvp.excalibur.Net;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.client.animation.Layer;
import yesman.epicfight.api.client.animation.property.ClientAnimationProperties;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Loaded only when the pinned optional Epic Fight provider is present. */
public final class EpicMotions {
    private static final float STRIKE=.5f;
    private static final Map<Clip,AnimationManager.AnimationAccessor<StaticAnimation>> clips=new EnumMap<>(Clip.class);
    private record Aim(float yaw,float pitch,int charge,int phase,int expires){}
    private static final Map<LivingEntity,Aim> SERVER_AIM=new WeakHashMap<>(), CLIENT_AIM=new WeakHashMap<>();
    private EpicMotions(){}
    public static void register(IEventBus bus){
        bus.addListener(EpicMotions::animations);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->EpicRender::register);
    }
    private static void animations(AnimationManager.AnimationRegistryEvent event){
        event.newBuilder("excalibur",builder->{
            add(builder,Clip.WIND,"wind_sweep");
            add(builder,Clip.GUARD,"avalon_guard");
            add(builder,Clip.RIPOSTE,"avalon_riposte");
            add(builder,Clip.LIGHT,"light_wave");
        });
    }
    private static void add(AnimationManager.AnimationBuilder builder,Clip kind,String name){
        clips.put(kind,builder.nextAccessor("biped/excalibur/"+name,a->{
            var animation=new StaticAnimation(.08f,false,a,Armatures.BIPED);
            animation.addProperty(ClientAnimationProperties.LAYER_TYPE,Layer.LayerType.COMPOSITE_LAYER);
            animation.addProperty(ClientAnimationProperties.PRIORITY,Layer.Priority.HIGHEST);
            if(kind==Clip.LIGHT){
                animation.addProperty(StaticAnimationProperty.PLAY_SPEED_MODIFIER,(anim,patch,speed,prev,t)->{
                    Aim aim=aim(patch.getOriginal());
                    return aim!=null&&aim.phase==1 ? 10f/aim.charge : speed;
                });
                animation.addProperty(StaticAnimationProperty.ELAPSED_TIME_MODIFIER,(anim,patch,speed,prev,t)->{
                    Aim aim=aim(patch.getOriginal());
                    if(aim==null)return Pair.of(prev,t);
                    // The cast frame always waits for Magic's authoritative release.
                    if(aim.phase==1)return Pair.of(Math.min(prev,STRIKE),Math.min(t,STRIKE));
                    if(prev<STRIKE)return Pair.of(STRIKE,STRIKE+.05f);
                    return Pair.of(prev,t);
                });
                animation.addProperty(StaticAnimationProperty.POSE_MODIFIER,(anim,pose,patch,time,partial)->{
                    Aim aim=aim(patch.getOriginal());
                    if(aim==null||!(patch instanceof PlayerPatch<?> player))return;
                    var torso=pose.get("Torso");
                    if(torso==null)return;
                    float model=Mth.rotLerp(partial,player.getYRotO(),player.getYRot());
                    // Correct only visual upper body; never rewrite camera, player yaw or root.
                    float weight=time<=.75f?1f:Mth.clamp((1.05f-time)/.30f,0,1);
                    float yaw=weight*Mth.wrapDegrees(model-aim.yaw);
                    torso.rotation().premul(new Quaternionf().rotationY(yaw*Mth.DEG_TO_RAD)
                        .rotateX(weight*aim.pitch*Mth.DEG_TO_RAD));
                });
            }
            return animation;
        }));
    }
    private static Aim aim(LivingEntity entity){
        var map=entity.level().isClientSide?CLIENT_AIM:SERVER_AIM;
        Aim a=map.get(entity);
        return a!=null&&entity.tickCount<=a.expires?a:null;
    }
    private static void store(Map<LivingEntity,Aim> map,LivingEntity e,float y,float x,int n,int phase){
        if(phase==0)map.remove(e);
        else map.put(e,new Aim(y,x,n,phase,e.tickCount+(phase==1?n+20:30)));
    }
    public static void aim(ServerPlayer p,float y,float x,int n,int phase){
        store(SERVER_AIM,p,y,x,n,phase);
        Net.tracking(p,new Net.Motion(p.getId(),y,x,n,phase));
    }
    public static void receiveAim(LivingEntity e,Net.Motion m){
        store(CLIENT_AIM,e,m.yaw(),m.pitch(),m.charge(),m.phase());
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
    public static void clearServer(){SERVER_AIM.clear();}
}
