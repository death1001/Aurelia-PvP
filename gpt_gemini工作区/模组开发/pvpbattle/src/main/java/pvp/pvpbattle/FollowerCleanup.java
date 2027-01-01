package pvp.pvpbattle;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Match-scoped lifecycle manager for player followers, summons, and untamed match hero mobs.
 *
 * <ul>
 *   <li>Preserves followers when a player dies during the respawn-allowed phases.</li>
 *   <li>Discards a player's followers immediately upon elimination (non-respawn death,
 *       gauntlet snap elimination, disconnect timeout elimination, or cutoff-crossed respawn).</li>
 *   <li>Discards all match followers and match-spawned untamed hero mobs when the match ends,
 *       before players are teleported back to the hall (so FollowOwnerGoal cannot teleport them into the hall).</li>
 *   <li>Persists a monotonic match id in overworld SavedData and tags match entities in PersistentData
 *       so followers resting in unloaded chunks are intercepted and discarded upon future chunk load.</li>
 * </ul>
 */
final class FollowerCleanup {
    private static final String DATA_NAME = "pvpbattle_follower_ledger";
    private static final String TAG_MATCH_ID = "pvpbattle_match_round";
    private static final String TAG_OWNER_UUID = "pvpbattle_owner_uuid";
    private static final String TAG_OWNER_GEN = "pvpbattle_owner_gen";
    private static final ResourceLocation TRAINING = new ResourceLocation("aurelia","training_ground");

    private static final FollowerCleanupRules.State STATE = new FollowerCleanupRules.State();

    private FollowerCleanup() {}

    static void onServerStarting(MinecraftServer server) {
        STATE.reset();
        if (server == null) return;
        LedgerData ledger = ledgerOf(server);
        if (ledger != null) {
            ledger.clearActiveMatch();
        }
    }

    static void onServerStopping() {
        STATE.reset();
    }

    static void onMatchStarted(MinecraftServer server) {
        if (server == null) return;
        LedgerData ledger = ledgerOf(server);
        long newMatchId = ledger != null ? ledger.beginNewMatch() : (STATE.activeMatchId() + 1L);
        STATE.startMatch(newMatchId);
        // Sweep any stale stamped followers left over from earlier matches.
        sweepLoadedEntities(server);
    }

    /**
     * Must be invoked in BattleManager.stopMatch BEFORE players are teleported back to the hall.
     */
    static void onMatchEnded(MinecraftServer server) {
        boolean wasActive = STATE.isActive();
        if (server != null) {
            LedgerData ledger = ledgerOf(server);
            if (ledger != null) {
                ledger.clearActiveMatch();
            }
            sweepOnMatchEnd(server, wasActive);
        }
        STATE.endMatch();
    }

    static void onPlayerEliminated(@Nullable MinecraftServer server, UUID playerId) {
        if (playerId == null || !STATE.isActive()) return;
        STATE.onPlayerEliminated(playerId);
        if (server != null) {
            sweepLoadedEntities(server);
        }
    }

    static void onPlayerRevived(UUID playerId) {
        if (playerId == null) return;
        STATE.onPlayerRevived(playerId);
    }

    /**
     * Called once per second from BattleManager.onServerTick while a match is running.
     * Stamps newly tamed followers (which spawned untamed) and cleans up any stale ones.
     */
    static void onMatchTick(MinecraftServer server) {
        if (server == null || !STATE.isActive()) return;
        sweepLoadedEntities(server);
    }

    static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (isIgnoredDimension(sl)) return;
        Entity entity = event.getEntity();
        if (!(entity instanceof Mob)) return;

