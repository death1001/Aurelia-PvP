package pvp.infinitygauntlet;

import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

final class Places {
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    /** Never call the block ray walker in an unloaded chunk. Each 1-block sweep includes adjacent edge chunks. */
    static boolean loadedRay(ServerLevel w,Vec3 a,Vec3 b){
        if(!finite(a)||!finite(b)||a.distanceToSqr(b)>10000)return false;
        int steps=Math.max(1,(int)Math.ceil(a.distanceTo(b)*2));
        for(int i=0;i<=steps;i++){
            var p=BlockPos.containing(a.lerp(b,(double)i/steps));
            if(!w.hasChunksAt(p.offset(-1,0,-1),p.offset(1,0,1)))return false;
        }return true;
    }
    static BlockHitResult blockAim(ServerPlayer p,double dist){
        Vec3 a=p.getEyePosition(),b=a.add(p.getLookAngle().scale(dist));
        if(!loadedRay(p.serverLevel(),a,b))return null;
        return p.serverLevel().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
    }
    static LivingEntity entityAim(ServerPlayer p,double dist,Predicate<LivingEntity> filter){
        var ray=blockAim(p,dist);if(ray==null)return null;
        Vec3 a=p.getEyePosition(),b=ray.getLocation();
        // A translucent veil blocks initial target acquisition as well as ordinary projectiles.
        // An already active Mind trace intentionally continues providing allied bearings behind cover.
        for(var wall:p.serverLevel().getEntitiesOfClass(RealityWall.class,new AABB(a,b).inflate(.1))){
            var cut=wall.getBoundingBox().clip(a,b);
            if(cut.isPresent())b=cut.get();
        }
        var hit=ProjectileUtil.getEntityHitResult(p.serverLevel(),p,a,b,new AABB(a,b).inflate(1.0),
            e->e instanceof LivingEntity le && le!=p && le.isAlive() && !le.isSpectator() && filter.test(le));
        return hit!=null && hit.getEntity() instanceof LivingEntity le?le:null;
    }
    static boolean clear(ServerPlayer p,Vec3 end){
        Vec3 start=p.getEyePosition();
        return loadedRay(p.serverLevel(),start,end)&&p.serverLevel().clip(new ClipContext(start,end,
              ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    static boolean hazard(BlockState st){
        return !st.getFluidState().isEmpty()||st.is(BlockTags.FIRE)||st.is(Blocks.MAGMA_BLOCK)||st.is(Blocks.CACTUS)
            ||st.is(Blocks.CAMPFIRE)||st.is(Blocks.SOUL_CAMPFIRE)||st.is(Blocks.POWDER_SNOW)||st.is(Blocks.SWEET_BERRY_BUSH)
            ||st.is(Blocks.WITHER_ROSE)||st.is(Blocks.POINTED_DRIPSTONE)||st.is(Blocks.NETHER_PORTAL)||st.is(Blocks.END_PORTAL)
            ||st.is(Blocks.END_GATEWAY);
    }
    static boolean safe(ServerPlayer p,Vec3 v,boolean occupancy){
        var w=p.serverLevel();if(!finite(v)||v.y<w.getMinBuildHeight()+1||v.y+1.9>w.getMaxBuildHeight())return false;
        // Always require standing-height clearance even if the player is swimming/crouched.
        double radius=Math.max(.3,p.getBbWidth()/2.0);
        var box=new AABB(v.x-radius,v.y,v.z-radius,v.x+radius,v.y+Math.max(1.8,p.getBbHeight()),v.z+radius).deflate(.00001);
        var lo=BlockPos.containing(box.minX,box.minY-.02,box.minZ);var hi=BlockPos.containing(box.maxX,box.maxY,box.maxZ);
        if(!w.hasChunksAt(lo,hi) || box.minX<w.getWorldBorder().getMinX()||box.maxX>w.getWorldBorder().getMaxX()
            ||box.minZ<w.getWorldBorder().getMinZ()||box.maxZ>w.getWorldBorder().getMaxZ()||!w.noCollision(p,box))return false;
        var foot=BlockPos.containing(v.x,v.y-.015,v.z);
        if(!w.getBlockState(foot).isFaceSturdy(w,foot,Direction.UP))return false;
        // Sturdy top of a full block must actually be underfoot; never recall into midair.
        if(Math.abs(v.y-(foot.getY()+1.0))>.021)return false;
        for(var bp:BlockPos.betweenClosed(lo,hi))if(hazard(w.getBlockState(bp)))return false;
        return !occupancy || w.getEntitiesOfClass(LivingEntity.class,box,e->e!=p && e.isAlive() && !e.isSpectator()).isEmpty();
    }
    static Vec3 aimFloor(ServerPlayer p,int range){
        var h=blockAim(p,range);
        if(h==null||h.getType()!=HitResult.Type.BLOCK)return null;
        var head=h.getBlockPos().relative(h.getDirection());
        for(int dy=0;dy>=-2;dy--){
            var cell=head.offset(0,dy,0); Vec3 v=Vec3.atBottomCenterOf(cell);
            if(safe(p,v,true)&&clear(p,v.add(0,.9,0)))return v;
        }
        return null;
    }
    static boolean move(ServerPlayer p,Vec3 at){
        if(p.isPassenger()||p.isSleeping()||!safe(p,at,true))return false;
        p.teleportTo(p.serverLevel(),at.x,at.y,at.z,p.getYRot(),p.getXRot());p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.hurtMarked=true;
        return true;
    }
    private Places(){}
}
