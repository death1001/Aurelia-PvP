package pvp.pvpbattle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ScrollLanding {
    private ScrollLanding() {}
    static ScrollRules.Cell find(ServerPlayer anchor, ServerPlayer arriving) {
        var w = anchor.serverLevel();
        var p = anchor.blockPosition();
        double width = Math.max(0.6, arriving.getBbWidth());
        double height = Math.max(1.8, arriving.getBbHeight());
        return ScrollRules.nearby(p.getX(), p.getY(), p.getZ(), w.random::nextInt,
            (x,y,z) -> safe(w, x, y, z, width, height));
    }
    private static boolean safe(ServerLevel w, int x, int y, int z, double width, double height) {
        if (y <= Math.max(-64,w.getMinBuildHeight()) || y+height >= Math.min(2032,w.getMaxBuildHeight())) return false;
        double cx=x+0.5, cz=z+0.5, r=width*0.5;
        AABB box=new AABB(cx-r,y,cz-r,cx+r,y+height,cz+r);
        int xl=(int)Math.floor(box.minX), xh=(int)Math.floor(box.maxX);
        int zl=(int)Math.floor(box.minZ), zh=(int)Math.floor(box.maxZ);
        int top=(int)Math.ceil(box.maxY)-1;
        if (!BattleManager.scrollCircleSafe(cx,cz,r*Math.sqrt(2))) return false;
        // Strict containment, not the border API's AABB-overlap predicate.
        var border=w.getWorldBorder();
        if (box.minX < border.getMinX() || box.maxX > border.getMaxX()
            || box.minZ < border.getMinZ() || box.maxZ > border.getMaxZ()) return false;
        // Shape queries may inspect neighbouring blocks; require a loaded ring before any block read.
        for (int qx=(xl-2)>>4; qx<=(xh+2)>>4; qx++) for (int qz=(zl-2)>>4; qz<=(zh+2)>>4; qz++)
            if (w.getChunkSource().getChunkNow(qx,qz)==null) return false;
        for (int bx=xl; bx<=xh; bx++) for (int bz=zl; bz<=zh; bz++) {
            if (!ArenaBounds.insideXZ(bx,bz) || ArenaBounds.insideCathedral(bx+0.5,bz+0.5)) return false;
            var below=new BlockPos(bx,y-1,bz);
            var base=w.getBlockState(below);
            if (!base.isFaceSturdy(w,below,Direction.UP) || hazard(base)) return false;
            for (int by=y; by<=top; by++)
                if (hazard(w.getBlockState(new BlockPos(bx,by,bz)))) return false;
        }
        // Null entity: never borrow a spectator's noPhysics or a crouching player's shorter box.
        return w.noCollision((Entity)null,box) && w.getEntities((Entity)null,box,
            e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()).isEmpty();
    }
    private static boolean hazard(BlockState s) {
        return !s.getFluidState().isEmpty() || s.is(BlockTags.FIRE) || s.is(Blocks.MAGMA_BLOCK)
            || s.is(Blocks.CACTUS) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.WITHER_ROSE)
            || s.is(Blocks.CAMPFIRE) || s.is(Blocks.SOUL_CAMPFIRE) || s.is(Blocks.POWDER_SNOW)
            || s.is(Blocks.NETHER_PORTAL) || s.is(Blocks.END_PORTAL) || s.is(Blocks.END_GATEWAY)
            || s.is(Blocks.POINTED_DRIPSTONE) || s.is(Blocks.COBWEB) || s.is(Blocks.BUBBLE_COLUMN);
    }
    static void move(ServerPlayer p, ScrollRules.Cell to) {
        p.stopRiding();
        p.connection.teleport(to.x()+0.5,to.y(),to.z()+0.5,p.getYRot(),p.getXRot());
        p.fallDistance=0.0f;
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked=true;
    }
}
