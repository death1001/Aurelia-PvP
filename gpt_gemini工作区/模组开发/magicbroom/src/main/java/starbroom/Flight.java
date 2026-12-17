package starbroom;

import net.minecraft.world.phys.Vec3;

public final class Flight {
    public static final double CRUISE=2.18, LIFT=1.60;
    public static final int ACCEL_TICKS=5,BRAKE_TICKS=4;
    private Flight(){}
    public static Vec3 step(Vec3 velocity,float yaw,float pitch,int forward,int side,int lift){
        double y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        Vec3 direction=new Vec3(-Math.sin(y)*Math.cos(p)*forward+Math.cos(y)*side,
            -Math.sin(p)*forward+lift,Math.cos(y)*Math.cos(p)*forward+Math.sin(y)*side);
        boolean idle=direction.lengthSqr()<1e-8;
        Vec3 target=idle?Vec3.ZERO:direction.normalize().scale(forward==0&&side==0?LIFT:CRUISE);
        Vec3 delta=target.subtract(velocity);
        double limit=CRUISE/(idle?BRAKE_TICKS:ACCEL_TICKS);
        return delta.length()<=limit+1e-8?target:velocity.add(delta.normalize().scale(limit));
    }
}