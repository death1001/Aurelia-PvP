package pvp.zulantitan.entity;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.zulantitan.ZulanTitanMod;

@Mod.EventBusSubscriber(modid = ZulanTitanMod.MOD_ID)
public final class TitanArena {
    static final Vec3 CENTER = new Vec3(TitanRound.X, TitanRound.Y, TitanRound.Z);
    private static final Map<MinecraftServer, TitanRound> rounds = new WeakHashMap<>();

    // Called by pvpbattle on the server thread. Its rounds end on server shutdown.
    public static void transition(MinecraftServer server, long serial, boolean start) {
        if (!"Aurelia".equals(server.getWorldPath(LevelResource.ROOT)
                .toAbsolutePath().normalize().getFileName().toString())) return;
        ServerLevel level = server.overworld();
        TitanRound slot = rounds.computeIfAbsent(server, ignored -> new TitanRound());
        var previous = slot.id();
        if (start && !slot.begin(serial)) return;
        if (!start) slot.end();
        if (previous != null && level.getEntity(previous) instanceof ZulanTitanEntity old) old.discard();
        if (!start) return;
        level.getChunkAt(BlockPos.containing(CENTER));
        ZulanTitanEntity boss = ZulanTitanMod.ZULAN_TITAN.get().create(level);
        if (boss == null) throw new IllegalStateException("Cannot create arena titan");
        boss.setUUID(slot.id());
        boss.moveTo(CENTER.x, CENTER.y, CENTER.z, 0, 0);
        boss.setHomePos(CENTER);
        boss.arenaGuard = true;
        if (!level.addFreshEntity(boss)) throw new IllegalStateException("Arena titan spawn rejected");
    }

    static void defeated(ZulanTitanEntity boss) {
        TitanRound slot = rounds.get(boss.getServer());
        if (slot != null) slot.defeated(boss.getUUID());
    }

    // A former boss may still be on disk when the match ends far from the arena.
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof ZulanTitanEntity boss) || !boss.arenaGuard) return;
        TitanRound slot = rounds.get(level.getServer());
        if (level != level.getServer().overworld() || slot == null || !slot.accepts(boss.getUUID())
                || boss.isDeadOrDying()) event.setCanceled(true);
    }
}
