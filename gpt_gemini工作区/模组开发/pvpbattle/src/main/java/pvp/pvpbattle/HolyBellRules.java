package pvp.pvpbattle;

import java.util.UUID;
import java.util.function.Predicate;

/** Geometry and server-side award/use transaction rules; deliberately Minecraft-independent. */
public final class HolyBellRules {
    private HolyBellRules(){}
    public static final int RADIUS=25, LIFETIME=160, CHARGES=3, BREAK_HP=30, RECOVERY=40;
    public record Point(double x,double y,double z) {
        boolean finite(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z);}
        double sqr(Point o){double dx=x-o.x,dy=y-o.y,dz=z-o.z;return dx*dx+dy*dy+dz*dz;}
        Point plus(double dx,double dy,double dz){return new Point(x+dx,y+dy,z+dz);}
    }
    public static boolean inside(Point center,Point at){
        return center!=null&&at!=null&&center.finite()&&at.finite()&&center.sqr(at)<=RADIUS*(double)RADIUS;
    }
    public enum Action { IGNORE, RELEASE, CAPTURE, HOLD, RETURN }
    /** A never-captured outsider is never pulled in; friend/invalid roles always release. */
    public static Action classify(boolean eligible,boolean hostile,boolean inside,boolean captured){
        if(!eligible||!hostile)return captured?Action.RELEASE:Action.IGNORE;
        if(!captured)return inside?Action.CAPTURE:Action.IGNORE;
        return inside?Action.HOLD:Action.RETURN;
    }
    private static Point inset(Point center,Point p){
        double dx=p.x-center.x,dy=p.y-center.y,dz=p.z-center.z;
        double dist=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(!Double.isFinite(dist))return null;
        double max=RADIUS-0.35;
        if(dist<=max||dist==0)return p;
        double f=max/dist;return center.plus(dx*f,dy*f,dz*f);
    }
    private static boolean valid(Point center,Point p,Predicate<Point> free){
        return inside(center,p)&&free.test(p);
    }
    /** Return close to the previous legal location. Never choose a blind teleport to the center. */
    public static Point safeReturn(Point center,Point last,Point attempted,Predicate<Point> free){
        if(center==null||attempted==null||!center.finite()||!attempted.finite()||free==null)return null;
        if(last!=null&&last.finite()&&valid(center,last,free))return last;
        Point toward=inset(center,attempted);
        if(toward!=null&&valid(center,toward,free))return toward;
        Point base=last!=null&&last.finite()&&inside(center,last)?last:toward;
        if(base==null)return null;
        // A bounded local search, only on actual boundary escape and only collision-safe positions.
        for(int d=1;d<=2;d++){
            for(int dy:new int[]{0,1,-1,2,-2})for(int dx=-d;dx<=d;dx++)for(int dz=-d;dz<=d;dz++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=d)continue;
                Point v=base.plus(dx*.5,dy*.5,dz*.5);
                if(valid(center,v,free))return v;
            }
        }
        return null;
    }
    /** One award per actual match. Item NBT is a display mirror, never the charge authority. */
    public static final class Ledger {
        private long round=Long.MIN_VALUE;
        private UUID token;
        private int remaining;
        private boolean awarded;
        public void reset(long number){round=number;token=null;remaining=0;awarded=false;}
        public boolean awarded(long number){return round==number&&awarded;}
        /** Mint only after the server successfully added the item entity to the world. */
        public boolean grant(long number,UUID id){
            if(number!=round||awarded||id==null)return false;
            token=id;remaining=CHARGES;awarded=true;return true;
        }
        public int remaining(long number,UUID id){
            return awarded&&round==number&&id!=null&&id.equals(token)?remaining:0;
        }
        /** Called only following confirmed entity placement; duplicate items share this ledger. */
        public int spend(long number,UUID id){
            if(remaining(number,id)<=0)return -1;
            return --remaining;
        }
    }
}
