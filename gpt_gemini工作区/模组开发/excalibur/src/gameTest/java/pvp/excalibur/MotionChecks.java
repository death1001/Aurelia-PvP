package pvp.excalibur;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import pvp.excalibur.compat.EpicMotions;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.api.asset.JsonAssetLoader;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.gameasset.Armatures;

/** Test-only checks for actual, registered Epic Fight server animator states. */
final class MotionChecks {
    private MotionChecks(){}
    static void clip(WorldChecks.Fixture f,ServerPlayer p,Motions.Clip expected){
        if(ModList.get().isLoaded("epicfight")) Epic.clip(f,p,expected);
    }
    static void stopped(WorldChecks.Fixture f,ServerPlayer p){
        if(ModList.get().isLoaded("epicfight")) Epic.stopped(f,p);
    }
    private static class Epic {
        static void clip(WorldChecks.Fixture f,ServerPlayer p,Motions.Clip expected){
            WorldChecks.check(f,EpicMotions.playing(p,expected),"native current animation "+expected);
            var animator=EpicFightCapabilities.getServerPlayerPatchAsOptional(p).orElseThrow().getServerAnimator();
            var nativeAnimation=animator.getPlayerFor(null).getRealAnimation().get();
            // Dedicated Epic Fight intentionally discards unused render joints in its live
            // animation clip. Use its full skeletal asset parser to verify the client basis.
            var loc=nativeAnimation.getLocation();
            var pose=new JsonAssetLoader(AnimationManager.getAnimationResourceManager(),loc)
                .loadAnimationClip(Armatures.BIPED.get());
            WorldChecks.check(f,pose.hasJointTransform("Hand_R")&&pose.hasJointTransform("Torso")
                &&!pose.hasJointTransform("Root")&&pose.getClipTime()>=.5f,"loaded skeletal tracks in "+expected+", no root motion");
            var up=pose.getPoseInTime(0).get("Torso").rotation().transform(new org.joml.Vector3f(0,1,0));
            WorldChecks.check(f,up.y>.94f,"first-track coordinate conversion preserves torso up for "+expected);
        }
        static void stopped(WorldChecks.Fixture f,ServerPlayer p){
            WorldChecks.check(f,!EpicMotions.playing(p,Motions.Clip.LIGHT),"native LIGHT stopped after held-weapon change");
        }
    }
}
