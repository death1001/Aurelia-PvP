package pvp.spiderman.ability;

/** Pure rules: clients transmit buttons, never speed, aim, a target block or an impulse. */
public final class SpiderTravel {
    public static final int AIR = 0, GROUND = 1, WALL = 2, RELEASE = 3;
    public static final int LEASE = 8, REFRESH = 4, KICK_LOCK = 9;
    public static final double CONTACT = .085;
    public record Axis(double x,double z) {}
    public record Launch(double x,double y,double z) {}
    private SpiderTravel() {}
    public static boolean valid(int action,int f,int l) {
        return action >= AIR && action <= RELEASE && Math.abs((long)f)<=1 && Math.abs((long)l)<=1 &&
            (action!=WALL || f!=0 || l!=0) && (action!=RELEASE || f==0 && l==0);
    }
    public static int pack(int action,int f,int l){return action | (f+1)<<2 | (l+1)<<4;}
    public static int action(int b){return b&3;}
    public static int forward(int b){return ((b>>2)&3)-1;}
    public static int left(int b){return ((b>>4)&3)-1;}
    public static boolean validWire(int b){return b>=0 && b<64 && valid(action(b),forward(b),left(b));}
    public static Axis wish(float yaw,int f,int l) {
        if(!Float.isFinite(yaw) || f==0 && l==0)return new Axis(0,0);
        double a=Math.toRadians(yaw),s=Math.sin(a),c=Math.cos(a),n=Math.hypot(f,l);
        return new Axis((-s*f+c*l)/n,(c*f+s*l)/n);
    }
    // Index is the outward wall normal. Collision masks are computed from real block shapes.
    public static final Axis[] NORMALS = {new Axis(1,0),new Axis(-1,0),new Axis(0,1),new Axis(0,-1)};
    public static Axis wall(int mask,Axis wish,boolean requireInward) {
        Axis best=null;
        double score=requireInward?.32:-2;
        for(int i=0;i<4;i++)if((mask&(1<<i))!=0){
            Axis n=NORMALS[i];double approach=-(n.x*wish.x+n.z*wish.z);
            if(approach>score){score=approach;best=n;}
        }
        return best;
    }
    public static Launch launch(boolean ground, Axis aim, Axis wall,double oldX,double oldZ) {
        // Rest jump is intentionally compact rather than a vertical elevator.
        if(wall!=null) {
            double dot=wall.x*aim.x+wall.z*aim.z;
            Axis a=new Axis(wall.x*.88+(aim.x-wall.x*dot)*.52,wall.z*.88+(aim.z-wall.z*dot)*.52);
            return new Launch(a.x,.51,a.z);
        }
        if(aim.x==0 && aim.z==0)return new Launch(0,ground?.64:.58,0);
        double along=Double.isFinite(oldX+oldZ)?oldX*aim.x+oldZ*aim.z:0;
        double speed=(ground?.83:.94)+Math.max(0,Math.min(.13,along*.18));
        return new Launch(aim.x*speed,ground?.54:.40,aim.z*speed);
    }
}
