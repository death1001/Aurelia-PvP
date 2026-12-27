package pvp.pvploot;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

import java.util.*;

public final class LootChestSavedData extends SavedData {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String DATA_NAME = "pvploot_chests";

    public static final class ChestEntry {
        public LootTier tier;
        public long openedMatchId;

        public ChestEntry(LootTier tier, long openedMatchId) {
            this.tier = tier;
            this.openedMatchId = openedMatchId;
        }
    }

    public static final class ActiveSpawn {
        public LootTier tier;
        public Direction facing;
        public long openedMatchId;
        public String zoneId;

        public ActiveSpawn(LootTier tier, Direction facing, long openedMatchId, String zoneId) {
            this.tier = tier;
            this.facing = facing;
            this.openedMatchId = openedMatchId;
            this.zoneId = zoneId;
        }
    }

    public record ScanHit(BlockPos pos, LootTier tier, double distSqr) {}

    private long currentMatchId = 1L;
    // OP 手动摆放且不在 spawn_points.json 中的常驻宝箱
    private final Map<BlockPos, ChestEntry> manualChests = new HashMap<>();
    // 本局由 spawn_points.json 随机抽签激活的宝箱
    private final Map<BlockPos, ActiveSpawn> activeSpawns = new HashMap<>();
    // 曾由点位池放置过的历史坐标（防止改完 spawn_points.json 后旧点位残留）
    private final Set<BlockPos> managedHistory = new HashSet<>();
    private final Map<Long,Set<BlockPos>> historyByChunk = new HashMap<>();
    private void remember(BlockPos p) {
        if (managedHistory.add(p)) historyByChunk.computeIfAbsent(
            net.minecraft.world.level.ChunkPos.asLong(p.getX() >> 4,p.getZ() >> 4),k->new HashSet<>()).add(p);
    }

