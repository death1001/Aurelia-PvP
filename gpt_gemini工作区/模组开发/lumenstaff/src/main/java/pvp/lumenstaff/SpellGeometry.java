package pvp.lumenstaff;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class SpellGeometry {
    private SpellGeometry() {}
    public record GroundHit(Vec3 point, boolean hit, boolean ground) {}

    public static GroundHit trace(ServerLevel level, ServerPlayer owner, Vec3 origin,
                                  Vec3 direction, double maxDistance) {
        var border = level.getWorldBorder();
        double minX = border.getMinX(), maxX = border.getMaxX();
        double minZ = border.getMinZ(), maxZ = border.getMaxZ();
        int minY = level.getMinBuildHeight(), maxY = level.getMaxBuildHeight();
        Vec3 d = direction.normalize();
        if (d.lengthSqr() == 0 || !Double.isFinite(d.lengthSqr()) || !(maxDistance > 0)
                || !(origin.x >= minX && origin.x < maxX && origin.z >= minZ && origin.z < maxZ
                && origin.y >= minY && origin.y < maxY)) return new GroundHit(origin, false, false);
        double stop = Math.min(maxDistance, Math.min(exit(origin.x,d.x,minX,maxX),
                Math.min(exit(origin.y,d.y,minY,maxY),exit(origin.z,d.z,minZ,maxZ))));
        var context = CollisionContext.of(owner);
        var view = new LoadedView(level);
        return scanSections(origin, d, stop, (x,y,z,a,b) -> {
            LevelChunk chunk = level.getChunkSource().getChunkNow(x,z);
            if (chunk == null) return new GroundHit(origin.add(d.scale(a)),false,false);
            int index = chunk.getSectionIndexFromSectionY(y);
            if (index < 0 || index >= chunk.getSections().length
                    || chunk.getSection(index).hasOnlyAir()) return null;
            Vec3 start = origin.add(d.scale(a));
            Vec3 end = origin.add(d.scale(b));
            return BlockGetter.traverseBlocks(start, end, context, (ctx,pos) -> {
                if ((pos.getX() >> 4) != x || (pos.getY() >> 4) != y || (pos.getZ() >> 4) != z
                        || !border.isWithinBounds(pos)) return null;
                var state = chunk.getBlockState(pos);
                if (state.isAir()) return null;
                var shape = state.getCollisionShape(view,pos,ctx);
                // Clip from the true ray origin so section-entry faces are not mistaken
                // for inside hits. Tiny forward padding keeps exact endpoint hits visible.
                BlockHitResult hit = shape.clip(origin,origin.add(d.scale(b + 1.0e-7)),pos);
                if (hit == null) return null;
                double t = hit.getLocation().subtract(origin).dot(d);
                if (t < a - 1.0e-7 || t > b) return null;
                // An actual upward collision surface is usable (including partial slabs);
                // inside hits never represent a surface.
                return new GroundHit(hit.getLocation(), true,
                        !hit.isInside() && hit.getDirection() == Direction.UP);
            }, ctx -> null);
        });
    }

    @FunctionalInterface
    interface SectionVisit {
        GroundHit visit(int x,int y,int z,double from,double to);
    }

    static GroundHit scanSections(Vec3 o, Vec3 d, double stop, SectionVisit visit) {
        // Select the entered section at an exact boundary, including negative coordinates.
        double[] base = {o.x,o.y,o.z}, step = {d.x,d.y,d.z};
        int[] s = new int[3];
        for (int i=0;i<3;i++) {
            double f = base[i]/16;
            s[i] = (int)Math.floor(f);
            if (step[i]<0 && f==s[i]) s[i]--;
        }
        double[] next = new double[3];
        for (double a=0;a<stop;) {
            double b=stop;
            for (int i=0;i<3;i++) {
                next[i] = step[i]==0 ? Double.POSITIVE_INFINITY :
                        ((s[i]+(step[i]>0?1:0))*16.0-base[i])/step[i];
                b = Math.min(b,next[i]);
            }
            if (b>a) {
                GroundHit result=visit.visit(s[0],s[1],s[2],a,b);
                if (result != null) return result;
            }
            if (b==stop) break;
            for (int i=0;i<3;i++) if (next[i]==b) s[i] += step[i]>0 ? 1 : -1;
            a = b;
        }
        return new GroundHit(o.add(d.scale(stop)),false,false);
    }

    private static double exit(double p,double d,double lo,double hi) {
        return d==0 ? Double.POSITIVE_INFINITY : ((d>0 ? hi : lo)-p)/d;
    }

    // Shape callbacks may request neighbors: this view never supplies an unloaded chunk.
    private record LoadedView(ServerLevel level) implements BlockGetter {
        @Override public BlockState getBlockState(BlockPos p) {
            if (isOutsideBuildHeight(p)) return Blocks.AIR.defaultBlockState();
            var chunk = level.getChunkSource().getChunkNow(p.getX() >> 4,p.getZ() >> 4);
            return chunk == null ? Blocks.AIR.defaultBlockState() : chunk.getBlockState(p);
        }
        @Override public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
        @Override public BlockEntity getBlockEntity(BlockPos p) {
            var chunk = level.getChunkSource().getChunkNow(p.getX() >> 4,p.getZ() >> 4);
            return chunk == null ? null : chunk.getBlockEntity(p,LevelChunk.EntityCreationType.CHECK);
        }
        @Override public int getHeight() { return level.getHeight(); }
        @Override public int getMinBuildHeight() { return level.getMinBuildHeight(); }
    }

    public static final double SEAL_HEIGHT = 100;
    public static boolean intersectsColumn(Vec3 center,double radius,AABB box) {
        if (box.maxY <= center.y || box.minY >= center.y + SEAL_HEIGHT) return false;
        if (!(radius >= 0)) return false;
        double x = gap(center.x,box.minX,box.maxX), z = gap(center.z,box.minZ,box.maxZ);
        return x*x+z*z<=radius*radius;
    }

    private static double gap(double v,double lo,double hi) { return Math.max(0,Math.max(lo-v,v-hi)); }
    private static double dist(double t,double[] a,double[] d,double[] lo,double[] hi) {
        double sum=0;
        for(int i=0;i<3;i++) { double g=gap(a[i]+t*d[i],lo[i],hi[i]); sum+=g*g; }
        return sum;
    }

    public static boolean capsule(Vec3 from,Vec3 to,AABB box,double radius) {
        if (!(radius>=0)) return false;
        double r2 = radius*radius;
        double[] a={from.x,from.y,from.z}, d={to.x-from.x,to.y-from.y,to.z-from.z};
        double[] lo={box.minX,box.minY,box.minZ}, hi={box.maxX,box.maxY,box.maxZ};
        double[] breaks = new double[8];
        breaks[1]=1;
        int n=2;
        for (int i=0;i<3;i++) if (d[i]!=0) {
            double l=(lo[i]-a[i])/d[i], h=(hi[i]-a[i])/d[i];
            if(l>0 && l<1) breaks[n++]=l;
            if(h>0 && h<1) breaks[n++]=h;
        }
        Arrays.sort(breaks,0,n);
        for(int j=1;j<n;j++) {
            double l=breaks[j-1],h=breaks[j],m=(l+h)*0.5, aa=0,bb=0;
            for(int i=0;i<3;i++) {
                double v=a[i]+d[i]*m;
                if(v<lo[i] || v>hi[i]) {
                    aa+=d[i]*d[i]; bb+=d[i]*(a[i]-(v<lo[i]?lo[i]:hi[i]));
                }
            }
            double t = aa==0 ? m : Math.max(l,Math.min(h,-bb/aa));
            if(dist(t,a,d,lo,hi)<=r2) return true;
        }
        return false;
    }

    /** Blocks targets wholly behind the end plane when flight is obstructed. */
    public static boolean beamHits(Vec3 from,Vec3 end,AABB target,double radius,boolean occluded) {
        Vec3 d=end.subtract(from);
        if(occluded) {
            if(d.lengthSqr()==0) return false;
            Vec3 nearest=new Vec3(d.x>=0?target.minX:target.maxX,
                    d.y>=0?target.minY:target.maxY,d.z>=0?target.minZ:target.maxZ);
            if(nearest.subtract(end).dot(d)>=0) return false;
        }
        return capsule(from,end,target,radius);
    }
}
