package pvp.spiderman.ability;
public final class SenseMath {
    private SenseMath(){}
    public static double closestTick(double dx,double dy,double dz,double vx,double vy,double vz){
        double speed=vx*vx+vy*vy+vz*vz;
        return speed<1e-9?Double.POSITIVE_INFINITY:(dx*vx+dy*vy+dz*vz)/speed;
    }
}