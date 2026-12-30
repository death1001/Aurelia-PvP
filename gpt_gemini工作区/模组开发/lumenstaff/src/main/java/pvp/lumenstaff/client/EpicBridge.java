package pvp.lumenstaff.client;

import java.lang.reflect.*;
import java.util.function.Supplier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import com.mojang.logging.LogUtils;

/** Optional client adapter. Never register a weapon capability or play an action on the server. */
public final class EpicBridge {
    private static Api api;
    private static boolean failed;
    private static final class Api {
        Class<?> type(String path) throws Exception {return Class.forName("yesman.epicfight."+path);}
        final Class<?> patch=type("world.capabilities.entitypatch.LivingEntityPatch"),
            pose=type("api.animation.Pose"),joint=type("api.animation.JointTransform");
        final Method entityPatch=type("api.animation.Animator").getMethod("getEntityPatch"),
            original=patch.getMethod("getOriginal"),state=patch.getMethod("getEntityState"),
            hurt=state.getReturnType().getMethod("hurt"),down=state.getReturnType().getMethod("knockDown"),
            get=pose.getMethod("orElseEmpty",String.class),put=pose.getMethod("putJointData",String.class,joint),
            copy=joint.getMethod("copy"),rotation=joint.getMethod("rotation"),
            sample=type("api.animation.types.DynamicAnimation").getMethod("getRawPose",float.class);
        final Field aim=type("gameasset.Animations").getField("BIPED_CROSSBOW_AIM");
        Api() throws Exception {}
        void adjust(Object dst,Object base,String key,float x,float y,float z) throws Exception {
            Object value=copy.invoke(get.invoke(base,key));
            ((Quaternionf)rotation.invoke(value)).rotateXYZ(x,y,z);
            put.invoke(dst,key,value);
        }
    }
    public static void apply(Object animator,Object pose,float pt){
        if(failed || pose==null) return;
        try {
            if(api==null) api=new Api();
            Api a=api;
            Object patch=a.entityPatch.invoke(animator);
            if(!(a.original.invoke(patch) instanceof Player p) || !Motion.active(p) || Motion.guarding(p)) return;
            Object state=a.state.invoke(patch);
            if((boolean)a.hurt.invoke(state) || (boolean)a.down.invoke(state)) return;
            Motion.Frame f=Motion.frame(p,pt);
            // Read only the installed renderer's neutral arm alignment. Copy before adding keyframes.
            Object neutral=a.sample.invoke(((Supplier<?>)a.aim.get(null)).get(),.3f);
            float sign=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
            String rear=sign>0?"_R":"_L",front=sign>0?"_L":"_R";
            float pitch=(float)Math.toRadians(Math.max(-78,Math.min(78,p.getXRot())));
            float k=f.kick(), lift=f.lift(), sweep=f.sweep(), lean=f.lean(), aim=f.aim();
            float bend=.73f*(1-aim)+pitch*(.35f+.65f*aim)-lift-.055f*k+f.breath();
            a.adjust(pose,pose,"Torso",lean*.44f,sign*sweep*.25f,0);
            a.adjust(pose,pose,"Chest",lean*.56f,sign*(.12f*aim+sweep*.4f),-sign*lift*.08f);
            a.adjust(pose,pose,"Head",-lean*.45f,-sign*sweep*.3f,sign*.04f*aim);
            a.adjust(pose,neutral,"Shoulder"+rear,-.08f*lift,sign*sweep*.12f,0);
            a.adjust(pose,neutral,"Arm"+rear,bend,-sign*sweep*.46f,sign*.12f*lift);
            a.adjust(pose,neutral,"Hand"+rear,-.12f*k-.18f*lift,0,sign*sweep*.3f);
            a.adjust(pose,pose,"Tool"+rear,.06f*k,0,sign*sweep*.18f);
            if(p.getOffhandItem().isEmpty()){
                a.adjust(pose,neutral,"Shoulder"+front,-.06f*aim,0,0);
                a.adjust(pose,neutral,"Arm"+front,1.25f*(1-aim)+pitch*aim-f.guide(),sign*.35f*f.guide(),0);
                a.adjust(pose,neutral,"Hand"+front,-.09f*k+.27f*f.guide(),-sign*.12f*aim,0);
            }
            if(p.onGround() && !p.isSprinting()){
                a.adjust(pose,pose,"Thigh"+rear,-lean*.55f,0,0);
                a.adjust(pose,pose,"Leg"+rear,lean*.85f,0,0);
            }
        } catch(Exception | LinkageError error){
            failed=true;
            LogUtils.getLogger().error("Piercer pose bridge unavailable",error);
        }
    }
}
