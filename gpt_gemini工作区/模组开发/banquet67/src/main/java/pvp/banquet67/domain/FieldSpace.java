package pvp.banquet67.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import org.jetbrains.annotations.Nullable;

/** All searches stay in loaded chunks. No terrain writes or forced chunk tickets. */
final class FieldSpace {
    private FieldSpace() {}

    static boolean clear(ServerLevel level, Vec3 feet, double width, double height) {
        AABB box = new AABB(feet.x-width/2,feet.y,feet.z-width/2,
                feet.x+width/2,feet.y+height,feet.z+width/2).deflate(.001);
        if (box.minY < level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(box)
                || !level.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
                                      BlockPos.containing(box.maxX,box.maxY,box.maxZ))) return false;
        if (level.getBlockCollisions(null,box).iterator().hasNext() || level.containsAnyLiquid(box)) return false;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY-.08,box.minZ),
                                                 BlockPos.containing(box.maxX,box.maxY,box.maxZ))) {
            var block = level.getBlockState(p);
            if (block.is(Blocks.FIRE) || block.is(Blocks.SOUL_FIRE) || block.is(Blocks.MAGMA_BLOCK)
                    || block.is(Blocks.CAMPFIRE) || block.is(Blocks.SOUL_CAMPFIRE)
                    || block.is(Blocks.CACTUS) || block.is(Blocks.POWDER_SNOW)
                    || block.is(Blocks.SWEET_BERRY_BUSH)) return false;
        }
        return true;
    }

    static boolean floor(ServerLevel level, Vec3 p) {
        return level.getBlockCollisions(null,new AABB(p.x-.15,p.y-.09,p.z-.15,
                p.x+.15,p.y,p.z+.15)).iterator().hasNext();
    }

    static boolean visible(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,null)).getType()==HitResult.Type.MISS;
    }

    @Nullable
    static Vec3 centre(ServerLevel level, Vec3 origin) {
        if (clear(level,origin,1.24,2.34) && floor(level,origin)) return origin;
        for (int r=0;r<=3;r++) {
            for (int dy : new int[]{0,-1,1,-2,2,-3,-4,-5,-6}) {
                for(int i=-r;i<=r;i++) for(int j=-r;j<=r;j++) {
                    if (Math.max(Math.abs(i),Math.abs(j))!=r) continue;
                    Vec3 q = Vec3.atBottomCenterOf(BlockPos.containing(origin).offset(i,dy,j));
                    if (clear(level,q,1.24,2.34) && floor(level,q)
                            && visible(level,origin.add(0,1.5,0),q.add(0,1.4,0))) return q;
                }
            }
        }
        return null;
    }

    @Nullable
    static Vec3 shell(ServerLevel level, Vec3 centre, double radius) {
        double offset = level.random.nextDouble()*Math.PI*2;
        for (int ring=0;ring<4;ring++) {
            double distance=Math.min(radius-1.5, 13.5-ring*3.25);
            for (int i=0;i<16;i++) {
                double angle = offset+i*Math.PI/8;
                Vec3 base = centre.add(distance*Math.cos(angle),0,distance*Math.sin(angle));
                for(int dy=0;dy<=4;dy++) {
                    double y = dy==0 ? base.y : Math.floor(base.y)+(dy%2==0 ? dy/2 : -(dy+1)/2);
                    Vec3 q = new Vec3(base.x,y,base.z);
                    if (clear(level,q,.75,1.9) && floor(level,q)
                            && visible(level,centre.add(0,1.4,0),q.add(0,.3,0))) return q;
                }
            }
        }
        return null;
    }
}
