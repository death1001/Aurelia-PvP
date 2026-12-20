package pvp.excalibur;
/** Center-point hit policy, block units. Wind is a horizontal sector with bounded height. */
public final class Shape {
    public static final double SWEEP=15,RADIUS=6,HEIGHT=2.6,SPEED=8;
    public static boolean fan(double x,double y,double z,double fx,double fz,double degrees){
        double r=Math.hypot(x,z);
        return Math.abs(y)<=HEIGHT && r<=SWEEP+1e-10 && (r==0 || (x*fx+z*fz)>=r*Math.cos(Math.toRadians(degrees*.5))-1e-10);
    }
    public static boolean wave(double along,double lateral2,double from,double to){
        return wave(along,lateral2,from,to,RADIUS);
    }
    public static boolean wave(double along,double lateral2,double from,double to,double radius){
        return along>=from && along<=to && lateral2<=radius*radius+1e-9;
    }
    private Shape(){}
}
