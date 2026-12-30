package pvp.pvpbattle;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 复用 aureliabounds :: Arena.java 的真实奥瑞利亚城墙边界与白昼圣殿排除逻辑。
 */
public final class ArenaBounds {
    public static final double INITIAL_CENTER_X = 14304.0D;
    public static final double INITIAL_CENTER_Z = -2352.0D;
    public static final double INITIAL_RADIUS = 1080.0D;

    // 白昼圣殿（集结大厅）与安全落点缓冲
    public static final double HALL_SPAWN_X = 13680.5D;
    public static final double HALL_SPAWN_Y = 75.0D;
    public static final double HALL_SPAWN_Z = -2335.5D;

    private static final Gson GSON = new Gson();
    private static List<BlockPos> AIR_ROADS=List.of();
    static List<BlockPos> airdropRoads(){return AIR_ROADS;}
    private static List<BlockPos> CACHED_SAFE_SPOTS = List.of();

    public record Landmark(String name, double x, double z, double spread, double weight) {}
    public record MatchAnchor(String name, double x, double z, double spread) {}

    // 奥瑞利亚城墙内 6 大标志性战斗建筑群（均严格避开白昼圣殿集结大厅）
    public static final List<Landmark> LANDMARKS = List.of(
        new Landmark("圣都·帝国宫殿与星辉圣堂", 14277.0D, -2831.0D, 120.0D, 3.0D),
        new Landmark("东侧·云上树城", 14830.0D, -2844.0D, 110.0D, 2.5D),
        new Landmark("西侧·黑石浮空要塞", 13823.0D, -2843.0D, 85.0D, 2.5D),
        new Landmark("南侧·冒险者商贸小镇", 14238.0D, -1767.0D, 115.0D, 2.3D),
        new Landmark("圣都·山城街区与空中花园", 14180.0D, -2450.0D, 130.0D, 2.0D),
        new Landmark("圣都·椭圆形跑马场", 14638.0D, -2435.0D, 95.0D, 1.7D)
    );

    // 88% 对局主轴向标志建筑收敛，12% 保留自由随机惊喜圈
    private static final double LANDMARK_BIAS_CHANCE = 0.88D;

    private ArenaBounds() {}

    public static boolean insideXZ(int x, int z) {
        if (z < -3357 || z > -1347) return false;
        int west = z <= -3190 ? 13667 : z <= -2814 ? 13579 : 13299;
        int east = z <= -2371 ? 15309 : z <= -1699 ? 15061 : 14733;
        return x >= west && x <= east;
    }

    public static boolean inset(int x, int z, int margin) {
        return margin >= 0
            && insideXZ(x - margin, z - margin)
            && insideXZ(x + margin, z + margin);
    }

    public static boolean insideCathedral(double x, double z) {
        return x >= 13516.0D && x <= 13844.0D && z >= -2548.0D && z <= -2060.0D;
    }

    /**
     * 开局抽选本局大概率收敛的标志性建筑锚点（88% 权重抽选 6 大地标建筑，12% 自由随机）。
     */
    public static MatchAnchor pickMatchLandmarkAnchor(RandomSource rng) {
        if (rng.nextDouble() >= LANDMARK_BIAS_CHANCE) {
            return null;
        }
        double totalWeight = 0.0D;
        for (Landmark lm : LANDMARKS) totalWeight += lm.weight();
        double roll = rng.nextDouble() * totalWeight;
        Landmark chosen = LANDMARKS.get(0);
        for (Landmark lm : LANDMARKS) {
            roll -= lm.weight();
            if (roll <= 0.0D) {
                chosen = lm;
                break;
            }
        }
        // 在地标建筑群内部微随机偏移，避免每次决赛圈落在完全相同的单个方块
        for (int i = 0; i < 40; i++) {
            double ang = rng.nextDouble() * Math.PI * 2.0D;
            double dist = Math.sqrt(rng.nextDouble()) * chosen.spread() * 0.65D;
            double ax = chosen.x() + Math.cos(ang) * dist;
            double az = chosen.z() + Math.sin(ang) * dist;
            if (inset((int) Math.round(ax), (int) Math.round(az), 48) && !insideCathedral(ax, az)) {
                return new MatchAnchor(chosen.name(), ax, az, chosen.spread());
            }
        }
        return new MatchAnchor(chosen.name(), chosen.x(), chosen.z(), chosen.spread());
    }

