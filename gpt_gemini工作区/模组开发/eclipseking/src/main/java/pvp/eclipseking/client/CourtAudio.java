package pvp.eclipseking.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import pvp.eclipseking.KingSync;

/** A finite low layer is owned by the cast UUID, never by the global sound category. */
final class CourtAudio {
    private static final Map<UUID,SimpleSoundInstance> breaths=new HashMap<>();
    private static final Map<UUID,String> swings=new HashMap<>();
    private static SimpleSoundInstance play(String cue,float volume,float pitch,Vec3 at){
        var source=new SimpleSoundInstance(ResourceLocation.parse("eclipseking:"+cue),SoundSource.PLAYERS,
            volume,pitch,SoundInstance.createUnseededRandom(),false,0,SoundInstance.Attenuation.LINEAR,at.x,at.y,at.z,false);
        Minecraft.getInstance().getSoundManager().play(source);
        return source;
    }
    static void update(Minecraft mc){
        breaths.entrySet().removeIf(entry->{
            if(mc.level!=null&&mc.player!=null&&mc.player.isAlive()){
                for(var v:KingSync.skills())if(entry.getKey().equals(v.id())&&pulling(v))return false;
            }
            mc.getSoundManager().stop(entry.getValue());
            return true;
        });
        if(mc.level==null||mc.player==null||!mc.player.isAlive()){swings.clear();return;}
        for(var v:KingSync.skills())if(pulling(v)&&RoyalVisuals.age(v)<=16&&!breaths.containsKey(v.id())
            &&mc.player.distanceToSqr(v.origin())<=256)
            breaths.put(v.id(),play("vortex_breath",.43f,1,v.origin()));
        if(net.minecraftforge.fml.ModList.get().isLoaded("epicfight"))Native.tick(mc);
    }
    private static boolean pulling(KingSync.SkillView v){
        return v.kind()==9&&RoyalVisuals.current(v)&&RoyalVisuals.age(v)>=14&&RoyalVisuals.age(v)<64&&v.end()<0;
    }
    private static final class Native {
        static void tick(Minecraft mc){
            swings.keySet().removeIf(id->mc.level.getPlayerByUUID(id)==null);
            for(var player:mc.level.players()){
                UUID id=player.getUUID();
                if(!KingSync.clientActive(id)||!player.isAlive()||player.isSpectator()||player.isInvisibleTo(mc.player)
                    ||player.distanceToSqr(mc.player)>256){swings.remove(id);continue;}
                var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(player,
                    yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
                if(patch==null||!patch.isEpicFightMode()){swings.remove(id);continue;}
                var anim=patch.getAnimator().getPlayerFor(null);
                var ref=anim.getRealAnimation();
                if(ref==null||!(ref.get() instanceof yesman.epicfight.api.animation.types.AttackAnimation attack)){
                    swings.remove(id);continue;
                }
                String cue=switch(attack.getRegistryName().getPath()){
                    case "biped/combat/longsword_auto1" -> "sweep_release";
                    case "biped/combat/longsword_auto2" -> "rise_release";
                    case "biped/combat/longsword_auto3" -> "slam_windup";
                    default -> null;
                };
                if(cue==null){swings.remove(id);continue;}
                if(anim.getElapsedTime()<anim.getPrevElapsedTime())swings.remove(id);
                if(!cue.equals(swings.put(id,cue))&&anim.getElapsedTime()<=attack.phases[0].contact)
                    play(cue,.4f,cue.equals("sweep_release")?1.22f:cue.equals("rise_release")?1.08f:.92f,player.position());
            }
        }
    }
}
