package pvp.crescentbow.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import pvp.crescentbow.BowHand;

public final class Motion {
    record Frame(float pull,float recoil,float leap,float cast){}
    static Frame frame(Player p){
        if(!BowHand.active(p)||p.hurtTime>0||p.isSwimming()||p.isFallFlying()||p.isSleeping())return null;
        var pose=MoonFx.state(p.getMainHandItem());
        float leap=MoonFx.action(p.getId(),1),cast=MoonFx.action(p.getId(),11);
        if(pose.phase()==0 && pose.kick()<.025 && leap==0 && cast==0)return null;
        return new Frame((float)Math.max(0,pose.pull()),(float)pose.kick(),leap,cast);
    }
    public static void vanilla(HumanoidModel<?> m,LivingEntity owner){
        if(!(owner instanceof Player p))return;
        Frame f=frame(p);
        if(f==null)return;
        int s=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        var bow=s>0?m.rightArm:m.leftArm;
        var string=s>0?m.leftArm:m.rightArm;
        float aim=-1.57f+m.head.xRot;
        bow.xRot=aim*(1-f.cast())-2.86f*f.cast()-.085f*f.recoil();
        bow.yRot=m.head.yRot-s*(.12f+.09f*f.pull());
        bow.zRot=s*(.14f*f.leap()+.09f*f.cast());
        if(p.getOffhandItem().isEmpty()){
            string.xRot=aim-.55f*f.cast()+.14f*f.recoil();
            string.yRot=m.head.yRot+s*(.79f-.39f*f.pull()-.25f*f.recoil());
            string.zRot=-s*.14f*f.pull();
        }
        if(!p.isPassenger()){
            m.rightLeg.xRot-=.66f*f.leap();
            m.leftLeg.xRot+=.32f*f.leap();
        }
    }
}
