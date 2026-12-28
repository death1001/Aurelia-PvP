package pvp.eclipseking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;

/** Shared telegraph geometry, yaw in Minecraft degrees (+Z=0, west=90). */
public final class Totality {
    public static final int IMPACT=100, SCENE_END=140, WEAK_END=200;
    public static final double RADIUS=30, HALF_WEDGE=15, CENTER=.5;
    private Totality(){}
    public static double bearing(double dx,double dz){return Math.toDegrees(Math.atan2(-dx,dz));}
    public static boolean safe(double dx,double dz,float yaw){
        if(dx*dx+dz*dz<CENTER*CENTER)return false;
        return Math.abs(Math.IEEEremainder(bearing(dx,dz)-yaw,90.0))<=HALF_WEDGE+1e-8;
    }
    public static int damage(double dx,double dy,double dz,float yaw){
        double r=dx*dx+dy*dy+dz*dz;if(r>RADIUS*RADIUS||safe(dx,dz,yaw))return 0;
        return r<=64?80:r<=400?60:40;
    }
    static void start(RoyalSkills.Cast c){KingSounds.at(c.level,c.origin,KingSounds.TOTALITY_START,1.1f,1f);}
    static void update(ServerPlayer p,RoyalSkills.Cast c,int t){
        // Lift stays physically collidable even under ceilings; never set flight/no-gravity attributes.
        if(t<=122){
            double up=t<30?4*Math.sin(Math.PI*.5*t/29d):t<=100?4:4*Math.max(0,1-Math.pow((t-100)/22d,2));
            Vec3 desired=c.origin.add(0,up,0),d=desired.subtract(p.position());
            // Smooth real motion; move() resolves ceilings/floors without teleporting through blocks.
            var prev=p.position();p.setDeltaMovement(Vec3.ZERO);
            p.move(net.minecraft.world.entity.MoverType.SELF,d);p.fallDistance=0;
            if(!(p instanceof net.minecraftforge.common.util.FakePlayer) && (prev.distanceToSqr(p.position())>.0025||t%6==0))RoyalSkills.syncPosition(p);
        }
        if(t==14)KingSounds.at(c.level,c.origin.add(0,4,0),KingSounds.TOTALITY_RISE,.86f,1f);
        if(t==32||t==48||t==64)KingSounds.at(c.level,c.origin.add(0,12,0),KingSounds.TOTALITY_CHARGE,.72f,.95f+(t-32)*.003f);
        if(t>=70 && t<=91 && (t-70)%3==0){
            int i=(t-70)/3;double a=Math.toRadians(c.yaw+22.5+45*i);
            KingSounds.at(c.level,c.origin.add(-Math.sin(a)*13,6,Math.cos(a)*13),KingSounds.TOTALITY_PILLAR,.50f,.97f+i*.01f);
        }
        if(t==IMPACT){impact(p,c);KingSounds.at(c.level,c.origin,KingSounds.TOTALITY_IMPACT,1.65f,1f);}
        if(t==122)KingSounds.at(c.level,c.origin,KingSounds.TOTALITY_LANDING,.77f,1f);
    }
    static void impact(ServerPlayer p,RoyalSkills.Cast c){
        for(var v:RoyalSkills.candidates(p,c.origin,RADIUS,RADIUS)){
            Vec3 d=v.position().subtract(c.origin);int amount=damage(d.x,d.y,d.z,c.yaw);
            if(amount>0 && c.hit.add(v.getUUID()))RoyalSkills.sunDamage(p,v,amount);
        }
    }
}