package pvp.crescentbow.client;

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
        final Field aim=type("gameasset.Animations").getField("BIPED_BOW_AIM");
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
            if(!(a.original.invoke(patch) instanceof Player p)) return;
            Motion.Frame f=Motion.frame(p);
            if(f==null)return;
            Object state=a.state.invoke(patch);
            if((boolean)a.hurt.invoke(state) || (boolean)a.down.invoke(state))return;
            Object base=a.sample.invoke(((Supplier<?>)a.aim.get(null)).get(),.3f);
            int s=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
            String bow=s>0?"_R":"_L",string=s>0?"_L":"_R";
            float u=f.pull(),k=f.recoil(),z=f.leap(),cast=f.cast();
            float pitch=(float)Math.toRadians(Math.max(-78,Math.min(78,p.getXRot())));
            float tilt=pitch*(1-cast)-1.21f*cast;
            a.adjust(pose,pose,"Chest",-.055f*k-.14f*cast,s*f.twist(),-s*(.10f*z+.18f*f.roll()));
            a.adjust(pose,base,"Shoulder"+bow,-.05f*k,s*.05f*u,0);
            a.adjust(pose,base,"Arm"+bow,tilt-.09f*k,-s*.08f*u,s*.43f*f.roll());
            a.adjust(pose,base,"Hand"+bow,-.07f*k,0,s*.57f*f.roll());
            if(p.getOffhandItem().isEmpty()){
                a.adjust(pose,base,"Shoulder"+string,0,s*.13f*u,0);
                a.adjust(pose,base,"Arm"+string,tilt+.14f*k,s*(.35f*(1-u)-.20f*k-.30f*f.follow()+.22f*f.bank()),-s*.58f*f.roll());
                a.adjust(pose,base,"Hand"+string,-.25f*(1-u),s*(.11f*k+.24f*f.follow()),-s*.24f*f.roll());
            }
            if(z>0 && !p.isPassenger()){
                a.adjust(pose,pose,"Thigh_R",-.73f*z,0,.13f*z);
                a.adjust(pose,pose,"Leg_R",.91f*z,0,0);
                a.adjust(pose,pose,"Thigh_L",.27f*z,0,-.13f*z);
                a.adjust(pose,pose,"Leg_L",.35f*z,0,0);
            }
        } catch(Exception | LinkageError error){
            failed=true;
            LogUtils.getLogger().error("CrescentBow pose bridge unavailable",error);
        }
    }
}
