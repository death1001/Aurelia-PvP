package pvp.eastaff.client;

import net.minecraftforge.common.MinecraftForge;
import net.minecraft.world.entity.player.Player;
import pvp.eastaff.Ea;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.client.forgeevent.PrepareModelEvent;

// Local joint offsets (degrees) layered on the interpolated Epic Fight pose.
// Frames: tick, torso yaw, chest pitch, right arm pitch/roll, right elbow,
// left arm pitch/roll, left elbow, weapon roll.
final class EpicMotion {
    private static final String[] BONES={"Torso","Chest","Arm_R","Hand_R","Arm_L","Hand_L","Tool_R"};
    private static final float[][] RIFT={
        {0,0,0,0,0,0,0,0,0,0},
        {3,-37,-9,-46,42,-25,-14,-16,-18,28},
        {7,48,17,27,-59,13,28,32,12,-48},
        {12,33,10,21,-42,7,18,22,5,-32},
        {19,0,0,0,0,0,0,0,0,0}};
    private static final float[][] CHAINS={
        {0,0,0,0,0,0,0,0,0,0},
        {5,16,-8,-21,32,-40,-41,-57,-32,18},
        {9,-17,12,10,11,-14,-75,14,19,-12},
        {14,-12,7,4,10,-18,-63,10,11,-9},
        {18,4,-4,-9,26,-32,-26,-11,-51,14},
        {24,0,0,0,0,0,0,0,0,0}};
    private static final float[][] CROWN={
        {0,0,0,0,0,0,0,0,0,0},
        {5,-14,9,14,18,-36,20,-25,-17,15},
        {11,8,-21,-121,17,14,-31,-65,10,-14},
        {19,10,-17,-115,12,12,-29,-62,8,-9},
        {23,19,7,-44,-18,-8,7,-32,-16,-22},
        {31,0,0,0,0,0,0,0,0,0}};
    static void install(){MinecraftForge.EVENT_BUS.addListener(EpicMotion::animate);}
    private static void animate(PrepareModelEvent event){
        var patch=event.getEntityPatch();
        if(!(patch.getOriginal() instanceof Player player)||!Ea.holding(player))return;
        var motion=Fx.motions.get(player.getId());
        if(motion==null)return;
        float age=(player.level().getGameTime()-motion.start())+event.getPartialTicks();
        var frames=switch(motion.slot()){case 1->RIFT;case 2->CHAINS;default->CROWN;};
        if(age<0||age>=frames[frames.length-1][0])return;
        int i=1;
        while(age>frames[i][0])i++;
        float[] a=frames[i-1],b=frames[i];
        float t=(age-a[0])/(b[0]-a[0]);
        t=t*t*(3-2*t);
        float[] r=new float[10];
        for(int n=1;n<10;n++)r[n]=(float)Math.toRadians(a[n]+(b[n]-a[n])*t);
        var pose=patch.getAnimator().getPose(event.getPartialTicks());
        for(String bone:BONES){
            var base=pose.get(bone);
            var joint=base==null?JointTransform.empty():base.copy();
            var q=joint.rotation();
            switch(bone){
                case "Torso"->q.rotateY(r[1]);
                case "Chest"->q.rotateX(r[2]);
                case "Arm_R"->q.rotateX(r[3]).rotateZ(r[4]);
                case "Hand_R"->q.rotateX(r[5]);
                case "Arm_L"->q.rotateX(r[6]).rotateZ(r[7]);
                case "Hand_L"->q.rotateX(r[8]);
                case "Tool_R"->q.rotateZ(r[9]);
            }
            pose.putJointData(bone,joint);
        }
        patch.getArmature().setPose(pose);
    }
}