    public static LootChestSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(LootChestSavedData::load, LootChestSavedData::new, DATA_NAME);
    }

    public long getCurrentMatchId() {
        return currentMatchId;
    }

    public boolean isManagedPosition(BlockPos pos) {
        BlockPos imm = pos.immutable();
        return activeSpawns.containsKey(imm) || managedHistory.contains(imm) || SpawnPoolManager.isPoolPoint(imm);
    }

    public void registerManualChest(BlockPos pos, LootTier tier) {
        BlockPos imm = pos.immutable();
        if (isManagedPosition(imm)) return;
        ChestEntry existing = manualChests.get(imm);
        if (existing != null && existing.tier == tier) return;
        manualChests.put(imm, new ChestEntry(tier, 0L));
        setDirty();
    }

    public void syncChestState(BlockPos pos, LootTier tier, long openedMatchId) {
        BlockPos imm = pos.immutable();
        ActiveSpawn active = activeSpawns.get(imm);
        if (active != null) {
            if (active.tier == tier && active.openedMatchId != openedMatchId) {
                active.openedMatchId = openedMatchId;
                setDirty();
            }
            return;
        }
        if (SpawnPoolManager.isPoolPoint(imm) || managedHistory.contains(imm)) return;
        ChestEntry existing = manualChests.get(imm);
        if (existing != null && existing.tier == tier && existing.openedMatchId == openedMatchId) return;
        manualChests.put(imm, new ChestEntry(tier, openedMatchId));
        setDirty();
    }

    public void removeChest(BlockPos pos) {
        BlockPos imm = pos.immutable();
        boolean dirty = manualChests.remove(imm) != null;
        if (activeSpawns.remove(imm) != null) dirty = true;
        if (dirty) setDirty();
    }

    public void markOpened(BlockPos pos, LootTier tier) {
        BlockPos imm = pos.immutable();
        ActiveSpawn active = activeSpawns.get(imm);
        if (active != null) {
            active.openedMatchId = currentMatchId;
            setDirty();
            return;
        }
        manualChests.put(imm, new ChestEntry(tier, currentMatchId));
        setDirty();
    }

    private static Block blockForTier(LootTier tier) {
        return switch (tier) {
            case COMMON -> PvpLootMod.COMMON_CHEST.get();
            case RARE -> PvpLootMod.RARE_CHEST.get();
            case LEGENDARY -> PvpLootMod.LEGENDARY_CHEST.get();
        };
    }

    /**
     * 安全同步单个区块内所有受点位池管理的坐标（绝对防破坏护盾）：
     * - 中签点：仅当当前为空气或旧战利品箱时才放置/更新，绝不覆盖玩家或建筑原有方块；
     * - 未中签点：仅当当前为 pvploot:*_loot_chest 时才清空为空气，绝不误删任何非宝箱方块。
     */
    public void syncChunkSpawns(ServerLevel level, int cx, int cz) {
        Set<BlockPos> candidates = new HashSet<>();
        for (SpawnPoolManager.CandidatePoint cp : SpawnPoolManager.getPointsInChunk(cx, cz)) {
            candidates.add(cp.pos());
        }
        candidates.addAll(historyByChunk.getOrDefault(net.minecraft.world.level.ChunkPos.asLong(cx,cz), Collections.emptySet()));
        if (candidates.isEmpty()) return;

        for (BlockPos pos : candidates) {
            if (!level.isLoaded(pos)) continue;
            syncSingleManagedPos(level, pos);
        }
    }

    private void syncSingleManagedPos(ServerLevel level, BlockPos pos) {
        BlockState current = level.getBlockState(pos);
        ActiveSpawn active = activeSpawns.get(pos);

        if (active != null) {
            Block targetBlock = blockForTier(active.tier);
            boolean shouldBeOpened = (active.openedMatchId == currentMatchId);

            if (current.isAir() || current.getBlock() instanceof LootChestBlock) {
                BlockState desired = targetBlock.defaultBlockState()
                    .setValue(LootChestBlock.FACING, active.facing)
                    .setValue(LootChestBlock.OPENED, shouldBeOpened);
                if (!current.equals(desired)) {
                    PvpLootMod.INTERNAL_SYNC.set(true);
                    try {
                        level.setBlock(pos, desired, 3);
                    } finally {
                        PvpLootMod.INTERNAL_SYNC.set(false);
                    }
                }
                if (level.getBlockEntity(pos) instanceof LootChestBlockEntity be) {
                    if (be.getOpenedMatchId() != active.openedMatchId) {
                        if (!shouldBeOpened) be.clearContent();
                        be.setOpenedMatchId(active.openedMatchId);
                    }
                }
            } else {
                LOGGER.warn("[pvploot] Skipped placing chest at {} because block {} occupies it (building protection).", pos, current.getBlock());
            }
        } else {
            // 本局未中签：仅移除旧局残留的战利品宝箱
            if (current.getBlock() instanceof LootChestBlock) {
                PvpLootMod.INTERNAL_SYNC.set(true);
                try {
                    if (level.getBlockEntity(pos) instanceof LootChestBlockEntity be) {
                        be.clearContent();
                    }
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                } finally {
                    PvpLootMod.INTERNAL_SYNC.set(false);
                }
            }
        }
    }

    public int clearAllPoolSpawned(ServerLevel level) {
        int removed = 0;
        Set<BlockPos> allManaged = new HashSet<>(managedHistory);
        allManaged.addAll(activeSpawns.keySet());
        allManaged.addAll(SpawnPoolManager.getAllPoints().keySet());

        activeSpawns.clear();
        for (BlockPos pos : allManaged) {
            if (!level.isLoaded(pos)) continue;
            BlockState st = level.getBlockState(pos);
            if (st.getBlock() instanceof LootChestBlock) {
                PvpLootMod.INTERNAL_SYNC.set(true);
                try {
                    if (level.getBlockEntity(pos) instanceof LootChestBlockEntity be) {
                        be.clearContent();
                    }
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    removed++;
                } finally {
                    PvpLootMod.INTERNAL_SYNC.set(false);
                }
            }
        }
        setDirty();
        return removed;
    }

    public long startNewMatch(ServerLevel level, boolean rollSpawnPool) {
        currentMatchId++;

        if (rollSpawnPool && !SpawnPoolManager.getZones().isEmpty()) {
            // 把上一局的激活点并入历史集合，确保未中签点位在已加载/后续加载区块被清理
            activeSpawns.keySet().forEach(this::remember);
            SpawnPoolManager.getAllPoints().keySet().forEach(this::remember);

            activeSpawns.clear();
            activeSpawns.putAll(SpawnPoolManager.rollMatchSpawns(level.random));
            activeSpawns.keySet().forEach(this::remember);

            // 仅同步当前已加载区块，未加载区块由 ChunkEvent.Load 懒同步（0 延迟开局）
            for (BlockPos pos : managedHistory) {
                if (level.getChunkSource().getChunkNow(pos.getX() >> 4,pos.getZ() >> 4) != null) {
                    syncSingleManagedPos(level, pos);
                }
            }
        }

        // 同时重置 OP 手摆常驻箱（已加载区块立即恢复未开态）
        List<BlockPos> staleManual = new ArrayList<>();
        for (BlockPos pos : manualChests.keySet()) {
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LootChestBlock) {
                if (state.getValue(LootChestBlock.OPENED)) {
                    level.setBlock(pos, state.setValue(LootChestBlock.OPENED, false), 3);
                }
            } else {
                staleManual.add(pos);
            }
        }
        for (BlockPos p : staleManual) manualChests.remove(p);

        setDirty();
        return currentMatchId;
    }

    public List<ScanHit> findNearbyUnopened(ServerLevel level, BlockPos center, double radius, int maxCount) {
        double maxDistSqr = radius * radius;
        List<ScanHit> hits = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();

        // 1. 本局随机激活的候选池宝箱（仅未开启）
        for (Map.Entry<BlockPos, ActiveSpawn> en : activeSpawns.entrySet()) {
            ActiveSpawn sp = en.getValue();
            if (sp.openedMatchId == currentMatchId) continue;
            BlockPos pos = en.getKey();
            double d2 = pos.distSqr(center);
            if (d2 > maxDistSqr) continue;
            hits.add(new ScanHit(pos, sp.tier, d2));
            seen.add(pos);
        }

        // 2. OP 手摆常驻箱（仅未开启）
        List<BlockPos> staleManual = null;
        for (Map.Entry<BlockPos, ChestEntry> en : manualChests.entrySet()) {
            BlockPos pos = en.getKey();
            if (seen.contains(pos)) continue;
            ChestEntry entry = en.getValue();
            if (entry.openedMatchId == currentMatchId) continue;
            double d2 = pos.distSqr(center);
            if (d2 > maxDistSqr) continue;
            if (level.isLoaded(pos) && !(level.getBlockState(pos).getBlock() instanceof LootChestBlock)) {
                if (staleManual == null) staleManual = new ArrayList<>();
                staleManual.add(pos);
                continue;
            }
            hits.add(new ScanHit(pos, entry.tier, d2));
        }

        if (staleManual != null) {
            for (BlockPos p : staleManual) manualChests.remove(p);
            setDirty();
        }

        hits.sort(Comparator.comparingDouble(ScanHit::distSqr));
        if (hits.size() > maxCount) {
            return new ArrayList<>(hits.subList(0, maxCount));
        }
        return hits;
    }

    public Map<LootTier, int[]> getSummaryCounts() {
        // [activeTotal, unopenedThisMatch]
        Map<LootTier, int[]> res = new EnumMap<>(LootTier.class);
        for (LootTier t : LootTier.values()) res.put(t, new int[] { 0, 0 });
        for (ActiveSpawn sp : activeSpawns.values()) {
            int[] arr = res.get(sp.tier);
            arr[0]++;
            if (sp.openedMatchId != currentMatchId) arr[1]++;
        }
        for (ChestEntry e : manualChests.values()) {
            int[] arr = res.get(e.tier);
            arr[0]++;
            if (e.openedMatchId != currentMatchId) arr[1]++;
        }
        return res;
    }

    public int getActivePoolCount() {
        return activeSpawns.size();
    }

    public int getManualCount() {
        return manualChests.size();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("currentMatchId", currentMatchId);

        ListTag manualList = new ListTag();
        for (Map.Entry<BlockPos, ChestEntry> en : manualChests.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putLong("pos", en.getKey().asLong());
            c.putString("tier", en.getValue().tier.id);
            c.putLong("opened", en.getValue().openedMatchId);
            manualList.add(c);
        }
        tag.put("chests", manualList);

        ListTag activeList = new ListTag();
        for (Map.Entry<BlockPos, ActiveSpawn> en : activeSpawns.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putLong("pos", en.getKey().asLong());
            c.putString("tier", en.getValue().tier.id);
            c.putString("facing", en.getValue().facing.getName());
            c.putLong("opened", en.getValue().openedMatchId);
            c.putString("zone", en.getValue().zoneId == null ? "" : en.getValue().zoneId);
            activeList.add(c);
        }
        tag.put("activeSpawns", activeList);

        long[] histArr = new long[managedHistory.size()];
        int idx = 0;
        for (BlockPos p : managedHistory) histArr[idx++] = p.asLong();
        tag.putLongArray("managedHistory", histArr);
        return tag;
    }

    public static LootChestSavedData load(CompoundTag tag) {
        LootChestSavedData data = new LootChestSavedData();
        data.currentMatchId = Math.max(1L, tag.getLong("currentMatchId"));

        ListTag manualList = tag.getList("chests", Tag.TAG_COMPOUND);
        for (int i = 0; i < manualList.size(); i++) {
            CompoundTag c = manualList.getCompound(i);
            data.manualChests.put(
                BlockPos.of(c.getLong("pos")),
                new ChestEntry(LootTier.byId(c.getString("tier")), c.getLong("opened"))
            );
        }

        ListTag activeList = tag.getList("activeSpawns", Tag.TAG_COMPOUND);
        for (int i = 0; i < activeList.size(); i++) {
            CompoundTag c = activeList.getCompound(i);
            Direction f = Direction.byName(c.getString("facing"));
            if (f == null || f.getAxis() == Direction.Axis.Y) f = Direction.NORTH;
            data.activeSpawns.put(
                BlockPos.of(c.getLong("pos")),
                new ActiveSpawn(LootTier.byId(c.getString("tier")), f, c.getLong("opened"), c.getString("zone"))
            );
        }

        for (long l : tag.getLongArray("managedHistory")) {
            data.remember(BlockPos.of(l));
        }
        return data;
    }
}
