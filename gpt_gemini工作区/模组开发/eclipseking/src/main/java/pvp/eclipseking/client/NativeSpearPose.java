package pvp.eclipseking.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pvp.eclipseking.RoyalPolearm;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtils;
import java.util.HashMap;
import java.util.Map;

/**
 * Take the actual interpolated EF humanoid pose (including its action layer) rather than
 * playing a second approximation. Strip each source bind transform before differencing
 * rotations at the target skeleton's parents. This retains the artist's three-block limb
 * lengths, and the same frame drives skin, emissive trim and the physical grip. No packets.
 */
final class NativeSpearPose {
    private static final String[][] JOINTS={
        {"body","Chest",""}, {"head","Head","Chest"},
        {"arm_r","Arm_R","Chest"},{"elbow_r","Hand_R","Arm_R"},{"hand_r","Hand_R","Hand_R"},
        {"arm_l","Arm_L","Chest"},{"elbow_l","Hand_L","Arm_L"},{"hand_l","Hand_L","Hand_L"},
        // Unlike the swapped arms, the baked right leg is at -X (native left).
        {"leg_r","Thigh_L",""},{"knee_r","Leg_L","Thigh_L"},{"foot_r","Leg_L","Leg_L"},
        {"leg_l","Thigh_R",""},{"knee_l","Leg_R","Thigh_R"},{"foot_l","Leg_R","Leg_R"}
    };
    final Map<String,Quaternionf> local=new HashMap<>();
    final Vector3f firstRotation=new Vector3f();
    final Vector3f firstOffset=new Vector3f();
    float yaw;
    float pelvisLift;
    boolean locomotion;
    static NativeSpearPose read(AbstractClientPlayer p,float pt,KingPose pose){
        if(pose==null || pose.down() || KingMotion.kind(pose)!=0 || !net.minecraftforge.fml.ModList.get().isLoaded("epicfight"))return null;
        var key=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(p.getMainHandItem().getItem());
        return key!=null && key.getNamespace().equals("eclipseking") && key.getPath().equals("halberd")?Sampler.frame(p,pt):null;
    }
    // Optional integration; outer class has no method signatures referencing Epic Fight.
    static final class Sampler {
        static NativeSpearPose frame(AbstractClientPlayer p,float dt){
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(p,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
            if(patch==null)return null;
            // Native locomotion is usable outside combat mode. Never replace legacy noncombat actions.
            if(!patch.isEpicFightMode() && !p.onGround())return null;
            yesman.epicfight.api.model.Armature arm=patch.getArmature();
            for(String[] row:JOINTS)if(!arm.hasJoint(row[1]))return null;
            if(!arm.hasJoint("Tool_R"))return null;
            var pose=patch.getAnimator().getPose(dt);var deform=arm.getPoseAsTransformMatrix(pose,true);
            NativeSpearPose result=new NativeSpearPose();
            result.yaw=patch.isEpicFightMode()?Mth.rotLerp(dt,patch.getYRotO(),patch.getYRot()):Mth.rotLerp(dt,p.yBodyRotO,p.yBodyRot);
            var player=patch.getAnimator().getPlayerFor(null);
            var real=player.getRealAnimation();
            result.locomotion=real!=null && real.get().getRegistryName().getPath().contains("/living/");
            // Keep the pelvic displacement of the actual interpolated native animation.
            // EF already applies actual horizontal movement; never add it again.
            if(result.locomotion && arm.hasJoint("Root")){
                var root=arm.searchJointByName("Root");
                var bound=arm.getBoundTransformFor(pose,root);
                var rest=arm.getBoundTransformFor(yesman.epicfight.api.animation.Pose.EMPTY_POSE,root);
                float scale=1.125f/Math.max(.35f,Math.abs(rest.m31));
                result.pelvisLift=Mth.clamp((bound.m31-rest.m31)*scale,-.30f,.30f);
            }
            for(String[] row:JOINTS){
                var q=deform[arm.searchJointByName(row[1]).getId()].toQuaternion().normalize();
                if(!row[2].isEmpty()){
                    var parent=deform[arm.searchJointByName(row[2]).getId()].toQuaternion().normalize();
                    q=parent.conjugate().mul(q);
                }
                result.local.put(row[0],q);
            }
            // Epic Fight's spear collider extends down Tool_R local -Z. Our OBJ shaft is +Y.
            // Convert from the tool's animated absolute basis to the hand_r's rest-relative basis.
            var tool=arm.getBoundTransformFor(pose,arm.searchJointByName("Tool_R"));
            var hand=deform[arm.searchJointByName("Hand_R").getId()].toQuaternion().normalize();
            var orientation=tool.toQuaternion().normalize().rotateX(-(float)Math.PI/2);
            result.local.put("red_grip",new Quaternionf(hand).conjugate().mul(orientation));
            hand.getEulerAnglesXYZ(result.firstRotation);
            result.firstOffset.set(Mth.clamp(tool.m30-.32f,-.6f,.6f),Mth.clamp(tool.m31-.9f,-.55f,.55f),Mth.clamp(tool.m32,-.75f,.55f));
            return result;
        }
    }
    boolean apply(PoseStack stack,GeoBone bone){
        if(bone.getName().equals("root") && locomotion) {
            stack.translate(0,pelvisLift,0);
            return true;
        }
        var q=local.get(bone.getName());if(q==null)return false;
        if(bone.getName().equals("arm_r"))stack.translate(18/16d,0,0);
        if(bone.getName().equals("arm_l"))stack.translate(-18/16d,0,0);
        RenderUtils.translateToPivotPoint(stack,bone);stack.mulPose(q);RenderUtils.translateAwayFromPivotPoint(stack,bone);
        return true;
    }
    void first(PoseStack stack){
        // Restrained real tool motion; never drive the player's camera or turn the image upside down.
        stack.translate(firstOffset.x*.22f,firstOffset.y*.18f,firstOffset.z*.22f);
        stack.mulPose(new Quaternionf().rotationXYZ(Mth.clamp(firstRotation.x,-1.7f,1.7f)*.34f,
            Mth.clamp(firstRotation.y,-1.4f,1.4f)*.32f,Mth.clamp(firstRotation.z,-1.7f,1.7f)*.22f));
    }
}
