package pvp.pvpbattle;

import com.mojang.logging.LogUtils;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * 为首次进入奥瑞利亚 PvP 世界的新玩家自动注入预探索完整的 FTB Chunks 地图缓存：
 * 1. 主通道：MapManager.startUp(serverId) 时，若匹配奥瑞利亚存档 UUID 且本地缓存缺失/不完整，直接落盘预探索数据；
 * 2. 兜底通道：若服务器更换了 FTB Teams UUID，但玩家进入主世界奥瑞利亚坐标范围且地图未探索，自动注入并热重载 MapManager。
 * 严格保留玩家已有的 waypoints.json 与其他维度记录，不污染其他存档。
 */
public final class FtbMapCacheSeeder {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final UUID AURELIA_SERVER_ID = UUID.fromString("96316f7c-8d4f-4536-a47f-73fc1f9eb086");

    private static final String RESOURCE_ROOT = "/assets/pvpbattle/aurelia_map_seed/";
    private static final String MANIFEST_PATH = RESOURCE_ROOT + "manifest.txt";
    private static final String STAMP_FILE = "aurelia_seed_v1.stamp";

    private static final Set<UUID> CHECKED_THIS_SESSION = Collections.synchronizedSet(new HashSet<>());
    private static int tickCooldown = 0;

    private FtbMapCacheSeeder() {}

    public static void resetSession() {
        CHECKED_THIS_SESSION.clear();
        tickCooldown = 0;
    }

    private static boolean isAutoSeedEnabled() {
        if (Boolean.getBoolean("pvpbattle.map.fillgaps")) {
            return false;
        }
        try {
            return PvpBattleConfig.AUTO_SEED_AURELIA_MAP_CACHE.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    /**
     * 在 MapManager.startUp(serverId) 头部调用（MapManager 尚未读取磁盘文件）。
     */
    public static void seedBeforeMapManagerStartup(UUID serverId) {
        if (serverId == null || !isAutoSeedEnabled()) return;
        if (!AURELIA_SERVER_ID.equals(serverId)) return;
        try {
            Path dir = FMLPaths.GAMEDIR.get().resolve("local/ftbchunks/data/" + serverId);
            if (seedDirectoryIfNeeded(serverId, dir)) {
                CHECKED_THIS_SESSION.add(serverId);
            }
        } catch (Throwable t) {
            LOGGER.warn("PvpBattle: Failed to seed Aurelia FTB Chunks map cache on startup", t);
        }
    }

    /**
     * 客户端 tick 兜底：处理服务端更换 UUID（例如全新服务端导入奥瑞利亚区域文件）的场景。
     */
    public static void tickClientFallback(Minecraft mc) {
        if (!isAutoSeedEnabled() || !ModList.get().isLoaded("ftbchunks")) return;
        if (mc == null || mc.player == null || mc.level == null) return;
        if (++tickCooldown < 40) return;
        tickCooldown = 0;

        LocalPlayer p = mc.player;
        if (p.level().dimension() != Level.OVERWORLD) return;
        boolean inAureliaBox = p.getX() >= 13100.0D && p.getX() <= 15500.0D
            && p.getZ() >= -3550.0D && p.getZ() <= -1150.0D;
        boolean battleActive = PvpBattleClient.currentBattleState() != null
            && PvpBattleClient.currentBattleState().mode() != BattleManager.MODE_IDLE;
        if (!inAureliaBox && !battleActive) return;

        FtbBridge.tryLiveSeedIfNeeded();
    }

    private static List<String> loadManifest() {
        try (InputStream in = FtbMapCacheSeeder.class.getResourceAsStream(MANIFEST_PATH)) {
            if (in == null) return List.of();
            List<String> lines = new ArrayList<>();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String s = line.trim();
                    if (!s.isEmpty() && !s.startsWith("#")) {
                        lines.add(s);
                    }
                }
            }
            return lines;
        } catch (IOException e) {
            LOGGER.warn("PvpBattle: Failed reading map seed manifest", e);
            return List.of();
        }
    }

