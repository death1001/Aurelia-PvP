package pvp.pvpbattle;
import java.util.*;
import static pvp.pvpbattle.DangerSpec.Shape.*;
public final class ReadabilityTest {
    static int checks;
    static void ck(boolean ok,String key){if(!ok)throw new AssertionError(key);checks++;}
    static boolean eq(double a,double b){return Math.abs(a-b)<1e-8;}
    static DangerSpec spec(DangerSpec.Shape s,double radius,double yaw,double width){return new DangerSpec(s,5,80,-7,radius,yaw,width);}
    public static void main(String[] args){
        var b=new RecapBook();
        b.add(10,"A",1,2);b.add(10,"B",4,0);b.add(11,"A",0,3);b.add(11,"C",1,0);b.add(11,"D",1,0);
        var a=b.finish(12);ck(eq(a.hp(),7)&&eq(a.shield(),5),"separate HP/shield");
        ck(a.rows().stream().map(RecapBook.Row::label).toList().equals(List.of("A","B","C")),"top 3 and tie");
        ck(eq(a.rows().get(0).amount(),6),"stacked hits one row");ck(!a.partial(),"complete");
        ck(b.finish(169).rows().size()==3,"inclusive start+159");
        var z=b.finish(170);ck(eq(z.hp(),2)&&eq(z.shield(),3),"expires start+160");
        ck(b.finish(171).rows().isEmpty(),"expired");
        for(float v:new float[]{Float.NaN,Float.POSITIVE_INFINITY,-1,0}){
            b.add(171,"bad",v,0);b.add(171,"bad",0,v);
            ck(b.finish(171).rows().isEmpty(),"invalid/zero "+v);
        }
        for(int i=0;i<=256;i++)b.add(172,"same",1,0);
        ck(b.finish(172).partial()&&eq(b.finish(172).hp(),256),"cap + limited banner");
        ck(!b.finish(332).partial()&&b.finish(332).rows().isEmpty(),"capacity flag expires");
        var f=new HitFrames();ck(!f.open(),"no hit");f.enter(20,4);f.enter(19,3);var sub=f.exit(16,2);
        ck(sub.hp()==3&&sub.shield()==1&&f.open(),"nested hit shield/health");
        var outer=f.exit(10,0);ck(outer.hp()==7&&outer.shield()==3&&!f.open(),"nested subtraction");
        f.enter(2,1);var fatal=f.exit(0,0);ck(fatal.hp()==2&&fatal.shield()==1,"clamped health not raw overkill");
        f.enter(12,3);var resisted=f.exit(12,3);ck(resisted.hp()==0&&resisted.shield()==0,"immune damage");
        f.enter(12,4);var heal=f.exit(15,5);ck(heal.hp()==0&&heal.shield()==0,"healing is not damage");
        f.enter(20,2);var shield=f.exit(20,0);ck(shield.hp()==0&&shield.shield()==2,"shield-only damage");
        var c=spec(CIRCLE,13,1.7,0);ck(c.valid(),"circle valid");var path=c.outline();
        for(var point:path)ck(eq(Math.hypot(point.x()-5,point.z()+7),13),"true radial boundary");
        ck(Math.hypot(path.get(0).x()-path.get(path.size()-1).x(),path.get(0).z()-path.get(path.size()-1).z())<1e-8,"circle closes");
        var slice=spec(SECTOR,12,0,Math.PI/4).outline();ck(slice.get(0).equals(new DangerSpec.Pt(5,-7))&&slice.get(0).equals(slice.get(slice.size()-1)),"sector starts/ends at origin");
        ck(eq(Math.atan2(slice.get(1).z()+7,slice.get(1).x()-5),-Math.PI/4),"left edge");
        var end=slice.get(slice.size()-2);ck(eq(Math.atan2(end.z()+7,end.x()-5),Math.PI/4),"right edge");
        var strip=spec(STRIP,6,Math.PI/2,2).outline();ck(strip.size()==5&&strip.get(0).equals(strip.get(4)),"strip closure");
        ck(eq(strip.get(0).x(),3)&&eq(strip.get(1).x(),3)&&eq(strip.get(1).z(),-1)&&eq(strip.get(2).x(),7),"strip orientation/half width");
        for(var bad:List.of(spec(CIRCLE,0,0,0),spec(STRIP,Double.NaN,0,1),spec(SECTOR,1,1,4),spec(CIRCLE,129,0,0),spec(STRIP,1,0,0),
            spec(SECTOR,1,0,0),spec(CIRCLE,3,Double.NaN,0),new DangerSpec(CIRCLE,31_000_000,80,0,1,0,0),new DangerSpec(null,0,0,0,1,1,1)))
            ck(!bad.valid()&&bad.outline().isEmpty(),"reject invalid "+bad);
        System.out.println("PASS "+checks+" assertions: actual loss frames / recap window, limits and attribution / outline geometry");
    }
}