    /**
     * 嵌套圆随机抽选下一阶段安全区圆心：
     * - 100% 满足 dist(old, new) <= curR - nextR（绝不跳出旧圈）
     * - 始终位于城墙内部（inset 校验）
     * - 第 3 圈及以后避开白昼圣殿大厅区域
     * - 优先向本局选定的标志性建筑锚点逐步牵引收敛，大幅减少决赛圈落在空旷野外的概率
     */
    public static double[] pickNextCenter(double curX, double curZ, double curR, double nextR, int nextPhase, MatchAnchor anchor, RandomSource rng) {
        double maxShift = Math.max(0.0D, curR - nextR);
        if (maxShift < 1.0D) {
            return new double[] { curX, curZ };
        }
        int wallMargin = Math.max(36, (int) Math.min(150.0D, nextR * 0.40D));
        boolean avoidCathedral = nextPhase >= 3;

        // 1. 优先：向标志建筑锚点牵引收敛
        if (anchor != null) {
            double dx = anchor.x() - curX;
            double dz = anchor.z() - curZ;
            double distToAnchor = Math.hypot(dx, dz);
            double usableShift = maxShift * 0.985D;

            if (distToAnchor <= usableShift) {
                // 锚点已在本轮可达范围内：围绕地标建筑微随机落点（随阶段缩小抖动，稳稳锁定建筑群）
                double jitter = Math.min(anchor.spread() * (nextPhase >= 4 ? 0.28D : 0.45D), usableShift * 0.35D);
                for (int attempt = 0; attempt < 90; attempt++) {
                    double ang = rng.nextDouble() * Math.PI * 2.0D;
                    double r = Math.sqrt(rng.nextDouble()) * jitter;
                    double nx = anchor.x() + Math.cos(ang) * r;
                    double nz = anchor.z() + Math.sin(ang) * r;
                    if (Math.hypot(nx - curX, nz - curZ) > usableShift) continue;
                    if (!inset((int) Math.round(nx), (int) Math.round(nz), wallMargin)) continue;
                    if (avoidCathedral && insideCathedral(nx, nz)) continue;
                    return new double[] { nx, nz };
                }
                if (insideXZ((int) Math.round(anchor.x()), (int) Math.round(anchor.z()))
                    && (!avoidCathedral || !insideCathedral(anchor.x(), anchor.z()))) {
                    return new double[] { anchor.x(), anchor.z() };
                }
            } else {
                // 锚点距离超出单轮最大位移（如第 1 圈向云上树城/黑石要塞/冒险者小镇推进）：沿方向大步牵引 + 轻微偏角
                double baseAngle = Math.atan2(dz, dx);
                for (int attempt = 0; attempt < 90; attempt++) {
                    double angleSpread = attempt < 50 ? Math.toRadians(14.0D) : Math.toRadians(30.0D);
                    double ang = baseAngle + (rng.nextDouble() * 2.0D - 1.0D) * angleSpread;
                    double step = usableShift * (0.86D + rng.nextDouble() * 0.13D);
                    double nx = curX + Math.cos(ang) * step;
                    double nz = curZ + Math.sin(ang) * step;
                    if (!inset((int) Math.round(nx), (int) Math.round(nz), wallMargin)) continue;
                    if (avoidCathedral && insideCathedral(nx, nz)) continue;
                    return new double[] { nx, nz };
                }
                // 放宽 wallMargin 再尝试牵引（确保能顺利逼近靠城墙的云上树城/黑石要塞/南镇）
                for (int attempt = 0; attempt < 60; attempt++) {
                    double ang = baseAngle + (rng.nextDouble() * 2.0D - 1.0D) * Math.toRadians(22.0D);
                    double step = usableShift * (0.82D + rng.nextDouble() * 0.16D);
                    double nx = curX + Math.cos(ang) * step;
                    double nz = curZ + Math.sin(ang) * step;
                    if (!insideXZ((int) Math.round(nx), (int) Math.round(nz))) continue;
                    if (avoidCathedral && insideCathedral(nx, nz)) continue;
                    return new double[] { nx, nz };
                }
            }
        }

        // 2. 自由随机模式（12% 对局或锚点不可用）：采样多候选并按距最近地标远近加权，依然偏向有建筑的区域
        double bestX = Double.NaN, bestZ = Double.NaN;
        double bestScore = -1.0D;
        int validFound = 0;
        for (int attempt = 0; attempt < 180 && validFound < 10; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0D;
            double dist = Math.sqrt(rng.nextDouble()) * maxShift * 0.985D;
            double nx = curX + Math.cos(angle) * dist;
            double nz = curZ + Math.sin(angOr(angle)) * dist;
            int ix = (int) Math.round(nx);
            int iz = (int) Math.round(nz);
            if (!inset(ix, iz, wallMargin)) continue;
            if (avoidCathedral && insideCathedral(nx, nz)) continue;
            validFound++;
            double nearest = nearestLandmarkDist(nx, nz);
            double score = (1.0D / (1.0D + nearest / 260.0D)) * (0.65D + rng.nextDouble() * 0.70D);
            if (score > bestScore) {
                bestScore = score;
                bestX = nx;
                bestZ = nz;
            }
        }
        if (validFound > 0) {
            return new double[] { bestX, bestZ };
        }

        // 3. 放宽内缩边距兜底（保证必然落在城墙内且嵌套）
        for (int attempt = 0; attempt < 120; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0D;
            double dist = Math.sqrt(rng.nextDouble()) * maxShift * 0.985D;
            double nx = curX + Math.cos(angle) * dist;
            double nz = curZ + Math.sin(angle) * dist;
            if (!insideXZ((int) Math.round(nx), (int) Math.round(nz))) continue;
            if (avoidCathedral && insideCathedral(nx, nz)) continue;
            return new double[] { nx, nz };
        }

        // 最终保底
        return new double[] { curX, curZ };
    }

