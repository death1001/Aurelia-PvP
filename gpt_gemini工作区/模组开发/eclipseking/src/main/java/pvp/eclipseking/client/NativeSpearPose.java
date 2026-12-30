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
 * rotations at the target skeleton's parents. This retains the artist's original authored limb
 * proportions; KingScale applies the final normal-player size. One frame drives skin, emissive trim and grip. No packets.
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
    int cut;
    float elapsed,contact;
    float yaw;
    float pelvisLift;
    boolean locomotion;
    // 0 = original two-hand contact, 1 = completely native sprint arm action.
    float sprintBlend;
    final Vector3f shoulderR=new Vector3f(),shoulderL=new Vector3f();
    private static final Map<AbstractClientPlayer,Blend> blends=new java.util.WeakHashMap<>();
    private static final class Blend { float tick,weight; }
    private static float blend(AbstractClientPlayer p,float dt,boolean wantsRun){
        float now=p.tickCount+dt;
        var state=blends.computeIfAbsent(p,k->{var b=new Blend();b.tick=now;b.weight=wantsRun?1:0;return b;});
        float step=Mth.clamp(now-state.tick,0,4)*(wantsRun?.22f:.32f);
        state.tick=now;
        state.weight=Mth.clamp(state.weight+(wantsRun?step:-step),0,1);
        return state.weight*state.weight*(3-2*state.weight);
    }
    static NativeSpearPose read(AbstractClientPlayer p,float pt,KingPose pose){
        if(pose==null || pose.down() || (KingMotion.kind(pose)!=0 && pose.nativeWeight()<=0) || !net.minecraftforge.fml.ModList.get().isLoaded("epicfight"))return null;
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
            if(real!=null && real.get() instanceof yesman.epicfight.api.animation.types.AttackAnimation attack){
                result.cut=switch(attack.getRegistryName().getPath()){
                    case "biped/combat/longsword_auto1" -> 1;
                    case "biped/combat/longsword_auto2" -> 2;
                    case "biped/combat/longsword_auto3" -> 3;
                    case "biped/combat/spear_dash" -> 4;
                    case "biped/combat/spear_twohand_airslash" -> 5;
                    default -> 0;
                };
                result.elapsed=Mth.lerp(dt,player.getPrevElapsedTime(),player.getElapsedTime());
                result.contact=attack.phases[0].contact;
            }
            result.locomotion=real!=null && real.get().getRegistryName().getPath().contains("/living/");
            boolean running=result.locomotion && p.isSprinting() && p.onGround() &&
                (real.get().getRegistryName().getPath().contains("/living/run") ||
                 patch.getClientAnimator().currentMotion()==yesman.epicfight.api.animation.LivingMotions.RUN);
            float mix=blend(p,dt,running);
            // Don't soften the grip on attacks, guard, leaps, or any authored cast.
            result.sprintBlend=result.locomotion ? mix*.82f : 0;
            if(result.sprintBlend>0){
                var chest=deform[arm.searchJointByName("Chest").getId()];
                for(boolean right:new boolean[]{true,false}){
                    var j=arm.searchJointByName(right?"Arm_R":"Arm_L");
                    var rest=arm.getBoundTransformFor(yesman.epicfight.api.animation.Pose.EMPTY_POSE,j);
                    var live=arm.getBoundTransformFor(pose,j);
                    // The GEO has no Shoulder_R/L bones: rotate the EF shoulder-centre delta
                    // back into animated chest space. Do not apply the torso motion twice.
                    float x=rest.m30,y=rest.m31,z=rest.m32;
                    var delta=(right?result.shoulderR:result.shoulderL).set(
                        live.m30-(chest.m00*x+chest.m10*y+chest.m20*z+chest.m30),
                        live.m31-(chest.m01*x+chest.m11*y+chest.m21*z+chest.m31),
                        live.m32-(chest.m02*x+chest.m12*y+chest.m22*z+chest.m32));
                    chest.toQuaternion().normalize().conjugate().transform(delta);
                    delta.mul(result.sprintBlend/pvp.eclipseking.KingScale.BODY);
                    float len=delta.length();if(len>.18f)delta.mul(.18f/len);
                }
            }
            // Keep the pelvic displacement of the actual interpolated native animation.
            // EF already applies actual horizontal movement; never add it again.
            if(arm.hasJoint("Root")){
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
        if(bone.getName().equals("root")) {
            stack.translate(0,pelvisLift,0);
            return true;
        }
        var q=local.get(bone.getName());if(q==null)return false;
        if(bone.getName().equals("arm_r"))stack.translate(18/16d+shoulderR.x,shoulderR.y,shoulderR.z);
        if(bone.getName().equals("arm_l"))stack.translate(-18/16d+shoulderL.x,shoulderL.y,shoulderL.z);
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
