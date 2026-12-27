package pvp.eclipseking.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtils;

/** Sample once per frame. All layers use the same pose; cached Gecko bones remain immutable. */
record KingPose(float clock,float head,float pitch,float wave,float weight,float run,
                float lift,float land,float hit,float open,float swing,boolean low) {
    static KingPose sample(AbstractClientPlayer p,float dt,int landed) {
        float yaw=Mth.rotLerp(dt,p.yBodyRotO,p.yBodyRot);
        float speed=Mth.clamp(p.walkAnimation.speed(dt),0,1);
        float run=p.isSprinting()?speed:0;
        float phase=p.walkAnimation.position(dt)*.62f;
        float airborne=!p.onGround()&&!p.isInWater()&&!p.isPassenger()?1:0;
        float recoil=Mth.clamp((p.hurtTime-dt)/10f,0,1);
        float age=p.tickCount+dt-landed;
        return new KingPose(p.level().getGameTime()%7200+dt,
            Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(dt,p.yHeadRotO,p.yHeadRot)-yaw),-48,48),
            Mth.clamp(p.getViewXRot(dt),-26,32),
            Mth.cos(phase)*speed*(1-airborne),speed,run,airborne,
            age>=0 && age<=7 ? Mth.sin(age*Mth.PI/7):0,
            Mth.sin(recoil*Mth.PI),Mth.sin(recoil*Mth.PI),
            Mth.sin(p.getAttackAnim(dt)*Mth.PI),p.isCrouching());
    }
    void apply(PoseStack s,GeoBone b) {
        String n=b.getName();
        float breath=Mth.sin(clock*.10472f);
        float stride=wave*(.53f+run*.28f);
        float crouch=low?1:0;
        // GEO's arm_r bakes to negative X; after the player's 180 degree yaw that is the left side.
        // Transfer both whole chains, including the supplied fist and grip, to anatomical sides.
        if(n.equals("arm_r")) s.translate(18/16d,0,0);
        if(n.equals("arm_l")) s.translate(-18/16d,0,0);
        RenderUtils.translateToPivotPoint(s,b);
        switch(n) {
            case "body" -> {
                s.translate(0,.012*breath-.14*land-.16*crouch,0);
                y(s, .088f*wave+.16f*swing);
                x(s,-.012f*breath-.13f*run-.16f*lift-.18f*land+.13f*hit-.19f*crouch);
            }
            case "head" -> {
                y(s,-head*Mth.DEG_TO_RAD);
                x(s,-pitch*Mth.DEG_TO_RAD+.10f*run+.14f*crouch+.12f*hit);
            }
            case "leg_l","leg_r" -> {
                boolean left=n.endsWith("l");
                float a=(left?stride:-stride)+(left?.49f:-.32f)*lift;
                s.translate(0,-.002*(land+crouch)+.02*Math.abs(wave),0);
                x(s,a);
                z(s,(left?1:-1)*(.045f+.24f*land+.31f*crouch));
            }
            case "arm_l" -> { x(s,-stride*.93f-.12f*lift+.28f*hit);z(s,-.115f-.22f*lift-.016f*breath); }
            case "arm_r" -> { z(s,.19f+.07f*run);x(s,.06f+stride*.21f+.21f*lift+.83f*swing+.16f*run); }
            case "red_grip" -> {
                z(s,-.57f-.26f*crouch); x(s,-.18f-.23f*run-.5f*swing);
                y(s,1.46f);
            }
            case "cape" -> x(s,-.115f-.28f*weight-.16f*run-.18f*lift-.035f*breath);
            case "cape_l","cape_r" -> {
                float side=n.endsWith("l")?1:-1;
                x(s,.055f*Mth.sin(clock*.21f+side)+.07f*wave*side);
                z(s,.045f*side);
            }
            case "tabard" -> x(s,.1f+.4f*Math.abs(wave)+.32f*lift+.035f*breath);
            case "breast_l" -> y(s,-.64f*open);
            case "breast_r" -> y(s,.64f*open);
            case "sun_heart" -> s.translate(0,0,-.11*open);
            case "sunwheel" -> { s.translate(0,.036*breath,.08);z(s,clock*Mth.TWO_PI/360); }
            default -> {
                if(n.startsWith("sun_shard_")) {
                    float f=clock*.074f+n.charAt(n.length()-1)*Mth.PI/4;
                    s.translate(0,.023*Mth.sin(f),.028*Mth.cos(f));
                }
            }
        }
        RenderUtils.translateAwayFromPivotPoint(s,b);
    }
    static void x(PoseStack s,float a) {s.mulPose(Axis.XP.rotation(a));}
    static void y(PoseStack s,float a) {s.mulPose(Axis.YP.rotation(a));}
    static void z(PoseStack s,float a) {s.mulPose(Axis.ZP.rotation(a));}
}
