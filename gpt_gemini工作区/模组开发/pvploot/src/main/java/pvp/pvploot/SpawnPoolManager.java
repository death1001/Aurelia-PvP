package pvp.pvploot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class SpawnPoolManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public record CandidatePoint(
        BlockPos pos,
        Direction facing,
        EnumSet<LootTier> allowedTiers,
        String tag,
        String zoneId
    ) {}

    public record ZoneDef(
        String id,
        String name,
        int quotaCommon,
        int quotaRare,
        int quotaLegendary,
        List<CandidatePoint> points
    ) {}

    private static List<ZoneDef> ZONES = List.of();
    private static Map<BlockPos, CandidatePoint> ALL_BY_POS = Map.of();
    private static Map<Long, List<CandidatePoint>> BY_CHUNK_KEY = Map.of();

    private SpawnPoolManager() {}

    public static Path spawnPointsFile() {
        return FMLPaths.CONFIGDIR.get().resolve("pvploot").resolve("spawn_points.json");
    }

    public static long chunkKey(int cx, int cz) {
        return (((long) cx) << 32) | (cz & 0xFFFFFFFFL);
    }

    public static void reload() {
        Path file = spawnPointsFile();
        if (!Files.exists(file)) {
            ZONES = List.of();
            ALL_BY_POS = Map.of();
            BY_CHUNK_KEY = Map.of();
            LOGGER.info("[pvploot] No spawn_points.json found at {} (manual chest mode only).", file);
            return;
        }

        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject root = GSON.fromJson(raw, JsonObject.class);
            if (root == null || !root.has("zones")) {
                ZONES = List.of();
                ALL_BY_POS = Map.of();
                BY_CHUNK_KEY = Map.of();
                return;
            }

            List<ZoneDef> zones = new ArrayList<>();
            Map<BlockPos, CandidatePoint> byPos = new HashMap<>();
            Map<Long, List<CandidatePoint>> byChunk = new HashMap<>();

            JsonArray zArr = root.getAsJsonArray("zones");
            for (JsonElement zel : zArr) {
                if (!zel.isJsonObject()) continue;
                JsonObject zo = zel.getAsJsonObject();
                String zid = zo.has("id") ? zo.get("id").getAsString() : "zone";
                String zname = zo.has("name") ? zo.get("name").getAsString() : zid;
                JsonObject q = zo.has("quotas") && zo.get("quotas").isJsonObject()
                    ? zo.getAsJsonObject("quotas")
                    : new JsonObject();
                int qCommon = q.has("common") ? Math.max(0, q.get("common").getAsInt()) : 0;
                int qRare = q.has("rare") ? Math.max(0, q.get("rare").getAsInt()) : 0;
                int qLegend = q.has("legendary") ? Math.max(0, q.get("legendary").getAsInt()) : 0;

                List<CandidatePoint> pts = new ArrayList<>();
                JsonArray pArr = zo.getAsJsonArray("points");
                if (pArr != null) {
                    for (JsonElement pel : pArr) {
                        if (!pel.isJsonObject()) continue;
                        JsonObject po = pel.getAsJsonObject();
                        if (!po.has("x") || !po.has("y") || !po.has("z")) continue;
                        BlockPos pos = new BlockPos(po.get("x").getAsInt(), po.get("y").getAsInt(), po.get("z").getAsInt()).immutable();
                        if (byPos.containsKey(pos)) continue;

                        Direction dir = parseFacing(po.has("facing") ? po.get("facing").getAsString() : "north");
                        EnumSet<LootTier> allowed = EnumSet.noneOf(LootTier.class);
                        if (po.has("allowedTiers") && po.get("allowedTiers").isJsonArray()) {
                            for (JsonElement tel : po.getAsJsonArray("allowedTiers")) {
                                allowed.add(LootTier.byId(tel.getAsString()));
                            }
                        }
                        if (allowed.isEmpty()) allowed.add(LootTier.COMMON);

                        String tag = po.has("tag") ? po.get("tag").getAsString() : "general";
                        CandidatePoint cp = new CandidatePoint(pos, dir, allowed, tag, zid);
                        pts.add(cp);
                        byPos.put(pos, cp);
                        long ck = chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
                        byChunk.computeIfAbsent(ck, k -> new ArrayList<>()).add(cp);
                    }
                }
                zones.add(new ZoneDef(zid, zname, qCommon, qRare, qLegend, List.copyOf(pts)));
            }

            ZONES = List.copyOf(zones);
            ALL_BY_POS = Collections.unmodifiableMap(byPos);
            BY_CHUNK_KEY = Collections.unmodifiableMap(byChunk);
            LOGGER.info("[pvploot] Loaded {} zones with {} safe candidate spawn points.", zones.size(), byPos.size());
        } catch (Exception e) {
            LOGGER.error("[pvploot] Failed to load spawn_points.json: {}", e.getMessage());
        }
    }

    private static Direction parseFacing(String s) {
        if (s == null) return Direction.NORTH;
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "south" -> Direction.SOUTH;
            case "east" -> Direction.EAST;
            case "west" -> Direction.WEST;
            default -> Direction.NORTH;
        };
    }

    public static List<ZoneDef> getZones() {
        return ZONES;
    }

    public static boolean isPoolPoint(BlockPos pos) {
        return ALL_BY_POS.containsKey(pos);
    }

    public static Map<BlockPos, CandidatePoint> getAllPoints() {
        return ALL_BY_POS;
    }

    public static List<CandidatePoint> getPointsInChunk(int cx, int cz) {
        return BY_CHUNK_KEY.getOrDefault(chunkKey(cx, cz), List.of());
    }

    /**
     * 按各区域配额随机抽签：优先抽取 legendary -> rare -> common，保证每个候选坐标至多被选中一次。
     */
    public static Map<BlockPos, LootChestSavedData.ActiveSpawn> rollMatchSpawns(RandomSource rng) {
        Map<BlockPos, LootChestSavedData.ActiveSpawn> result = new LinkedHashMap<>();
        LootTier[] priorityOrder = new LootTier[] { LootTier.LEGENDARY, LootTier.RARE, LootTier.COMMON };

        for (ZoneDef zone : ZONES) {
            Set<BlockPos> usedInZone = new HashSet<>();
            for (LootTier tier : priorityOrder) {
                int quota = switch (tier) {
                    case LEGENDARY -> zone.quotaLegendary();
                    case RARE -> zone.quotaRare();
                    case COMMON -> zone.quotaCommon();
                };
                if (quota <= 0) continue;

                List<CandidatePoint> eligible = new ArrayList<>();
                for (CandidatePoint cp : zone.points()) {
                    if (!usedInZone.contains(cp.pos()) && cp.allowedTiers().contains(tier)) {
                        eligible.add(cp);
                    }
                }
                // Fisher-Yates shuffle
                for (int i = eligible.size() - 1; i > 0; i--) {
                    int j = rng.nextInt(i + 1);
                    CandidatePoint tmp = eligible.get(i);
                    eligible.set(i, eligible.get(j));
                    eligible.set(j, tmp);
                }

                int take = Math.min(quota, eligible.size());
                for (int i = 0; i < take; i++) {
                    CandidatePoint picked = eligible.get(i);
                    usedInZone.add(picked.pos());
                    result.put(picked.pos(), new LootChestSavedData.ActiveSpawn(tier, picked.facing(), 0L, zone.id()));
                }
            }
        }
        return result;
    }
}
