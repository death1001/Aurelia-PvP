package pvp.lumenstaff;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SpellGeometryCases {
    private static int cases;
    private static void check(boolean condition) {
        cases++;
        if (!condition) throw new AssertionError("Geometry case " + cases);
    }
    private static AABB point(double x,double y,double z) { return new AABB(x,y,z,x,y,z); }

    public static void main(String[] args) {
        Vec3 o=Vec3.ZERO, end=new Vec3(64,0,0);
        check(SpellGeometry.capsule(o,end,point(30,1,0),1));
        check(!SpellGeometry.capsule(o,end,point(30,1.000001,0),1));
        check(!SpellGeometry.capsule(o,end,point(30,0.8,0.8),1));
        check(SpellGeometry.capsule(o,end,point(30,0.7,0.7),1));
        check(SpellGeometry.capsule(o,end,point(64.5,0.5,0.5),1));
        check(!SpellGeometry.capsule(o,end,point(65,0.01,0),1));
        check(SpellGeometry.capsule(o,o,point(0,0,1),1));
        check(!SpellGeometry.capsule(o,o,point(0,0,1.00001),1));
        check(SpellGeometry.capsule(o,new Vec3(10,10,0),new AABB(4,5,-1,5,6,1),0));
        check(!SpellGeometry.capsule(o,new Vec3(10,10,0),point(3,4,0),0.7));
        check(SpellGeometry.capsule(o,new Vec3(10,10,0),point(3,4,0),0.71));
        check(!SpellGeometry.beamHits(o,end,new AABB(64.01,-0.25,-0.25,65,0.25,0.25),1,true));
        check(SpellGeometry.beamHits(o,end,new AABB(64.01,-0.25,-0.25,65,0.25,0.25),1,false));
        check(SpellGeometry.beamHits(o,end,point(63.9,1,0),1,true));
        check(SpellGeometry.intersectsColumn(o,8,point(8,99.99,0)));
        check(!SpellGeometry.intersectsColumn(o,8,point(0,-1,8)));
        check(!SpellGeometry.intersectsColumn(o,7,point(0,100,0)));
        check(!SpellGeometry.intersectsColumn(o,7,point(0,101,0)));
        check(SpellGeometry.intersectsColumn(o,7,new AABB(0,-1,0,1,1,1)));
        check(SpellGeometry.intersectsColumn(o,7,new AABB(0,99,0,1,101,1)));
        check(!SpellGeometry.intersectsColumn(o,8,point(6,1,6)));

        List<Integer> walked=new ArrayList<>();
        var ground=SpellGeometry.scanSections(o,new Vec3(1,0,0),450,(x,y,z,a,b)-> {
            walked.add(x);
            return x==20 ? new SpellGeometry.GroundHit(new Vec3(a+0.5,0,0),true,true) : null;
        });
        check(ground.hit() && ground.ground() && ground.point().x==320.5);
        check(walked.size()==21);
        var wall=SpellGeometry.scanSections(o,new Vec3(1,0,0),450,(x,y,z,a,b)-> {
            if(x==2) return new SpellGeometry.GroundHit(new Vec3(a,0,0),true,false);
            if(x>2) throw new AssertionError("Visited through obstructing wall");
            return null;
        });
        check(wall.hit() && !wall.ground() && wall.point().x==32);
        var unloaded=SpellGeometry.scanSections(o,new Vec3(-1,0,0),450,(x,y,z,a,b)-> {
            check(x<0);
            if(x==-3) return new SpellGeometry.GroundHit(new Vec3(-a,0,0),false,false);
            if(x< -3) throw new AssertionError("Visited through unloaded section");
            return null;
        });
        check(!unloaded.hit() && !unloaded.ground() && unloaded.point().x==-32);
        var empty=SpellGeometry.scanSections(o,new Vec3(1,0,0),64,(x,y,z,a,b)->null);
        check(!empty.hit() && !empty.ground() && empty.point().equals(end));
        var tied=SpellGeometry.scanSections(o,new Vec3(1,1,1),128,(x,y,z,a,b)-> {
            check(x==y && x==z && b>a);
            return null;
        });
        check(!tied.hit());
        System.out.println("SpellGeometryCases: " + cases + " checks passed");
    }
}
