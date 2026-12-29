package pvp.thanos.client;

import net.minecraft.client.player.AbstractClientPlayer;
import org.joml.Vector3f;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Client-only optional integration. Use the weapon animation actually being played by Epic Fight. */
final class NativeWeaponPose {
    private NativeWeaponPose(){}
    private static final String[][] JOINTS={
        {"UpBody","Chest",null},{"AllHead","Head","Chest"},
        {"RightArm","Arm_R","Chest"},{"RightForeArm","Hand_R","Arm_R"},
        {"LeftArm","Arm_L","Chest"},{"LeftForeArm","Hand_L","Arm_L"},
        {"RightLeg","Thigh_R",null},{"RightLowerLeg","Leg_R","Thigh_R"},
        {"LeftLeg","Thigh_L",null},{"LeftLowerLeg","Leg_L","Thigh_L"}
    };
    static boolean apply(ThanosPlayerModel model,AbstractClientPlayer p,float dt){
        PlayerPatch<?> patch=EpicFightCapabilities.getEntityPatch(p,PlayerPatch.class);
        if(patch==null || !patch.isEpicFightMode())return false;
        var arm=patch.getArmature();
        if(arm==null)return false;
        for(var j:JOINTS)if(!arm.hasJoint(j[1]))return false;
        var deform=arm.getPoseAsTransformMatrix(patch.getAnimator().getPose(dt),true);
        var bones=model.getAnimationProcessor();Vector3f angle=new Vector3f();
        // Don't compound the fallback Gecko locomotion with the same source pose.
        for(String name:new String[]{"AllBody","DownBody","Root","RightFoot","LeftFoot","Head"}){
            var b=bones.getBone(name); if(b!=null){b.setRotX(0);b.setRotY(0);b.setRotZ(0);}
        }
        for(var j:JOINTS){
            var bone=bones.getBone(j[0]);if(bone==null)continue;
            var q=deform[arm.searchJointByName(j[1]).getId()].toQuaternion().normalize();
            if(j[2]!=null)q=deform[arm.searchJointByName(j[2]).getId()].toQuaternion().normalize().conjugate().mul(q);
            q.getEulerAnglesZYX(angle);
            bone.setRotX(angle.x);bone.setRotY(angle.y);bone.setRotZ(angle.z);
        }
        return true;
    }
}