package pvp.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("aureliabounds")
@Mod.EventBusSubscriber(modid="aureliabounds")
public final class Boundary {
    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)
            || p.isCreative() || p.isSpectator() || !p.isAlive() || p.isRemoved()) return;
        ServerLevel world = p.serverLevel();
        if (world.dimension()!=Level.OVERWORLD || Arena.inside(p.getX(),p.getY(),p.getZ())) return;
        if (!"Aurelia".equals(world.getServer().getWorldPath(LevelResource.ROOT)
                .toAbsolutePath().normalize().getFileName().toString())) return;
        Arena.Tower[] targets=Arena.nearest(p.getX(),p.getZ());
        // Try the four nearest towers first. Rotate one fallback per tick if all are blocked.
        for(int i=0;i<5;i++) {
            Arena.Tower t=targets[i<4 ? i : 4 + Math.floorMod(p.tickCount, targets.length-4)];
            world.getChunk(t.x()>>4,t.z()>>4);
            for(int y:new int[]{t.roof(),t.deck()}) {
                BlockPos pos=new BlockPos(t.x(),y,t.z());
                if(!world.getBlockState(pos.below()).isCollisionShapeFullBlock(world,pos.below())
                    || !world.isEmptyBlock(pos) || !world.isEmptyBlock(pos.above())
                    || !world.isEmptyBlock(pos.above(2))) continue;
                p.stopRiding();
                if(p.isFallFlying()) p.stopFallFlying();
                p.teleportTo(world,t.x()+0.5,y,t.z()+0.5,p.getYRot(),p.getXRot());
                p.setDeltaMovement(0,0,0);
                p.hurtMarked=true;
                p.fallDistance=0;
                p.displayClientMessage(Component.literal("已越过城墙边界，返回附近哨塔"),true);
                return;
            }
        }
    }
}

