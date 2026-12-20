package pvp.starbolt.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import pvp.starbolt.*;
import static pvp.starbolt.StarboltNet.*;

public final class Motion {
    private static final Map<Integer,Motion> actors=new HashMap<>();
    private int shot=1000,slide=1000,start=1000,duration;
    private boolean heavy,tether;
    private Vec3 velocity=Vec3.ZERO;
    private UUID identity;
    private static final Motion idle=new Motion();
    static boolean active(Player p){
        return CrossbowHand.active(p) && !p.isSwimming() && !p.isFallFlying() && !p.isPassenger()
            && !p.isSleeping() && !p.isUsingItem();
    }
    static void clear(){ actors.clear(); }
    static void tick(){
        var level=Minecraft.getInstance().level;
        actors.entrySet().removeIf(entry->{
            Motion m=entry.getValue();
            m.shot++; m.slide++; m.start++;
            if(!(level.getEntity(entry.getKey()) instanceof Player p) || !p.isAlive()
               || !p.getUUID().equals(m.identity)) return true;
            if(!CrossbowHand.active(p)) m.shot=m.slide=1000;
            return m.shot>27 && m.slide>16 && m.start>m.duration;
        });
    }
    static boolean anchor(S2CVfxPacket v){
        return v.type()==VFX_MUZZLE_HEAVY && (StarboltArrowRenderer.nearbyAnchor(v) ||
            (v.durationTicks()==10 && Math.abs(v.radius()-1.15)<.01));
    }
    static void event(S2CVfxPacket v){
        if(v.type()!=VFX_MUZZLE_LIGHT && v.type()!=VFX_MUZZLE_HEAVY && v.type()!=VFX_SKILL_SLIDE && v.type()!=VFX_SKILL_OVERDRIVE) return;
        var level=Minecraft.getInstance().level;
        if(level==null || !(level.getEntity(v.casterId()) instanceof Player p)) return;
        Motion m=actors.computeIfAbsent(v.casterId(),k->new Motion());
        m.identity=p.getUUID();
        switch(v.type()){
            case VFX_MUZZLE_LIGHT,VFX_MUZZLE_HEAVY -> {
                m.shot=0; m.heavy=v.type()==VFX_MUZZLE_HEAVY;
                m.tether=anchor(v);
            }
            case VFX_SKILL_SLIDE -> {
                m.slide=0; m.velocity=new Vec3(v.tx(),0,v.tz()).normalize();
            }
            case VFX_SKILL_OVERDRIVE -> {m.start=0;m.duration=v.durationTicks();}
        }
    }
    static float smooth(float x){
        x=Math.min(1,Math.max(0,x)); return x*x*(3-2*x);
    }
    static float pulse(float t,float peak,float hold,float end){
        return smooth(t/peak)*(1-smooth((t-hold)/(end-hold)));
    }
    record Frame(float aim,float recoil,float draw,float slide,float lateral,float forward,float cast,
                 float tilt,float open,float breath,boolean gold,float shot,boolean tether){}
    static Frame frame(Player p,float pt){
        Motion m=actors.getOrDefault(p.getId(),idle);
        float t=m.shot+pt, z=m.slide+pt, c=m.start+pt;
        float aim=1-smooth((t-14)/10);
        float kick=m.heavy&&!m.tether?pulse(t,1.8f,2,9)*2.2f:pulse(t,.85f,1,6);
        float slide=pulse(z,2.6f,9,16);
        float cast=pulse(c,3,6,12)*(m.shot<=m.start?0:1);
        Vec3 look=Vec3.directionFromRotation(0,p.getYRot());
        float side=(float)m.velocity.dot(look.cross(StarboltDraw.UP));
        float draw=pulse(t,.85f,2,m.heavy?9:7);
        float open=pulse(t,1,3,10)*(m.heavy?1:.45f);
        float tilt=cast*.55f+(m.tether?pulse(t,3,5,10)*.23f:0)+slide*(1-aim)*.35f;
        boolean gold=m.start<m.duration || (p==Minecraft.getInstance().player && StarboltHud.gold());
        return new Frame(aim,kick,draw,slide,side,(float)m.velocity.dot(look),cast,tilt,
            Math.max(open,gold?.42f:cast),(float)Math.sin((p.tickCount+pt)*.115)*.018f*(1-aim),gold,t,m.tether);
    }
    public static void vanilla(HumanoidModel<?> model,LivingEntity entity){
        if(!(entity instanceof Player p) || !active(p)) return;
        Frame f=frame(p,Minecraft.getInstance().getFrameTime());
        boolean right=p.getMainArm()==HumanoidArm.RIGHT;
        var rear=right?model.rightArm:model.leftArm;
        var front=right?model.leftArm:model.rightArm;
        float sign=right?1:-1, low=(1-f.aim)*(p.isSprinting()?.65f:.36f);
        float pitch=model.head.xRot-1.54f+low+f.breath-.035f*f.recoil;
        rear.xRot=pitch-.10f*f.cast;
        rear.yRot=model.head.yRot-sign*(.22f+.16f*f.cast);
        rear.zRot=sign*f.tilt;
        if(p.getOffhandItem().isEmpty()){
            front.xRot=pitch-.09f-.16f*f.cast;
            front.yRot=model.head.yRot+sign*(.54f+.23f*f.cast);
            front.zRot=sign*(f.tilt-.12f);
        }
        model.body.xRot+=f.slide*.23f*f.forward-.035f*f.recoil;
        model.body.zRot=-f.slide*.22f*f.lateral;
        model.rightLeg.xRot-=f.slide*(p.onGround()?.48f:.8f);
        model.leftLeg.xRot+=f.slide*.37f;
        model.head.zRot=sign*.045f*f.aim;
        model.hat.copyFrom(model.head);
    }
}