        FollowerCleanupRules.Snapshot snap = snapshotOf(entity);
        FollowerCleanupRules.Decision decision = STATE.evaluate(
            snap, !event.loadedFromDisk(), BattleManager.isRunning()
        );
        switch (decision.action()) {
            case DISCARD -> event.setCanceled(true);
            case STAMP -> applyStamp(entity, decision);
            case KEEP, IGNORE -> {}
        }
    }

    private static void sweepLoadedEntities(MinecraftServer server) {
        boolean running = BattleManager.isRunning();
        for (ServerLevel sl : server.getAllLevels()) {
            if (isIgnoredDimension(sl)) continue;
            List<Entity> toDiscard = new ArrayList<>();
            for (Entity entity : sl.getAllEntities()) {
                if (!(entity instanceof Mob) || entity.isRemoved()) continue;
                FollowerCleanupRules.Snapshot snap = snapshotOf(entity);
                FollowerCleanupRules.Decision decision = STATE.evaluate(snap, false, running);
                switch (decision.action()) {
                    case DISCARD -> toDiscard.add(entity);
                    case STAMP -> applyStamp(entity, decision);
                    case KEEP, IGNORE -> {}
                }
            }
            for (Entity e : toDiscard) {
                if (!e.isRemoved()) {
                    e.discard();
                }
            }
        }
    }

    private static void sweepOnMatchEnd(MinecraftServer server, boolean wasActive) {
        for (ServerLevel sl : server.getAllLevels()) {
            if (isIgnoredDimension(sl)) continue;
            List<Entity> toDiscard = new ArrayList<>();
            for (Entity entity : sl.getAllEntities()) {
                if (!(entity instanceof Mob) || entity.isRemoved()) continue;
                FollowerCleanupRules.Snapshot snap = snapshotOf(entity);
                if (STATE.shouldDiscardOnMatchEnd(snap, wasActive)) {
                    toDiscard.add(entity);
                }
            }
            for (Entity e : toDiscard) {
                if (!e.isRemoved()) {
                    e.discard();
                }
            }
        }
    }

    private static boolean isIgnoredDimension(ServerLevel sl) {
        ResourceLocation dimId = sl.dimension().location();
        return TRAINING.equals(dimId) || "aureliatraining".equals(dimId.getNamespace());
    }

    private static FollowerCleanupRules.Snapshot snapshotOf(Entity entity) {
        boolean isMob = entity instanceof Mob;
        UUID currentOwner = null;
        if (entity instanceof OwnableEntity oe) {
            currentOwner = oe.getOwnerUUID();
        }
        boolean isOwned = currentOwner != null;

        ResourceLocation typeId = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        boolean isUntamedHero = typeId != null && FollowerCleanupRules.isUntamedMatchHeroType(typeId.toString());

        CompoundTag pd = entity.getPersistentData();
        long taggedMatchId = pd.contains(TAG_MATCH_ID) ? pd.getLong(TAG_MATCH_ID) : 0L;
        UUID taggedOwner = pd.hasUUID(TAG_OWNER_UUID) ? pd.getUUID(TAG_OWNER_UUID) : null;
        int taggedOwnerGen = pd.contains(TAG_OWNER_GEN) ? pd.getInt(TAG_OWNER_GEN) : -1;

        return new FollowerCleanupRules.Snapshot(
            isMob,
            isOwned,
            currentOwner,
            isUntamedHero,
            taggedMatchId,
            taggedOwner,
            taggedOwnerGen
        );
    }

    private static void applyStamp(Entity entity, FollowerCleanupRules.Decision decision) {
        CompoundTag pd = entity.getPersistentData();
        pd.putLong(TAG_MATCH_ID, decision.stampMatchId());
        if (decision.stampOwner() != null) {
            pd.putUUID(TAG_OWNER_UUID, decision.stampOwner());
            pd.putInt(TAG_OWNER_GEN, decision.stampOwnerGen());
        } else {
            pd.remove(TAG_OWNER_UUID);
            pd.remove(TAG_OWNER_GEN);
        }
    }

    @Nullable
    private static LedgerData ledgerOf(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        if (overworld == null) return null;
        return overworld.getDataStorage().computeIfAbsent(LedgerData::load, LedgerData::new, DATA_NAME);
    }

    private static final class LedgerData extends SavedData {
        private long lastMatchId = 0L;
        private long activeMatchId = 0L;

        LedgerData() {}

        static LedgerData load(CompoundTag tag) {
            LedgerData d = new LedgerData();
            d.lastMatchId = Math.max(0L, tag.getLong("lastMatchId"));
            d.activeMatchId = Math.max(0L, tag.getLong("activeMatchId"));
            return d;
        }

        long beginNewMatch() {
            lastMatchId++;
            activeMatchId = lastMatchId;
            setDirty();
            return activeMatchId;
        }

        void clearActiveMatch() {
            if (activeMatchId != 0L) {
                activeMatchId = 0L;
                setDirty();
            }
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putLong("lastMatchId", lastMatchId);
            tag.putLong("activeMatchId", activeMatchId);
            return tag;
        }
    }
}
