package pvp.eastaff;
/** Common deterministic layout. Index % waves interleaves volleys across the whole disk. */
public final class Pattern {
    public record Gate(double dx,double dz,double lift){}
    private static final double GOLD=Math.PI*(3-Math.sqrt(5));
    private Pattern(){}
    private static double hash(long x){x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;x=(x^(x>>>27))*0x94d049bb133111ebL;return ((x^(x>>>31))>>>11)*0x1.0p-53;}
    public static double jitter(long seed,int i){return hash(seed+0x9e3779b97f4a7c15L*(i+1));}
    public static Gate gate(long seed,int i,int count,double radius){
        double theta=2*Math.PI*hash(seed)+i*GOLD+(hash(seed+31L*i)-0.5)*0.032;
        double r=Math.sqrt((i+0.5)/count)*radius;
        return new Gate(Math.cos(theta)*r,Math.sin(theta)*r,3.0*((i%3)-1));
    }
    public static boolean inCone(double x,double y,double z,double nx,double ny,double nz,double cosine){
        double d=x*x+y*y+z*z,dot=x*nx+y*ny+z*nz;
        return d<=225.0000001&&(d<1e-9||dot>=Math.sqrt(d)*cosine);
    }
    public static double top(double y,double height,double lift,int max){return Math.min(max-.25,y+height+lift);}
    public static double axisDistance(double a,double min,double max){return Math.max(Math.max(min-a,a-max),0);}
}
