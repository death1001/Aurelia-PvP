package pvp.lumenstaff.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import pvp.lumenstaff.*;

public final class Motion {
    private static final Map<Integer,Motion> actors=new HashMap<>();
    private final UUID identity;
    private int skill,age=40,beam,phase,release=8,id;
    private Motion(Player p){identity=p.getUUID();}
    static boolean guarding(Player p){return GuardAccess.guarding(p);}
    static boolean active(Player p){
        return StaffHand.active(p)&&!p.isSwimming()&&!p.isFallFlying()&&!p.isPassenger()&&!p.isSleeping()&&!p.isUsingItem();
    }
    static void clear(){actors.clear();}
    static void tick(){
        var l=Minecraft.getInstance().level;
        actors.entrySet().removeIf(e->{
            Motion m=e.getValue();m.age++;m.phase++;
            if(m.beam>0)m.beam--;else m.release++;
            return !(l.getEntity(e.getKey()) instanceof Player p)||!active(p)||!p.getUUID().equals(m.identity)
                ||(m.age>26&&m.release>6&&m.beam==0);
        });
    }
    static void receive(FxPacket v){
        var l=Minecraft.getInstance().level;
        if(v.kind()==7){stop(v.owner(),v.id());return;}
        if(v.kind()!=1&&v.kind()<8)return;
        if(!(l.getEntity(v.owner()) instanceof Player p))return;
        var m=actors.computeIfAbsent(v.owner(),i->new Motion(p));
        if(v.kind()==1){
            if(m.id!=v.id())m.phase=0;
            m.id=v.id();m.beam=v.life();m.release=0;
        }else{
            m.skill=v.kind()-7;
            m.age=(int)Math.max(0,Math.min(3,l.getGameTime()-v.born()));
        }
    }
    static void stop(int owner,int id){
        var m=actors.get(owner);
        if(m!=null&&m.id==id&&m.beam>0){m.beam=0;m.release=0;}
    }
    private static float smooth(float x){x=Math.min(1,Math.max(0,x));return x*x*(3-2*x);}
    // tick, shoulder elevation, sweep, torso pitch, guiding arm
    private static final float[][][] CLIPS={
        {{0,0,0,0,0}},
        {{0,0,0,0,0},{5,.68f,1.14f,-.16f,.84f},{11,.91f,.74f,-.08f,1.42f},{14,.51f,-.18f,.16f,1},{22,0,0,0,0}},
        {{0,0,0,0,0},{2,.32f,-.22f,.09f,.6f},{6,1.62f,.28f,-.32f,1.72f},{10,-.28f,-.12f,.43f,.54f},{13,.12f,.08f,.19f,.32f},{19,0,0,0,0}},
        {{0,0,0,0,0},{3,-.32f,-.83f,.32f,.65f},{8,1.44f,.97f,-.39f,1.64f},{13,.69f,-.18f,.19f,1.15f},{24,0,0,0,0}}
    };
    record Frame(float aim,float kick,float lift,float sweep,float lean,float guide,float breath,float open,float time){}
    static Frame frame(Player p,float pt){
        Motion m=actors.get(p.getId());
        float time=p.tickCount+pt,aim=0,k=0,lift=0,sweep=0,lean=0,guide=0;
        if(m!=null){
            float t=m.age+pt;
            aim=smooth((m.phase+pt)/3)*(m.beam>0?1:1-smooth((m.release+pt)/5));
            k=aim*(1-smooth(((m.phase+pt)%10)/4));
            var keys=CLIPS[m.skill];
            for(int i=1;i<keys.length;i++){
                var a=keys[i-1];var b=keys[i];if(t>b[0])continue;
                float u=smooth((t-a[0])/(b[0]-a[0]));
                lift=(a[1]+u*(b[1]-a[1]))*(1-aim);
                sweep=(a[2]+u*(b[2]-a[2]))*(1-aim);
                lean=(a[3]+u*(b[3]-a[3]))*(1-.8f*aim);
                guide=a[4]+u*(b[4]-a[4]);break;
            }
        }
        if(guarding(p)){aim=k=lift=sweep=lean=guide=0;}
        float breath=(float)Math.sin(time*.115)*.02f*(1-aim);
        return new Frame(aim,k,lift,sweep,lean+.1f*aim,guide,breath,Math.min(1,aim+guide),time);
    }
    public static void vanilla(HumanoidModel<?> b,LivingEntity entity){
        if(!(entity instanceof Player p)||!active(p)||guarding(p))return;
        Frame f=frame(p,Minecraft.getInstance().getFrameTime());
        boolean right=p.getMainArm()==HumanoidArm.RIGHT;
        var rear=right?b.rightArm:b.leftArm;var front=right?b.leftArm:b.rightArm;
        float sign=right?1:-1,aim=f.aim;
        rear.xRot=-.58f-.99f*aim+b.head.xRot*(.28f+.72f*aim)-f.lift+f.breath-.04f*f.kick;
        rear.yRot=b.head.yRot*aim-sign*(.18f+f.sweep*.62f);
        rear.zRot=sign*(.09f+.15f*f.lift);
        if(p.getOffhandItem().isEmpty()&&(aim>0||f.guide>0)){
            float u=Math.min(1,aim+f.guide*2);
            front.xRot+=(b.head.xRot*aim-1.44f-.28f*f.guide-front.xRot)*u;
            front.yRot+=(b.head.yRot*aim+sign*(.81f-.84f*f.guide)-front.yRot)*u;
            front.zRot=-sign*f.guide*.32f;
        }
        b.body.xRot+=f.lean;b.body.zRot=sign*f.sweep*.12f;
        b.body.yRot+=sign*(.17f*aim+.38f*f.sweep);
        if(p.onGround()){b.rightLeg.xRot-=f.lean*.45f;b.leftLeg.xRot+=f.lean*.45f;}
        b.head.zRot=sign*.055f*f.sweep;b.hat.copyFrom(b.head);
    }
}
