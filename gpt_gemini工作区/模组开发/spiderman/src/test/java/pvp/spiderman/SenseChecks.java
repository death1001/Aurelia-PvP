package pvp.spiderman;
import pvp.spiderman.ability.SenseMath;
public final class SenseChecks {
    public static void main(String[] args){
        if(SenseMath.closestTick(6,0,0,2,0,0)!=3)throw new AssertionError("approach");
        if(SenseMath.closestTick(6,0,0,-2,0,0)>=0)throw new AssertionError("receding");
        if(!Double.isInfinite(SenseMath.closestTick(6,0,0,0,0,0)))throw new AssertionError("stationary");
        if(SenseMath.closestTick(0,5,0,0,1,0)!=5)throw new AssertionError("vertical");
        if(SenseMath.closestTick(20,0,0,1,0,0)<=8)throw new AssertionError("outside window");
        System.out.println("5 production spider sense geometry checks passed");
    }
}