package pvp.pvpbattle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** A loot marker is a candidate, not evidence that a player can stand or walk there. */
final class RoundLanding {
    private final ServerLevel level;
    private final ServerPlayer player;
    private final double cx, cz, radius;
    private final Set<Long> loads = new HashSet<>();
    RoundLanding(ServerLevel level, ServerPlayer player, double cx, double cz, double radius) {
        this.level = level; this.player = player; this.cx = cx; this.cz = cz; this.radius = radius;
    }
    boolean legalXZ(double x, double z) {
        double r = Math.max(0, radius - Math.min(8.0, radius * 0.20));
        var border = level.getWorldBorder();
        return Math.hypot(x - cx, z - cz) <= r
            && ArenaBounds.inset((int)Math.floor(x), (int)Math.floor(z), 5)
            && !ArenaBounds.insideCathedral(x,z)
            && x > border.getMinX()+2 && x < border.getMaxX()-2
            && z > border.getMinZ()+2 && z < border.getMaxZ()-2;
    }
    private boolean stand(BlockPos feet) {
        int x = feet.getX(), y = feet.getY(), z = feet.getZ();
        var size=player.getDimensions(Pose.STANDING);
        return legalXZ(x+0.5,z+0.5) && ScrollLanding.safe(level,x,y,z,
            Math.max(0.6,size.width),Math.max(1.8,size.height));
    }
    private static final Direction[] SIDES={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    private Vec3 check(BlockPos feet) {
        if (!stand(feet)) return null;
        for(var d:SIDES) {
            BlockPos n=feet.relative(d);
            // Do not load a neighbour merely to test walkability.
            if(level.hasChunkAt(n) && stand(n)) return Vec3.atBottomCenterOf(feet);
        }
        return null;
    }
    Vec3 column(int x,int z,int suggestedY) {
        if(!legalXZ(x+0.5,z+0.5))return null;
        BlockPos base=new BlockPos(x,level.getMinBuildHeight(),z);
        if(!level.hasChunkAt(base)) {
            long key=((long)(x>>4)<<32)^((z>>4)&0xffffffffL);
            if(!loads.contains(key) && loads.size()>=8)return null;
            loads.add(key);level.getChunk(x>>4,z>>4);
        }
        if(suggestedY>level.getMinBuildHeight()) {
            Vec3 at=check(new BlockPos(x,suggestedY,z)); if(at!=null)return at;
        }
        return check(new BlockPos(x,level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z),z));
    }
    Vec3 marker(BlockPos pos){return pos==null?null:column(pos.getX(),pos.getZ(),pos.getY()+1);}
    Vec3 fallback(double preferredX,double preferredZ) {
        // Centre first; then bounded, diverse columns. Never blindly land at the storm centre.
        var border=level.getWorldBorder();
        double bx=Math.max(border.getMinX()+3,Math.min(preferredX,border.getMaxX()-3));
        double bz=Math.max(border.getMinZ()+3,Math.min(preferredZ,border.getMaxZ()-3));
        int x=(int)Math.floor(bx),z=(int)Math.floor(bz);
        for(int range:new int[]{0,2,5,10,18,32,64,128}) {
            if(range==0){Vec3 at=column(x,z,Integer.MIN_VALUE);if(at!=null)return at;continue;}
            int start=level.random.nextInt(8);
            for(int n=0;n<8;n++){
                double a=(n+start)*Math.PI/4;
                Vec3 at=column(x+(int)Math.round(range*Math.cos(a)),z+(int)Math.round(range*Math.sin(a)),Integer.MIN_VALUE);
                if(at!=null)return at;
            }
        }
        return null;
    }
}
