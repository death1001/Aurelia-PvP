package pvp.spiderman.ability;

/** Shared deterministic server-side timing and range rules (game ticks, blocks). */
public final class WebRules {
    private WebRules() {}
    public static final double REACH=26,NEAR=8;
    public static final int MARK_TICKS=120,RATION_CHEW=20;
    public static boolean inRadius(double dx,double dy,double dz,double r){
        return dx*dx+dz*dz<=r*r && Math.abs(dy)<=4;
    }
    public static int chew(int elapsed,boolean sneaking,boolean protectedNow,int stock,boolean firstSample){
        if(!sneaking||protectedNow||stock<=0)return 0;
        return firstSample?0:Math.min(RATION_CHEW,elapsed+5);
    }
}
