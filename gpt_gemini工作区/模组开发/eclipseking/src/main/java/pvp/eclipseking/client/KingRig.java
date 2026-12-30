package pvp.eclipseking.client;

import com.mojang.blaze3d.vertex.PoseStack;
import software.bernie.geckolib.cache.object.GeoBone;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.util.Mth;
import java.util.*;

/** Per-actor model space: computed once, shared by albedo, emissive, and the held item. No mutable Gecko state. */
final class KingRig {
    final Map<String,GeoBone> bones=new HashMap<>();
    final Map<String,Matrix4f> model=new HashMap<>(),local=new HashMap<>();
    final KingPose pose;
    static float ease(float a,float b,float t){float u=Mth.clamp((t-a)/(b-a),0,1);return u*u*(3-2*u);}
    private NativeSpearPose nativeSpear;
    KingRig(GeoBone root,KingPose p,NativeSpearPose spear){
        pose=p;nativeSpear=spear;scan(root,new Matrix4f());
        // Native armature proportions differ from the King. Project the support wrist
        // onto the actual haft and keep its animated elbow plane. No authored swing curve.
        var g=at("red_grip");var d=axis();var hand=at("hand_l");var shoulder=at("arm_l");
        // The spear is longer than EF's sword. Slide the haft through both grips
        // during the low crossing. Preserve the tool axis, wrist line and attack clock.
        if(spear.cut!=0 && d.y<-.05f){
            float deficit=.045f-(g.y+2.26f*d.y);
            if(deficit>0){
                float slide=Math.min(1.06f,deficit/-d.y);
                warp(bones.get("red_grip"),new Matrix4f().translation(new Vector3f(d).mul(-slide)));
            }
        }
        float projected=new Vector3f(hand).sub(g).dot(d);
        // Keep the support wrist on the foregrip even when native sword wrists coincide.
        float u=Mth.clamp(projected,.24f,.74f);

        var oldElbow=at("elbow_l").sub(shoulder);
        // The native sprint already animates the support arm. Fully pinning it to
        // the haft over that authored clip flattens the shoulder and makes the arm jerk.
        solve("arm_l","elbow_l","hand_l",new Vector3f(g).fma(u,d),oldElbow,1-spear.sprintBlend);
        compile(root,null);
    }
    KingRig(GeoBone root,KingPose p){
        pose=p;scan(root,new Matrix4f());
        int k=KingMotion.kind(p);float t=KingMotion.time(p,k);
        float planted=k==3?ease(11.4f,13,t)*(1-ease(16,22,t)):k==9?ease(6,11,t)*(1-ease(14,17,t)):
            k==10?ease(9,11.2f,t)*(1-ease(11.25f,12,t)):0;
        if(k==1){
            float swing=ease(3.4f,6.7f,t),yaw=Mth.lerp(swing,-1.12f,1.08f);
            point(new Vector3f((float)Math.sin(yaw),.09f,-(float)Math.cos(yaw)),ease(0,3,t)*(1-ease(8,12,t)));
        }else if(k==2){
            float up=ease(5,7.8f,t);point(new Vector3f(.38f-up*.56f,-.50f+1.29f*up,-.72f),ease(0,3,t)*(1-ease(10,15,t)));
        }else if(k==7){
            point(new Vector3f(.06f,.04f,-1),ease(3,10,t)*(1-ease(23,25.8f,t)));
        }
        if(planted>0)plant(k==3,planted);
        if(k==4 || k==5){float w=k==4?ease(0,3,t):1-ease(5,11,t);solve("arm_l","elbow_l","hand_l",new Vector3f(-.14f,1.59f,-.81f),new Vector3f(-.9f,-.5f,.1f),w);}
        boolean air=k==11 && t>0 && t<122;
        if(!air && !p.down() && (p.lift()<.1f || k==11 && t>=121 && p.elevation()<.35f) && p.weight()<.22f && k!=7){
            ground("l",1);ground("r",k==6?1-ease(0,3,t)*(1-ease(7.6f,9,t)):1);
        }
        float two=switch(k){case 1,2,3,7,9,10,11->1f;default->0f;};
        if(k==11)two*=1-ease(2,6,t);
        if(two>0){float start=ease(0,2,t);float end=switch(k){case 1->12;case 2->15;case 3->24;case 7->26;case 9->17;case 10->12;default->140;};
            assist(two*start*(1-ease(end-(k==10?.8f:3),end,t)),planted,k==3);}
        if(k==11 && t>117 && p.elevation()<.55f){
                float target=.035f-p.elevation(),butt=at("red_grip").y-1.09f*axis().y;
                if(butt<target){var g=at("red_grip");var d=axis();float y=Mth.clamp((g.y-target)/1.09f,-.9999f,.9999f);
                    var flat=new Vector3f(d.x,0,d.z);if(flat.lengthSquared()<1e-5f)flat.set(0,0,1);
                    flat.normalize((float)Math.sqrt(1-y*y));flat.y=y;point(flat,1);}
        }
        compile(root,null);
    }
    void blend(KingRig target,float weight){
        local.forEach((name,m)->{
            var dest=target.local.get(name);
            var pos=m.getTranslation(new Vector3f()).lerp(dest.getTranslation(new Vector3f()),weight);
            var rot=m.getUnnormalizedRotation(new Quaternionf()).normalize()
                .slerp(dest.getUnnormalizedRotation(new Quaternionf()).normalize(),weight);
            m.translationRotate(pos,rot);
        });
    }
    static Vector3f pivot(GeoBone b){return new Vector3f(b.getPivotX()/16,b.getPivotY()/16,b.getPivotZ()/16);}
    Vector3f at(String name){return model.get(name).transformPosition(pivot(bones.get(name)));}
    void scan(GeoBone b,Matrix4f parent){
        String n=b.getName();var s=new PoseStack();if(nativeSpear==null || !nativeSpear.apply(s,b))pose.apply(s,b);var m=new Matrix4f(parent).mul(s.last().pose());
        bones.put(n,b);model.put(n,m);for(var c:b.getChildBones())scan(c,m);
    }
    void warp(GeoBone b,Matrix4f delta){var m=model.get(b.getName());delta.mul(m,m);for(var c:b.getChildBones())warp(c,delta);}
    static Matrix4f about(Vector3f p,Quaternionf r){return new Matrix4f().translate(p).rotate(r).translate(-p.x,-p.y,-p.z);}
    void swing(String n,Vector3f origin,Vector3f from,Vector3f to){
        if(from.lengthSquared()<1e-8 || to.lengthSquared()<1e-8)return;
        var q=new Quaternionf().rotationTo(from.normalize(),to.normalize());warp(bones.get(n),about(origin,q));
    }
    /** Two-link bend in a chosen anatomical plane. Clamps unreachable targets; no stretching/snap-to-teleport. */
    void solve(String upper,String lower,String tip,Vector3f target,Vector3f pole,float weight){
        if(weight<.001f)return;
        Vector3f a=at(upper),b=at(lower),c=at(tip),goal=new Vector3f(c).lerp(target,weight);
        float len1=a.distance(b),len2=b.distance(c);
        var dir=new Vector3f(goal).sub(a);float d=dir.length();if(d<1e-5f)return;dir.div(d);
        d=Mth.clamp(d,Math.abs(len1-len2)+.0001f,len1+len2-.0001f);
        var ortho=new Vector3f(pole).fma(-pole.dot(dir),dir);
        if(ortho.lengthSquared()<1e-5f)ortho.set(1,0,0).fma(-dir.x,dir);
        if(ortho.lengthSquared()<1e-5f)return;ortho.normalize();
        float u=(len1*len1-len2*len2+d*d)/(2*d),h=(float)Math.sqrt(Math.max(0,len1*len1-u*u));
        var joint=new Vector3f(a).fma(u,dir).fma(h,ortho);var reached=new Vector3f(a).fma(d,dir);
        swing(upper,a,new Vector3f(b).sub(a),new Vector3f(joint).sub(a));
        b=at(lower);c=at(tip);swing(lower,b,new Vector3f(c).sub(b),reached.sub(b));
    }
    void ground(String side,float w){
        String foot="foot_"+side;var a=at(foot);var rest=pivot(bones.get(foot));
        var goal=new Vector3f(a.x,rest.y,a.z);solve("leg_"+side,"knee_"+side,foot,goal,new Vector3f(0,0,-1),w);
        // Keep sole parallel with floor; toe-off is authored during running, leaping, and the lifted stomp foot.
        if(w>0){var p=at(foot);var current=model.get(foot).getUnnormalizedRotation(new Quaternionf()).normalize();
            var correction=new Quaternionf().slerp(new Quaternionf(current).conjugate(),w);
            warp(bones.get(foot),about(p,correction));}
    }
    Vector3f axis(){return model.get("red_grip").transformDirection(new Vector3f(0,1,0)).normalize();}
    void point(Vector3f d,float w){if(w>0){var q=new Quaternionf().rotationTo(axis(),d.normalize());warp(bones.get("red_grip"),about(at("red_grip"),new Quaternionf().slerp(q,w)));}}
    void plant(boolean blade,float w){
        String g="red_grip";Vector3f grip=at(g);float reach=blade?2.16f:1.09f;
        // Put the real OBJ tip (or butt) just above local ground by rotating about the grip; lower the elbow if necessary.
        float y=Mth.clamp((grip.y-.025f)/reach,0,1);var ax=axis();
        if(!blade && grip.y>reach+.025f){
            var dest=at("hand_r");dest.y-=grip.y-reach-.025f;
            solve("arm_r","elbow_r","hand_r",dest,new Vector3f(.6f,0,.8f),w);grip=at(g);ax=axis();y=Mth.clamp((grip.y-.025f)/reach,0,1);
        }
        float z=(float)Math.sqrt(Math.max(0,1-y*y));var dst=new Vector3f(0,blade?-y:y,blade?-z:z);
        var q=new Quaternionf().rotationTo(ax,dst);warp(bones.get(g),about(grip,new Quaternionf().slerp(q,w)));
    }
    static void bound(Vector3f v,Vector3f center,float radius,boolean plane,float height){
        if(plane){
            v.y=height;float q=Math.max(0,radius*radius-(height-center.y)*(height-center.y));float dx=v.x-center.x,dz=v.z-center.z,d2=dx*dx+dz*dz;
            if(d2>q && d2>1e-8f){float f=(float)Math.sqrt(q/d2);v.x=center.x+dx*f;v.z=center.z+dz*f;}
        }else{var d=new Vector3f(v).sub(center);if(d.lengthSquared()>radius*radius)v.set(center).add(d.normalize(radius));}
    }
    void preserve(String bone,Quaternionf original){
        var curr=model.get(bone).getUnnormalizedRotation(new Quaternionf()).normalize();
        var rot=new Quaternionf(original).mul(curr.conjugate());warp(bones.get(bone),about(at(bone),rot));
    }
    void assist(float w,float planted,boolean blade){
        if(w<.001f)return;
        var g=at("red_grip");var dir=axis();var wrist=at("hand_r");var off=new Vector3f(g).sub(wrist);
        var hr=at("arm_r");var hl=at("arm_l");var c1=new Vector3f(hr).add(off);
        Quaternionf orientation=model.get("hand_r").getUnnormalizedRotation(new Quaternionf()).normalize();
        // Shortest grip correction in intersection of the two shoulder reach volumes. On impact solve on a plane
        // parallel to the floor so the authentic point of the 3.25-block OBJ stays planted.
        float radius=.925f,score=Float.POSITIVE_INFINITY,bestU=.32f;
        boolean plane=planted>.96f;var best=new Vector3f(g);
        for(float u:new float[]{-.65f,-.38f,.32f,.54f,.80f,1.03f}){
            var c2=new Vector3f(hl).fma(-u,dir);var guess=new Vector3f(g);
            for(int i=0;i<5;i++){bound(guess,c2,radius,plane,g.y);bound(guess,c1,radius,plane,g.y);}
            float error=Math.max(0,guess.distance(c2)-radius)+Math.max(0,guess.distance(c1)-radius);
            float cost=guess.distanceSquared(g)+error*18+Math.abs(u-.50f)*.045f;
            if(cost<score){score=cost;best.set(guess);bestU=u;}
        }
        var desiredWrist=new Vector3f(best).sub(off);
        solve("arm_r","elbow_r","hand_r",desiredWrist,new Vector3f(.85f,-.35f,.55f),w);
        preserve("hand_r",orientation);
        if(plane)plant(blade,1);
        var mate=at("red_grip").fma(bestU,axis());
        solve("arm_l","elbow_l","hand_l",mate,new Vector3f(-1,-.24f,.32f),w);
    }
    void compile(GeoBone b,Matrix4f parent){
        var m=model.get(b.getName());local.put(b.getName(),parent==null?new Matrix4f(m):new Matrix4f(parent).invertAffine().mul(m));
        for(var c:b.getChildBones())compile(c,m);
    }
    void apply(PoseStack s,GeoBone b){var m=local.get(b.getName());s.translate(m.m30(),m.m31(),m.m32());s.mulPose(m.getUnnormalizedRotation(new Quaternionf()).normalize());}
}
