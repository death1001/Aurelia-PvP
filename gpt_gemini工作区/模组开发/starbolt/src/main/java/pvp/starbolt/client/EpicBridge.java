package pvp.starbolt.client;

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
            if(!(a.original.invoke(patch) instanceof Player p) || !Motion.active(p)) return;
            Object state=a.state.invoke(patch);
            if((boolean)a.hurt.invoke(state) || (boolean)a.down.invoke(state)) return;
            Motion.Frame f=Motion.frame(p,pt);
            // Read only the installed renderer's neutral arm alignment. Copy before adding keyframes.
            Object neutral=a.sample.invoke(((Supplier<?>)a.aim.get(null)).get(),.3f);
            float sign=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
            String rear=sign>0?"_R":"_L",front=sign>0?"_L":"_R";
            float pitch=(float)Math.toRadians(Math.max(-78,Math.min(78,p.getXRot())));
            float low=(1-f.aim())*(p.isSprinting()?.57f:.29f)+f.breath();
            float bend=low+pitch-.038f*f.recoil();
            float z=f.slide(),cast=f.cast(),k=f.recoil();
            a.adjust(pose,pose,"Torso",z*.23f*f.forward()-.038f*k,0,-z*.26f*f.lateral());
            a.adjust(pose,pose,"Chest",-.021f*k+.12f*cast,sign*.13f*cast,0);
            a.adjust(pose,pose,"Head",0,0,sign*.05f*f.aim());
            a.adjust(pose,neutral,"Shoulder"+rear,-.045f*k,.06f*sign*k,0);
            a.adjust(pose,neutral,"Arm"+rear,bend+.14f*cast,-sign*.12f*cast,sign*.12f*f.tilt());
            a.adjust(pose,neutral,"Hand"+rear,-.08f*k-.22f*cast,0,sign*f.tilt()*.5f);
            a.adjust(pose,pose,"Tool"+rear,.075f*k,0,sign*f.tilt()*.5f);
            if(p.getOffhandItem().isEmpty()){
                a.adjust(pose,neutral,"Shoulder"+front,-.02f*k,0,0);
                a.adjust(pose,neutral,"Arm"+front,bend-.13f*cast,sign*.14f*cast,0);
                a.adjust(pose,neutral,"Hand"+front,-.07f*k+.32f*cast,-sign*.21f*cast,sign*.2f*f.tilt());
            }
            if(z>0){
                for(int i:new int[]{-1,1}){
                    String leg=i>0?"_R":"_L";
                    a.adjust(pose,pose,"Thigh"+leg,-z*((p.onGround()?.28f:.56f)+i*.31f*f.forward()),0,z*(.22f*i+.2f*f.lateral()));
                    a.adjust(pose,pose,"Leg"+leg,z*(.55f-i*.28f*f.forward()),0,0);
                }
            }
        } catch(Exception | LinkageError error){
            failed=true;
            LogUtils.getLogger().error("Starbolt pose bridge unavailable",error);
        }
    }
}