    static boolean seedDirectoryIfNeeded(UUID serverId, Path dir) throws IOException {
        List<String> manifest = loadManifest();
        if (manifest.isEmpty()) return false;

        Path stamp = dir.resolve(STAMP_FILE);
        Set<String> bundledZips = new HashSet<>();
        for (String rel : manifest) {
            if (rel.startsWith("minecraft_overworld/") && rel.endsWith(".zip")) {
                bundledZips.add(rel.substring("minecraft_overworld/".length()));
            }
        }
        if (bundledZips.isEmpty()) return false;

        Path overworldDir = dir.resolve("minecraft_overworld");
        boolean hasBlockMap = Files.isRegularFile(dir.resolve("block_map.txt"));
        int existingBundledCount = 0;
        int nonBundledCount = 0;
        if (Files.isDirectory(overworldDir)) {
            try (Stream<Path> s = Files.list(overworldDir)) {
                for (Path p : (Iterable<Path>) s::iterator) {
                    String name = p.getFileName().toString();
                    if (!name.endsWith(".zip")) continue;
                    if (bundledZips.contains(name)) {
                        existingBundledCount++;
                    } else {
                        nonBundledCount++;
                    }
                }
            }
        }

        // 若已打过本版本种子标记且大部分区域都在，说明已注入过，直接放行保留后续更新
        if (Files.isRegularFile(stamp) && existingBundledCount >= bundledZips.size() - 2) {
            return false;
        }

        // 判断是否需要注入：
        // 1) 全新玩家目录（无 block_map.txt）；
        // 2) 尚未探索完奥瑞利亚且目录下最多只有少量临时出生点区域（<= 4 个，防止破坏玩家在别的普通生存世界的缓存）；
        boolean freshDir = !hasBlockMap;
        boolean safeToSeed = freshDir
            || (nonBundledCount <= 4 && (existingBundledCount < bundledZips.size() || !Files.isRegularFile(stamp)));
        if (!safeToSeed) {
            return false;
        }

        // 若目录中存在少量临时出生点区域（如刚进世界在 0,0 生成的 1~4 个区域），在替换 block_map.txt 前清理以避免方块索引错乱
        if (nonBundledCount > 0 && Files.isDirectory(overworldDir)) {
            try (Stream<Path> s = Files.list(overworldDir)) {
                for (Path p : (Iterable<Path>) s::iterator) {
                    String name = p.getFileName().toString();
                    if (name.endsWith(".zip") && !bundledZips.contains(name)) {
                        Files.deleteIfExists(p);
                    }
                }
            }
        }

        Files.createDirectories(overworldDir);

        // 1. 合并 dimensions.txt（保留用户原有其他维度，如 aurelia:training_ground）
        LinkedHashSet<String> dims = new LinkedHashSet<>();
        Path dimFile = dir.resolve("dimensions.txt");
        if (Files.isRegularFile(dimFile)) {
            for (String line : Files.readAllLines(dimFile, StandardCharsets.UTF_8)) {
                String t = line.trim();
                if (!t.isEmpty()) dims.add(t);
            }
        }
        dims.add("minecraft:overworld");

        int written = 0;
        for (String rel : manifest) {
            if (rel.equals("dimensions.txt")) {
                try (InputStream in = FtbMapCacheSeeder.class.getResourceAsStream(RESOURCE_ROOT + rel)) {
                    if (in != null) {
                        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = br.readLine()) != null) {
                                String t = line.trim();
                                if (!t.isEmpty()) dims.add(t);
                            }
                        }
                    }
                }
                continue;
            }
            // 严禁覆盖用户路标文件
            if (rel.endsWith("waypoints.json")) continue;

            try (InputStream in = FtbMapCacheSeeder.class.getResourceAsStream(RESOURCE_ROOT + rel)) {
                if (in == null) continue;
                Path target = dir.resolve(rel);
                if (target.getParent() != null) {
                    Files.createDirectories(target.getParent());
                }
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                written++;
            }
        }

        Files.write(dimFile, dims, StandardCharsets.UTF_8);
        Files.writeString(stamp, "seeded-v1:" + serverId + ":" + written + "\n", StandardCharsets.UTF_8);
        LOGGER.info("PvpBattle: Seeded pre-explored Aurelia FTB Chunks map cache ({} files) for serverId={}", written, serverId);
        return true;
    }

    /**
     * 隔离 FTB Chunks 类引用，防止未安装 ftbchunks 时触发 NoClassDefFoundError。
     */
    private static final class FtbBridge {
        private static void tryLiveSeedIfNeeded() {
            try {
                Optional<MapManager> opt = MapManager.getInstance();
                if (opt.isEmpty()) return;
                MapManager mgr = opt.get();
                UUID serverId = mgr.getServerId();
                if (serverId == null || !CHECKED_THIS_SESSION.add(serverId)) return;

                Path dir = FMLPaths.GAMEDIR.get().resolve("local/ftbchunks/data/" + serverId);
                List<String> manifest = loadManifest();
                if (manifest.isEmpty()) return;
                if (Files.isRegularFile(dir.resolve(STAMP_FILE))) return;

                // 若当前已有足够多奥瑞利亚区域，直接跳过
                Path owDir = dir.resolve("minecraft_overworld");
                if (Files.isDirectory(owDir)) {
                    long existingZips;
                    try (Stream<Path> s = Files.list(owDir)) {
                        existingZips = s.filter(p -> p.getFileName().toString().endsWith(".zip")).count();
                    }
                    if (existingZips >= 20) return;
                }

                // 安全关闭当前 MapManager、落盘预探索缓存并热重启
                MapManager.shutdown();
                boolean seeded = seedDirectoryIfNeeded(serverId, dir);
                MapManager.startUp(serverId);
                MapDimension.clearCurrentDimension();
                if (seeded) {
                    LOGGER.info("PvpBattle: Live-reloaded FTB Chunks MapManager with Aurelia pre-explored cache for serverId={}", serverId);
                }
            } catch (Throwable t) {
                LOGGER.warn("PvpBattle: Live Aurelia map cache seed skipped due to error", t);
            }
        }
    }
}
