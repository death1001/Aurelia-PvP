package pvp.lumenstaff;

import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.ArrayList;

/** Small deterministic pieces shared by live spell state and the headless regression suite. */
public final class StaffRules {
    public static final int ORBS=8, RUNE_DELAY=10, DRAGON_LINKS=10;
    public static final double BEAM_RADIUS=1.0;
    private StaffRules(){}
    // Base launch pause followed by a short ripple: all 8 are visible before any move.
    public static int launchAt(int index){ return 12+index*2; }
    public static boolean ready(long now,long until){return now>=until;}
    public static boolean armed(long now,long birth,int wait){return now-birth>=wait;}
    public static Vec3 flatForward(Vec3 look,float yaw){
        var h=new Vec3(look.x,0,look.z);
        if(h.lengthSqr()>1e-7)return h.normalize();
        var r=Math.toRadians(yaw);
        return new Vec3(-Math.sin(r),0,Math.cos(r));
    }
    public static Vec3 socket(Vec3 eye,Vec3 forward,int index){
        double angle=2*Math.PI*index/ORBS;
        var side=new Vec3(-forward.z,0,forward.x);
        return eye.subtract(forward.scale(1.65)).add(side.scale(1.45*Math.cos(angle)))
            .add(0,0.40+0.98*Math.sin(angle),0);
    }
    public static Vec3 steer(Vec3 velocity,Vec3 desired,double mix,double speed){
        if(desired.lengthSqr()<1e-9)return velocity;
        Vec3 n=velocity.lengthSqr()<1e-9?desired.normalize():velocity.normalize().lerp(desired.normalize(),mix);
        if(n.lengthSqr()<1e-9)n=desired;
        return n.normalize().scale(speed);
    }
    public static List<Vec3> body(Vec3 head,List<Vec3> previous,Vec3 forward){
        // Fixed-length positional links are stable under cornering; distance along the spine is exactly 10.
        var out=new ArrayList<Vec3>(DRAGON_LINKS+1); out.add(head);
        Vec3 fallback=forward.scale(-1).normalize();
        for(int i=1;i<=DRAGON_LINKS;i++){
            Vec3 prev=out.get(i-1);
            Vec3 tangent=i<previous.size()?previous.get(i).subtract(prev):fallback;
            if(tangent.lengthSqr()<1e-9)tangent=fallback;
            fallback=tangent.normalize();
            out.add(prev.add(fallback));
        }
        return List.copyOf(out);
    }
}