    private static double angOr(double a) {
        return a;
    }

    private static double nearestLandmarkDist(double x, double z) {
        double min = Double.MAX_VALUE;
        for (Landmark lm : LANDMARKS) {
            double d = Math.max(0.0D, Math.hypot(x - lm.x(), z - lm.z()) - lm.spread() * 0.5D);
            if (d < min) min = d;
        }
        return min;
    }

    public static void reloadSafeSpotsFromPvpLoot() {
        AIR_ROADS=List.of();
        Path file = FMLPaths.CONFIGDIR.get().resolve("pvploot").resolve("spawn_points.json");
        if (!Files.exists(file)) {
            CACHED_SAFE_SPOTS = List.of();
            return;
        }
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject root = GSON.fromJson(raw, JsonObject.class);
            if (root == null || !root.has("zones")) return;
            List<BlockPos> spots = new ArrayList<>(), roads=new ArrayList<>();
            JsonArray zones = root.getAsJsonArray("zones");
            for (JsonElement zel : zones) {
                if (!zel.isJsonObject()) continue;
                JsonArray pts = zel.getAsJsonObject().getAsJsonArray("points");
                if (pts == null) continue;
                for (JsonElement pel : pts) {
                    if (!pel.isJsonObject()) continue;
                    JsonObject po = pel.getAsJsonObject();
                    if (po.has("x") && po.has("y") && po.has("z")) {
                        BlockPos bp=new BlockPos(po.get("x").getAsInt(), po.get("y").getAsInt(), po.get("z").getAsInt());
                        spots.add(bp); if(po.has("tag") && "wild".equals(po.get("tag").getAsString()))roads.add(bp);
                    }
                }
            }
            CACHED_SAFE_SPOTS = List.copyOf(spots); AIR_ROADS=List.copyOf(roads);
        } catch (Exception ignored) {
            CACHED_SAFE_SPOTS = List.of();
        }
    }

    public static BlockPos pickSafeRespawnSpot(double curX, double curZ, double curR, RandomSource rng) {
        if (CACHED_SAFE_SPOTS.isEmpty()) reloadSafeSpotsFromPvpLoot();
        if (CACHED_SAFE_SPOTS.isEmpty()) return null;

        double safeR = Math.max(24.0D, curR - 24.0D);
        double safeR2 = safeR * safeR;
        List<BlockPos> inside = new ArrayList<>();
        for (BlockPos p : CACHED_SAFE_SPOTS) {
            double dx = p.getX() + 0.5D - curX;
            double dz = p.getZ() + 0.5D - curZ;
            if (dx * dx + dz * dz <= safeR2 && !insideCathedral(p.getX(), p.getZ())) {
                inside.add(p);
            }
        }
        if (inside.isEmpty()) return null;
        return inside.get(rng.nextInt(inside.size()));
    }

    /**
     * 在当前安全圈内查找距离目标锚点 (targetX, targetZ) 在 [minDist, maxDist] 范围内的安全落点，
     * 用于开局同队集结落点与前 2 圈复活优先空投到存活队友附近。
     */
    public static BlockPos pickSafeSpotNear(double targetX, double targetZ, double curX, double curZ, double curR,
                                            double minDist, double maxDist, RandomSource rng) {
        if (CACHED_SAFE_SPOTS.isEmpty()) reloadSafeSpotsFromPvpLoot();
        if (CACHED_SAFE_SPOTS.isEmpty()) return null;

        double safeR = Math.max(24.0D, curR - 20.0D);
        double safeR2 = safeR * safeR;
        double min2 = minDist * minDist;
        double max2 = maxDist * maxDist;
        double wideMax2 = (maxDist * 2.0D) * (maxDist * 2.0D);

        List<BlockPos> tight = new ArrayList<>();
        List<BlockPos> wide = new ArrayList<>();
        for (BlockPos p : CACHED_SAFE_SPOTS) {
            double px = p.getX() + 0.5D;
            double pz = p.getZ() + 0.5D;
            double cdx = px - curX;
            double cdz = pz - curZ;
            if (cdx * cdx + cdz * cdz > safeR2 || insideCathedral(px, pz)) continue;
            double tdx = px - targetX;
            double tdz = pz - targetZ;
            double d2 = tdx * tdx + tdz * tdz;
            if (d2 >= min2 && d2 <= max2) {
                tight.add(p);
            } else if (d2 >= 16.0D && d2 <= wideMax2) {
                wide.add(p);
            }
        }
        if (!tight.isEmpty()) return tight.get(rng.nextInt(tight.size()));
        if (!wide.isEmpty()) return wide.get(rng.nextInt(wide.size()));
        return null;
    }
}
