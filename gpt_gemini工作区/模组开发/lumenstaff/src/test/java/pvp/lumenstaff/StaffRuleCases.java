package pvp.lumenstaff;
import java.util.*;
import net.minecraft.world.phys.Vec3;
public final class StaffRuleCases {
    static int n=0;
    static void expect(boolean x,String why){if(!x)throw new AssertionError(why);n++;}
    public static void main(String[] args){
        Vec3 up=StaffRules.flatForward(new Vec3(0,1,0),0), origin=new Vec3(-420,50,1234);
        expect(up.distanceTo(new Vec3(0,0,1))<1e-9,"straight-up caster yaw fallback");
        var points=new HashSet<Vec3>();
        for(int i=0;i<8;i++){
            var sock=StaffRules.socket(origin,up,i);points.add(sock);
            expect(sock.subtract(origin).dot(up)<-1.6,"each orb is behind the owner");
            expect(StaffRules.launchAt(i)>=12&&StaffRules.launchAt(i)<30,"telegraph before each shot");
        }
        expect(points.size()==8,"8 unique orbit sockets");
        expect(!StaffRules.armed(1009,1000,StaffRules.RUNE_DELAY),"no early strike");
        expect(StaffRules.armed(1010,1000,StaffRules.RUNE_DELAY),"strike at 10th tick");
        expect(!StaffRules.ready(99,100)&&StaffRules.ready(100,100),"rate boundary");
        var rail=StaffRules.body(origin,List.of(),new Vec3(1,0,0));
        expect(rail.size()==11,"11 joints for 10 links");
        for(int step=0;step<100;step++){
            var dir=new Vec3(Math.cos(step*.14),.2*Math.sin(step*.3),Math.sin(step*.14)).normalize();
            rail=StaffRules.body(rail.get(0).add(dir.scale(.65)),rail,dir);
            double length=0;
            for(int i=1;i<rail.size();i++)length+=rail.get(i).distanceTo(rail.get(i-1));
            expect(Math.abs(length-10)<1e-8,"length under tight turns");
        }
        var turn=StaffRules.steer(new Vec3(1,0,0),new Vec3(-1,0,0),.5,.83);
        expect(Math.abs(turn.length()-.83)<1e-8&&turn.x<0,"180 degree steering");
        System.out.println("StaffRuleCases: "+n+" checks passed");
    }
}
