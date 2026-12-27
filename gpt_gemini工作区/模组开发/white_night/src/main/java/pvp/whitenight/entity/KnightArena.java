package pvp.whitenight.entity;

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
import pvp.whitenight.WhiteNightMod;

@Mod.EventBusSubscriber(modid = WhiteNightMod.MOD_ID)
public final class KnightArena {
    static final Vec3 CENTER = new Vec3(KnightRound.X, KnightRound.Y, KnightRound.Z);
    private static final Map<MinecraftServer, KnightRound> rounds = new WeakHashMap<>();

    // Called by pvpbattle on the server thread. Its rounds end on server shutdown.
    public static void transition(MinecraftServer server, long serial, boolean start) {
        if (!"Aurelia".equals(server.getWorldPath(LevelResource.ROOT)
                .toAbsolutePath().normalize().getFileName().toString())) return;
        ServerLevel level = server.overworld();
        KnightRound slot = rounds.computeIfAbsent(server, ignored -> new KnightRound());
        var previous = slot.id();
        if (start && !slot.begin(serial)) return;
        if (!start) slot.end();
        if (previous != null && level.getEntity(previous) instanceof VesperCantorEntity old) old.discard();
        if (!start) return;
        level.getChunkAt(BlockPos.containing(CENTER));
        VesperCantorEntity boss = WhiteNightMod.VESPER_CANTOR.get().create(level);
        if (boss == null) throw new IllegalStateException("Cannot create arena knight");
        boss.setUUID(slot.id());
        boss.moveTo(CENTER.x, CENTER.y, CENTER.z, 0, 0);
        boss.yBodyRot = boss.yHeadRot = 0;
        boss.setHomePos(CENTER);
        boss.arenaGuard = true;
        if (!level.addFreshEntity(boss)) throw new IllegalStateException("Arena knight spawn rejected");
    }

    static void defeated(VesperCantorEntity boss) {
        KnightRound slot = rounds.get(boss.getServer());
        if (slot != null) slot.defeated(boss.getUUID());
    }

    // A former boss may still be on disk when the match ends far from the arena.
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof VesperCantorEntity boss) || !boss.arenaGuard) return;
        KnightRound slot = rounds.get(level.getServer());
        if (level != level.getServer().overworld() || slot == null || !slot.accepts(boss.getUUID())
                || boss.isDeadOrDying()) event.setCanceled(true);
    }
}
