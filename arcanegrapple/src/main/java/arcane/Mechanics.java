package arcane;
import net.minecraft.world.phys.Vec3;
public final class Mechanics {
    public static final double RANGE=128, STEP=10, MAX_ROPE=140, SPEED=2.5, RELEASE=2.3;
    public static final int SHORT_CD=6, LONG_CD=30, GRACE=80;
    private Mechanics(){}
    public static double step(double travelled){return Math.min(STEP,Math.max(0,RANGE-travelled));}
    public static Vec3 pull(Vec3 velocity,Vec3 delta){
        double speed=Math.min(SPEED,.52+delta.length()*.39);
        Vec3 desired=delta.normalize().scale(speed).add(0,delta.y>-.8?.115:0,0);
        Vec3 v=velocity.lerp(desired,.42);
        return v.length()>SPEED?v.normalize().scale(SPEED):v;
    }
}