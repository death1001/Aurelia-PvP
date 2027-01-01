package pvp.spiderman.ability;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
/** Torso-height block collision probes: feet/ceiling/entities are not wall grips. */
public final class SpiderWall {
    private SpiderWall(){}
    public static int contacts(Player p){
        AABB b=p.getBoundingBox(); double low=b.minY+.24, high=Math.min(b.maxY-.12,b.minY+1.27);
        if(high<=low)return 0;
        double e=SpiderTravel.CONTACT, inset=.05;
        AABB[] strips={
            new AABB(b.minX-e,low,b.minZ+inset,b.minX+.002,high,b.maxZ-inset),
            new AABB(b.maxX-.002,low,b.minZ+inset,b.maxX+e,high,b.maxZ-inset),
            new AABB(b.minX+inset,low,b.minZ-e,b.maxX-inset,high,b.minZ+.002),
            new AABB(b.minX+inset,low,b.maxZ-.002,b.maxX-inset,high,b.maxZ+e)};
        int mask=0; for(int i=0;i<4;i++)
            if(p.level().getBlockCollisions(p,strips[i]).iterator().hasNext())mask|=1<<i;
        return mask;
    }
    public static boolean overhead(Player p){
        AABB b=p.getBoundingBox();double e=.045;
        AABB cap=new AABB(b.minX+e,b.maxY,b.minZ+e,b.maxX-e,b.maxY+.22,b.maxZ-e);
        return p.level().getBlockCollisions(p,cap).iterator().hasNext();
    }
}
