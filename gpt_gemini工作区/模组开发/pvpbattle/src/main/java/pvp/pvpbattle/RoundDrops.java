package pvp.pvpbattle;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.UUID;

/** Stamp only newly created drops from this arena round. No ticking, forced chunks or global /kill. */
final class RoundDrops {
    private static final String KEY="pvpbattle_ground_drop_round";
    private static UUID active;
    private static boolean field(ServerLevel level,ItemEntity item) {
        return level==level.getServer().overworld()
            && ArenaBounds.insideXZ(item.getBlockX(),item.getBlockZ())
            && !ArenaBounds.insideCathedral(item.getX(),item.getZ());
    }
    static void join(EntityJoinLevelEvent e) {
        if(!(e.getEntity() instanceof ItemEntity i) || !(e.getLevel() instanceof ServerLevel level)
            || !field(level,i))return;
        var data=i.getPersistentData();
        if(data.hasUUID(KEY)) {
            if(!data.getUUID(KEY).equals(active))e.setCanceled(true);
        } else if(active!=null && !e.loadedFromDisk()){
            data.putUUID(KEY,active);
        }
    }
    static void start(MinecraftServer s) { active=UUID.randomUUID(); sweep(s); }
    static void end(MinecraftServer s) { active=null; sweep(s); }
    private static void sweep(MinecraftServer s) {
        var level=s.overworld();var stale=new ArrayList<ItemEntity>();
        for(Entity e:level.getAllEntities()) {
            if(e instanceof ItemEntity i && !i.isRemoved() && field(level,i) && i.getPersistentData().hasUUID(KEY)
                && !i.getPersistentData().getUUID(KEY).equals(active)) stale.add(i);
        }
        for(var i:stale)i.discard();
    }
    private RoundDrops(){}
}
