package pvp.banquet67.domain;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;
import pvp.banquet67.AllyCheck;
import pvp.banquet67.StageAudio;
import pvp.banquet67.network.ServiceStatus;
import pvp.banquet67.domain.BanquetRules.Phase;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.entity.BanquetCoreEntity;
import pvp.banquet67.entity.Performer;
import pvp.banquet67.entity.Performer.Action;
import pvp.banquet67.entity.Clown67MasterEntity;
import pvp.banquet67.entity.MjCloneEntity;
import pvp.banquet67.entity.MjMasterEntity;
import pvp.banquet67.entity.SausageProjectileEntity;
import pvp.banquet67.network.DomainCuePacket;
import pvp.banquet67.network.DomainSyncPacket;
import pvp.banquet67.network.ModPackets;
import pvp.banquet67.network.PlayerStatePacket;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 「67 会员制餐厅【双主共宴】」服务端四阶段状态机管理器。
 *  - 支持多领域通过 domainId 独立共存，互不串状态
 *  - 全程不修改任何方块与地形
 */
@Mod.EventBusSubscriber(modid = Banquet67Mod.MODID)
public final class DomainManager {

    private static final String ITEM_DOMAIN = "BanquetDomainId";

    private static final class DomainInstance {
        final UUID domainId = UUID.randomUUID();
        final Set<UUID> casters = new LinkedHashSet<>();
        final ServerLevel level;
        final Vec3 center;
        final double radius;
        final long startTick;
        final ChunkPos centerChunk;

        Phase phase = Phase.OPENING;
        final Set<UUID> viewers = new HashSet<>();
        float health = 1;
        boolean shellSpawned = false;

        UUID coreId;
        UUID mjMasterId;
        UUID clownMasterId;
        UUID spawnedShellId;
        int liveClones, served;
        long lastCrack = -100;
        Vec3 shellPosition;
        final Set<UUID> cloneIds = new HashSet<>();
        final Set<UUID> projectileIds = new HashSet<>();

        // 绑定本 domainId 的内存状态标记
        final Set<UUID> affectedPlayers = new HashSet<>();
        final Set<UUID> insidePlayers = new HashSet<>();
        final Set<UUID> noodlesGiven = new HashSet<>();
        final Set<UUID> finishedPlayers = new HashSet<>();
        final Set<UUID> tormentPlayers = new HashSet<>();
        final Set<UUID> tormentChatSent = new HashSet<>();
        final Map<UUID, Vec3> lastInside = new HashMap<>();
        final Map<UUID, Map<String, Long>> hintCooldowns = new HashMap<>();

        DomainInstance(ServerLevel level, Vec3 center, double radius, Collection<ServerPlayer> casterPlayers) {
            this.level = level;
            this.center = center;
            this.radius = radius;
            this.startTick = level.getGameTime();
            this.centerChunk = new ChunkPos((int) Math.floor(center.x) >> 4, (int) Math.floor(center.z) >> 4);
            for (ServerPlayer sp : casterPlayers) {
                this.casters.add(sp.getUUID());
            }
        }
    }

    private static final Map<UUID, DomainInstance> ACTIVE = new LinkedHashMap<>();

    private DomainManager() {}

    public static boolean hasActiveDomainForCaster(UUID casterId) {
        for (DomainInstance d : ACTIVE.values()) {
            if (d.casters.contains(casterId)) return true;
        }
        return false;
    }

    public static boolean isDomainActive(UUID domainId) {
        return ACTIVE.containsKey(domainId);
    }

    public static boolean isPositionInside(UUID domainId, double x, double y, double z) {
        DomainInstance d = ACTIVE.get(domainId);
        if (d == null) return false;
        return BanquetRules.isInsideDomain(d.center.x, d.center.y, d.center.z, d.radius, x, y, z);
    }

    public static boolean isValidTargetForDomain(UUID domainId, LivingEntity target) {
        DomainInstance d = ACTIVE.get(domainId);
        if (d == null) return false;
        return target.level() == d.level && isPositionInside(domainId, target.getX(), target.getY(), target.getZ())
                && AllyCheck.isValidDomainTarget(d.level.getServer(), d.casters, target);
    }

    public static void trackProjectile(UUID domainId, UUID projectileId) {
        DomainInstance d = ACTIVE.get(domainId);
        if (d != null) d.projectileIds.add(projectileId);
    }

    /** 阶段 1：启动领域（释放瞬间执行一次）。 */
    public static boolean activate(ServerLevel level, Vec3 center, double radius, Collection<ServerPlayer> casters) {
        return activate(level, List.of(center), radius, casters);
    }

    /** 阶段 1：按候选中心顺序尝试启动领域，适配双主共振时回退到搭档或中点位置。 */
    public static boolean activate(ServerLevel level, List<Vec3> candidateCenters, double radius, Collection<ServerPlayer> casters) {
        if (level == null || candidateCenters == null || candidateCenters.isEmpty() || casters == null || casters.isEmpty()) return false;
        for (ServerPlayer sp : casters) {
            if (hasActiveDomainForCaster(sp.getUUID())) return false;
        }

        Vec3 center = null;
        for (Vec3 candidate : candidateCenters) {
            if (candidate == null) continue;
            center = FieldSpace.centre(level, candidate);
            if (center != null) break;
        }
        if (center == null) {
            Vec3 primary = candidateCenters.get(0);
            com.mojang.logging.LogUtils.getLogger().info(
                    "Banquet67: activate rejected — no safe core space near ({}, {}, {}) across {} candidate(s)",
                    String.format("%.1f", primary.x), String.format("%.1f", primary.y), String.format("%.1f", primary.z),
                    candidateCenters.size());
            Component warn = Component.literal("§c【双主共宴】附近没有放置宴席核心的安全位置，请移至开阔地面。");
            for (ServerPlayer sp : casters) {
                sp.displayClientMessage(warn, true);
                sp.sendSystemMessage(warn);
            }
            return false;
        }
        DomainInstance d = new DomainInstance(level, center, radius, casters);

        // 生成核心、MJ 本体、67 小丑本体
        BanquetCoreEntity core = new BanquetCoreEntity(Banquet67Mod.BANQUET_CORE.get(), level);
        core.bindDomain(d.domainId, center.add(0.0D, 0.5D, 0.0D));
        if (!level.addFreshEntity(core)) return false;
        d.coreId = core.getUUID();

        MjMasterEntity mj = new MjMasterEntity(Banquet67Mod.MJ_ENTITY.get(), level);
        mj.bindDomain(d.domainId);
        mj.setPos(center.x - 2.2D, center.y, center.z);
        if (!level.addFreshEntity(mj)) { core.discard(); return false; }
        d.mjMasterId = mj.getUUID();

        Clown67MasterEntity clown = new Clown67MasterEntity(Banquet67Mod.CLOWN_67_ENTITY.get(), level);
        clown.bindDomain(d.domainId);
        clown.setPos(center.x + 2.2D, center.y, center.z);
        if (!level.addFreshEntity(clown)) { core.discard(); mj.discard(); return false; }
        d.clownMasterId = clown.getUUID();

        ACTIVE.put(d.domainId, d);
        // Catch a teleport made between activation and the first server tick.
        for (ServerPlayer player : level.players()) {
            if (AllyCheck.isValidDomainTarget(level.getServer(), d.casters, player)
                    && contains(d, player.position())) d.lastInside.put(player.getUUID(), player.position());
        }

        sync(d);
        if (d.casters.size() == 2) StageAudio.play(level, center, "resonance", 1.4F, 1F);
        cue(d, DomainCuePacket.KIND_OPEN);
        level.playSound(null, center.x, center.y, center.z,
                Banquet67Mod.SOUND_DOMAIN_OPEN.get(), SoundSource.HOSTILE, 1.6F, 1.0F);

        // 开场提示由面板和聊天共同呈现
        for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            if (sp.level() != level) continue;
            if (BanquetRules.isInsideDomain(center.x, center.y, center.z, radius + 6.0D, sp.getX(), sp.getY(), sp.getZ())) {
                d.affectedPlayers.add(sp.getUUID());
                sp.sendSystemMessage(Component.literal("§d【领域】欢迎来到 67 广场，今天双人营业！不吃完拌面，谁都别出去！"));
            }
        }
        return true;
    }

    /** 寻找领域内距离 pos 最近的有效敌对目标（供 MJ 分身索敌）。 */
    @Nullable
    public static LivingEntity findNearestTarget(UUID domainId, Vec3 pos) {
        DomainInstance d = ACTIVE.get(domainId);
        if (d == null) return null;
        AABB box = domainBox(d);
        LivingEntity best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (LivingEntity e : d.level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!AllyCheck.isValidDomainTarget(d.level.getServer(), d.casters, e)) continue;
            if (!BanquetRules.isInsideDomain(d.center.x, d.center.y, d.center.z, d.radius, e.getX(), e.getY(), e.getZ())) continue;
            double dsq = e.position().distanceToSqr(pos);
            if (dsq < bestDistSq) {
                bestDistSq = dsq;
                best = e;
            }
        }
        return best;
    }

    /** 北极贝投掷物或掉落物命中任意核心判定（距离 <= 2.0 格）。 */
    public static boolean tryBreakByArcticShell(Level level, Vec3 shellPos, ItemStack stack) {
        if (!(level instanceof ServerLevel serverLevel)) return false;
        for (DomainInstance d : new ArrayList<>(ACTIVE.values())) {
            if (d.level != serverLevel || d.phase == Phase.FINISHER || !BanquetRules.matches(d.domainId, itemDomain(stack))) continue;
            Entity core = serverLevel.getEntity(d.coreId);
            Vec3 corePos = core != null ? core.position().add(0.0D, 0.9D, 0.0D) : d.center.add(0.0D, 0.9D, 0.0D);
            if (corePos.distanceTo(shellPos) <= BanquetRules.SHELL_BREAK_DIST) {
                StageAudio.play(d.level, d.center, "frost", 1.6F, 1.2F);
                cue(d, DomainCuePacket.KIND_FROST);
                collapseDomain(d, "§b【提示】北极贝击碎了宴席规则！领域正在消散！", true);
                return true;
            }
        }
        return false;
    }

    /** 竞技反制：任一联合施法者死亡、掉线或切维度时立刻溃散对应领域。 */
    public static void onCasterLost(UUID casterId) {
        for (DomainInstance d : new ArrayList<>(ACTIVE.values())) {
            if (BanquetRules.shouldCollapseOnCasterLoss(d.casters.contains(casterId))) {
                collapseDomain(d, "§e【提示】主厨之一倒下，宴席规则崩溃！领域正在消散！", true);
            }
        }
    }

    /** 玩家死亡/退出/切维度时清理其身上所有领域标记。 */
    public static void clearPlayerFlags(ServerPlayer player, boolean sendDeathHint) {
        if (player == null) return;
        UUID pid = player.getUUID();
        boolean hadAny = false;
        for (DomainInstance d : ACTIVE.values()) {
            boolean removed = d.insidePlayers.remove(pid);
            if (sendDeathHint) d.noodlesGiven.remove(pid);
            removed |= d.finishedPlayers.remove(pid);
            removed |= d.tormentPlayers.remove(pid);
            removed |= d.tormentChatSent.remove(pid);
            d.lastInside.remove(pid);
            d.hintCooldowns.remove(pid);
            if (removed) sendSnapshot(d, player);
            hadAny |= removed;
        }
        if (hadAny) {
            if (sendDeathHint) {
                player.sendSystemMessage(Component.literal("§7【宴席效果随你的死亡解除】"));
            }
        }
    }

    /** 区块卸载兜底：若领域中心区块被卸载则强制溃散。 */
    public static void onChunkUnload(ServerLevel level, ChunkPos pos) {
        for (DomainInstance d : new ArrayList<>(ACTIVE.values())) {
            if (d.level == level && d.centerChunk.equals(pos)) {
                collapseDomain(d, "§c【警告】区块异常，宴席强制终止。", false);
            }
        }
    }

    /** 强制清空全部领域（对局结束 / 停服 / 管理员指令）。 */
    public static void clearAll(@Nullable String reason) {
        for (DomainInstance d : new ArrayList<>(ACTIVE.values())) {
            collapseDomain(d, reason, false);
        }
        ACTIVE.clear();
        if (ServerLifecycleHooks.getCurrentServer() != null) {
            ModPackets.CHANNEL.send(PacketDistributor.ALL.noArg(), DomainSyncPacket.clearAll());
        }
    }

    public static void sendThrottledActionBar(UUID domainId, ServerPlayer sp, String key, String text, long cooldownTicks) {
        DomainInstance d = ACTIVE.get(domainId);
        if (d == null || sp == null) return;
        long now = d.level.getGameTime();
        Map<String, Long> map = d.hintCooldowns.computeIfAbsent(sp.getUUID(), k -> new HashMap<>());
        long last = map.getOrDefault(key, -1000L);
        if (now - last >= cooldownTicks) {
            map.put(key, now);
            sp.displayClientMessage(Component.literal(text), true);
        }
    }

    // ==================== 阶段 2 & 3 主循环 ====================

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || ACTIVE.isEmpty()) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) enforceBounds(sp);

        for (DomainInstance d : new ArrayList<>(ACTIVE.values())) {
            if (!ACTIVE.containsKey(d.domainId)) continue;
            long now = d.level.getGameTime();
            long elapsed = now - d.startTick;

            Phase next = BanquetRules.phaseAt(elapsed);
            boolean changed = next != d.phase;
            if (next == Phase.CLOSED) {
                collapseDomain(d, null, false);
                continue;
            }
            switch ((int) elapsed) {
                case 14 -> StageAudio.play(d.level,d.center,"curtain",1.35F,.76F);
                case 40 -> StageAudio.play(d.level,d.center,"welcome",1.45F,1.12F);
                case 82 -> StageAudio.play(d.level,d.center,"plates",1.35F,1F);
                case 500,520,540 -> StageAudio.play(d.level,d.center,"count",1.6F,.72F+(elapsed-500)*.01F);
                case 564 -> StageAudio.play(d.level,d.center,"slam",1.6F,.55F);
                case 570 -> StageAudio.play(d.level,d.center,"rain",1.4F,.68F);
                case 600 -> StageAudio.play(d.level,d.center,"bow",1.45F,1F);
            }
            if (d.phase == Phase.FINISHER) {
                if (elapsed == BanquetRules.TOTAL_TICKS - 16) direct(d, Action.COLLAPSE);
                if (elapsed % 4 == 0) sync(d);
                continue;
            }

            // 1. 检查核心存活状态
            Entity coreEnt = d.level.getEntity(d.coreId);
            if (!(coreEnt instanceof BanquetCoreEntity core) || !core.isAlive() || core.getHealth() <= 0.0F) {
                collapseDomain(d, "§a【提示】宴席核心被摧毁！领域溃散！", true);
                continue;
            }

            // 2. 检查场内北极贝掉落物碰撞核心（Q 键丢出）
            if (checkDroppedArcticShell(d, core)) {
                continue;
            }

            d.phase = next;
            float previous = d.health;
            d.health = Math.max(0, Math.min(1, core.getHealth() / BanquetRules.CORE_MAX_HP));

            if (d.health < previous && elapsed - d.lastCrack >= 6) {
                StageAudio.play(d.level, d.center, "crack", 1.2F, .8F + d.health*.48F);
                d.lastCrack = elapsed;
            }
            if (changed) {
                direct(d, switch (next) {
                    case WELCOME -> Action.WELCOME;
                    case FEAST -> Action.LAUGH;
                    case LAST_CALL -> Action.FINISHER_CHARGE;
                    case FINISHER -> Action.FINISHER_CAST;
                    default -> Action.IDLE;
                });
            } else if (next == Phase.FEAST || next == Phase.WELCOME) {
                if (d.health < previous) direct(d, Action.CORE_HURT);
                else if (next == Phase.FEAST && elapsed % 40 == 0)
                    direct(d, elapsed % 80 == 0 ? Action.CONDUCT : Action.SERVE);
                else if (next == Phase.FEAST && elapsed % 40 == 35) direct(d, Action.IDLE);
            }

            // 4. 范围筛选、发拌面、拉扯、折磨
            tickTargets(d, elapsed);

            // 5. 每 40 ticks 刷新 MJ 分身（上限 4 个）
            if (next != Phase.FINISHER && elapsed > 0 && elapsed % BanquetRules.CLONE_SPAWN_INTERVAL == 0) {
                trySpawnClone(d);
            }

            // 6. 开域第 6 秒刷新 1 枚发光北极贝
            if (!d.shellSpawned && elapsed >= BanquetRules.SHELL_SPAWN_DELAY_TICKS) {
                if ((elapsed - BanquetRules.SHELL_SPAWN_DELAY_TICKS) % 10 == 0)
                    d.shellSpawned = spawnGlowingArcticShell(d);
            }

            // 阶段切换时立即同步，终结演出只触发一次。
            if (d.shellSpawned && d.spawnedShellId != null && elapsed % 10 == 0) {
                Entity lost = d.level.getEntity(d.spawnedShellId);
                if (lost instanceof ItemEntity shell && shell.isAlive() && shell.getY() < d.center.y-4) {
                    Vec3 landing = FieldSpace.shell(d.level,d.center,d.radius);
                    if (landing != null) {
                        shell.teleportTo(landing.x,landing.y+.35,landing.z);
                        shell.setDeltaMovement(Vec3.ZERO);
                    }
                }
            }
            if (changed || elapsed % 4 == 0) sync(d);
            if (next == Phase.FINISHER) {
                triggerFinisher(d);
            }
        }
    }

    private static void direct(DomainInstance d, Action action) {
        if (d.level.getEntity(d.mjMasterId) instanceof Performer a) a.perform(action);
        if (d.level.getEntity(d.clownMasterId) instanceof Performer b) b.perform(action);
    }

    public static float projectileDamage(UUID domainId, LivingEntity target, float base) {
        DomainInstance d = ACTIVE.get(domainId);
        if (d == null) return 0;
        return BanquetRules.scaleDamage(base, d.phase == Phase.FINISHER,
                d.finishedPlayers.contains(target.getUUID()));
    }

    private static boolean contains(DomainInstance d, Vec3 p) {
        return BanquetRules.isInsideDomain(d.center.x,d.center.y,d.center.z,d.radius,p.x,p.y,p.z);
    }

    private static boolean boundPlayer(DomainInstance d, ServerPlayer sp) {
        return sp.level() == d.level && d.lastInside.containsKey(sp.getUUID())
                && !d.finishedPlayers.contains(sp.getUUID())
                && AllyCheck.isValidDomainTarget(d.level.getServer(),d.casters,sp);
    }

    @SubscribeEvent
    public static void onTeleport(net.minecraftforge.event.entity.EntityTeleportEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !event.isCancelable()) return;
        Vec3 destination = new Vec3(event.getTargetX(),event.getTargetY(),event.getTargetZ());
        for (DomainInstance d : ACTIVE.values()) {
            if (boundPlayer(d,sp) && !contains(d,destination)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onTravel(net.minecraftforge.event.entity.EntityTravelToDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        for (DomainInstance d : ACTIVE.values()) {
            if (boundPlayer(d,sp)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    private static boolean validReturn(ServerPlayer sp, Vec3 p) {
        for (DomainInstance other : ACTIVE.values())
            if (boundPlayer(other,sp) && !contains(other,p)) return false;
        return FieldSpace.clear(sp.serverLevel(),p,.61,1.81);
    }

    // Keep one common point in intersecting fields, including when an unrelated mod
    // moves the player without firing a Forge teleport event.
    private static void enforceBounds(ServerPlayer sp) {
        UUID id = sp.getUUID();
        for (DomainInstance d : ACTIVE.values()) {
            if (!boundPlayer(d,sp) || contains(d,sp.position())) continue;
            Vec3 old = d.lastInside.get(id);
            Vec3 safe = validReturn(sp,old) ? old : null;
            if (safe == null) {
                search: for (Vec3 seed : List.of(old,d.center)) {
                    for (int r=0;r<=3;r++) for (int x=-r;x<=r;x++) for(int z=-r;z<=r;z++) {
                        if (Math.max(Math.abs(x),Math.abs(z)) != r) continue;
                        for(int y : new int[]{0,1,-1,2,-2}) {
                            Vec3 candidate = seed.add(x,y,z);
                            if (validReturn(sp,candidate) && FieldSpace.floor(d.level,candidate)) {
                                safe=candidate;
                                break search;
                            }
                        }
                    }
                }
            }
            if (safe == null) {
                // Never force a player into a block when all exits have been sealed.
                d.lastInside.remove(id);
                continue;
            }
            sp.stopRiding();
            if (sp.isFallFlying()) sp.stopFallFlying();
            sp.teleportTo(d.level,safe.x,safe.y,safe.z,sp.getYRot(),sp.getXRot());
            sp.setDeltaMovement(Vec3.ZERO);
            sp.fallDistance=0;
            sp.hurtMarked=true;
            sendThrottledActionBar(d.domainId,sp,"locked","§c未用餐，无法离开宴席！",30);
            return;
        }
    }

    private static void tickTargets(DomainInstance d, long elapsed) {
        MinecraftServer server = d.level.getServer();
        Set<UUID> nowInsidePlayers = new HashSet<>();

        // 处理玩家（进出边界、发拌面、拉扯、折磨、客户端状态同步）
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.level() != d.level || !sp.isAlive()) continue;
            if (!AllyCheck.isValidDomainTarget(server, d.casters, sp)) continue;

            boolean inside = BanquetRules.isInsideDomain(
                    d.center.x, d.center.y, d.center.z, d.radius, sp.getX(), sp.getY(), sp.getZ());
            if (!inside) continue;

            UUID pid = sp.getUUID();
            if (!d.finishedPlayers.contains(pid)) {
                Vec3 p = sp.position();
                if (!d.lastInside.containsKey(pid) || (FieldSpace.floor(d.level,p)
                        && FieldSpace.clear(d.level,p,.61,1.81))) d.lastInside.put(pid,p);
            }
            nowInsidePlayers.add(pid);
            d.affectedPlayers.add(pid);
            boolean newlyEntered = d.insidePlayers.add(pid);
            if (newlyEntered) {
                sendThrottledActionBar(d.domainId, sp, "enter",
                        "§c【警告】你进入宴席领域，空间开始禁锢你！", 30);
                if (d.noodlesGiven.add(pid)) {
                    ItemStack bowl = bound(d, Banquet67Mod.CHOCOLATE_SAUSAGE_NOODLES.get());
                    if (!sp.getInventory().add(bowl)) {
                        sp.drop(bowl, false);
                    }
                    sp.sendSystemMessage(Component.literal("§6【提示】你获得了「巧克力红肠拌面」，吃下它即可解除禁锢！"));
                }
            }

            boolean finished = d.finishedPlayers.contains(pid);
            double hDist = horizontalDist(sp.position(), d.center);

            // 边界拉扯
            double pull = BanquetRules.computePullStrength(hDist, d.radius, finished);
            if (pull > 0.0D && hDist > 0.001D) {
                double dx = (d.center.x - sp.getX()) / hDist;
                double dz = (d.center.z - sp.getZ()) / hDist;
                Vec3 v = sp.getDeltaMovement();
                sp.setDeltaMovement(v.x * 0.72D + dx * pull, v.y, v.z * 0.72D + dz * pull);
                sp.hurtMarked = true;
            }

            // 饥饿与折磨判定（每 20 ticks）
            if (!finished && BanquetRules.hungerDue(elapsed)) {
                FoodData food = sp.getFoodData();
                food.setFoodLevel(Math.max(0,food.getFoodLevel()-1));
                food.setSaturation(Math.min(food.getSaturationLevel(),food.getFoodLevel()));

                if (BanquetRules.shouldActivateTorment(true, false, food.getFoodLevel())) {
                    d.tormentPlayers.add(pid);
                    sp.hurt(d.level.damageSources().starve(), BanquetRules.TORMENT_DAMAGE);
                    if (d.tormentChatSent.add(pid)) {
                        sp.sendSystemMessage(Component.literal("§c【警告！饥饿侵蚀你！尽快食用巧克力红肠拌面！】"));
                    }
                } else {
                    d.tormentPlayers.remove(pid);
                }
            }

            if (newlyEntered && elapsed % 4 != 0) sendSnapshot(d, sp);
        }

        // 处理离开领域的玩家
        for (UUID prevId : new ArrayList<>(d.insidePlayers)) {
            if (!nowInsidePlayers.contains(prevId)) {
                d.insidePlayers.remove(prevId);
                d.lastInside.remove(prevId);
                d.tormentPlayers.remove(prevId);
                ServerPlayer left = server.getPlayerList().getPlayer(prevId);
                if (left != null) {
                    sendThrottledActionBar(d.domainId, left, "leave", "§a【提示】你离开了宴席领域。", 30);
                    sendSnapshot(d, left);
                }
            }
        }

        // 敌对怪物同样受向心拉扯与折磨伤害
        if (elapsed % 2 == 0) {
            for (LivingEntity mob : d.level.getEntitiesOfClass(LivingEntity.class, domainBox(d))) {
                if (mob instanceof ServerPlayer) continue;
                if (!AllyCheck.isValidDomainTarget(server, d.casters, mob)) continue;
                if (!BanquetRules.isInsideDomain(d.center.x, d.center.y, d.center.z, d.radius, mob.getX(), mob.getY(), mob.getZ())) continue;
                double hDist = horizontalDist(mob.position(), d.center);
                double pull = BanquetRules.computePullStrength(hDist, d.radius, false);
                if (pull > 0.0D && hDist > 0.001D) {
                    double dx = (d.center.x - mob.getX()) / hDist;
                    double dz = (d.center.z - mob.getZ()) / hDist;
                    Vec3 v = mob.getDeltaMovement();
                    mob.setDeltaMovement(v.x * 0.75D + dx * pull, v.y, v.z * 0.75D + dz * pull);
                }
                if (BanquetRules.hungerDue(elapsed)) {
                    mob.hurt(d.level.damageSources().starve(), BanquetRules.TORMENT_DAMAGE);
                }
            }
        }
    }

    private static boolean checkDroppedArcticShell(DomainInstance d, BanquetCoreEntity core) {
        AABB coreBox = core.getBoundingBox().inflate(BanquetRules.SHELL_BREAK_DIST);
        Vec3 coreCenter = core.position().add(0.0D, 0.9D, 0.0D);
        for (ItemEntity item : d.level.getEntitiesOfClass(ItemEntity.class, coreBox)) {
            if (!item.isAlive() || item.isRemoved()) continue;
            if (!item.getItem().is(Banquet67Mod.ARCTIC_SHELL.get())) continue;
            if (!BanquetRules.matches(d.domainId, itemDomain(item.getItem()))) continue;
            if (item.position().distanceTo(coreCenter) <= BanquetRules.SHELL_BREAK_DIST) {
                item.discard();
                StageAudio.play(d.level, d.center, "frost", 1.6F, 1.2F);
                cue(d, DomainCuePacket.KIND_FROST);
                collapseDomain(d, "§b【提示】北极贝击碎了宴席规则！领域正在消散！", true);
                return true;
            }
        }
        return false;
    }

    private static void trySpawnClone(DomainInstance d) {
        d.cloneIds.removeIf(id -> {
            Entity e = d.level.getEntity(id);
            return e == null || !e.isAlive() || e.isRemoved();
        });
        if (d.cloneIds.size() >= BanquetRules.CLONE_MAX_ACTIVE) return;

        LivingEntity target = findNearestTarget(d.domainId, d.center);
        double angle = d.level.random.nextDouble() * Math.PI * 2.0D;
        double dist = 4.0D + d.level.random.nextDouble() * Math.max(2.0D, d.radius * 0.5D);
        double sx = (target != null ? target.getX() : d.center.x) + Math.cos(angle) * Math.min(6.0D, dist);
        double sz = (target != null ? target.getZ() : d.center.z) + Math.sin(angle) * Math.min(6.0D, dist);
        double sy = target != null ? target.getY() : d.center.y;
        if (!BanquetRules.isInsideDomain(d.center.x, d.center.y, d.center.z, d.radius - 1.5D, sx, sy, sz)) {
            sx = d.center.x + Math.cos(angle) * 5.0D;
            sz = d.center.z + Math.sin(angle) * 5.0D;
            sy = d.center.y;
        }

        MjCloneEntity clone = new MjCloneEntity(Banquet67Mod.MJ_CLONE.get(), d.level);
        clone.bindDomain(d.domainId, BanquetRules.CLONE_LIFETIME_TICKS);
        clone.setPos(sx, sy, sz);
        d.level.addFreshEntity(clone);
        d.cloneIds.add(clone.getUUID());
        StageAudio.play(d.level, clone.position(), "clone", .85F, .78F);

        for (UUID pid : d.insidePlayers) {
            ServerPlayer sp = d.level.getServer().getPlayerList().getPlayer(pid);
            if (sp != null) {
                sendThrottledActionBar(d.domainId, sp, "clone_spawn", "§e【警告！MJ 分身出现！】", 40);
            }
        }
    }

    private static boolean spawnGlowingArcticShell(DomainInstance d) {
        Vec3 landing = FieldSpace.shell(d.level,d.center,d.radius);
        if (landing == null) {
            // In sealed rooms or tiny islands hand the counter to a guest without
            // dropping it inside the two-block core trigger.
            for (UUID id : d.insidePlayers) {
                ServerPlayer sp = d.level.getServer().getPlayerList().getPlayer(id);
                if (sp != null && sp.getInventory().add(bound(d,Banquet67Mod.ARCTIC_SHELL.get()))) {
                    sp.sendSystemMessage(Component.literal("§b场地狭窄，北极贝已放入你的背包。"));
                    StageAudio.play(d.level,sp.position(),"shell",1F,1.4F);
                    return true;
                }
            }
            return false;
        }
        ItemEntity shell = new ItemEntity(d.level,landing.x,landing.y+.35,landing.z,
                bound(d,Banquet67Mod.ARCTIC_SHELL.get()));
        shell.setDeltaMovement(Vec3.ZERO);
        shell.setGlowingTag(true);
        shell.setPickUpDelay(10);
        if (!d.level.addFreshEntity(shell)) return false;
        d.spawnedShellId = shell.getUUID();
        StageAudio.play(d.level, shell.position(), "shell", 2F, 1.4F);

        for (UUID pid : d.insidePlayers) {
            ServerPlayer sp = d.level.getServer().getPlayerList().getPlayer(pid);
            if (sp != null) {
                sendThrottledActionBar(d.domainId, sp, "shell_spawn",
                        "§b【提示】场地中出现了发光的北极贝！丢向核心可立刻破域！", 20);
            }
        }
        return true;
    }

    /** 阶段 3：合体必杀【奇趣双愿望】 */
    private static void triggerFinisher(DomainInstance d) {
        StageAudio.play(d.level,d.center,"judgment",1.7F,.85F);
        cue(d, DomainCuePacket.KIND_FINISHER);
        MinecraftServer server = d.level.getServer();
        for (UUID pid : d.insidePlayers) {
            ServerPlayer sp = server.getPlayerList().getPlayer(pid);
            if (sp == null || sp.level() != d.level) continue;
            sp.sendSystemMessage(Component.literal("§d【领域】奇趣双愿望！宴席审判降临！吃完拌面的人将减免 70% 伤害！"));
        }

        // 结算必杀伤害
        for (LivingEntity target : d.level.getEntitiesOfClass(LivingEntity.class, domainBox(d))) {
            if (!AllyCheck.isValidDomainTarget(server, d.casters, target)) continue;
            if (!BanquetRules.isInsideDomain(d.center.x, d.center.y, d.center.z, d.radius, target.getX(), target.getY(), target.getZ())) continue;
            boolean finished = target instanceof ServerPlayer sp && d.finishedPlayers.contains(sp.getUUID());
            float dmg = BanquetRules.computeFinisherDamage(finished);
            target.hurt(d.level.damageSources().magic(), dmg);
        }

        // 高空批量红肠雨（16 枚）
        for (int i = 0; i < BanquetRules.FINISHER_SAUSAGE_COUNT; i++) {
            double angle = d.level.random.nextDouble() * Math.PI * 2.0D;
            double r = d.level.random.nextDouble() * (d.radius * 0.65D);
            double sx = d.center.x + Math.cos(angle) * r;
            double sz = d.center.z + Math.sin(angle) * r;
            double sy = d.center.y + 10.0D + d.level.random.nextDouble() * 4.0D;
            SausageProjectileEntity proj = new SausageProjectileEntity(Banquet67Mod.SAUSAGE_PROJECTILE.get(), d.level);
            proj.setPos(sx, sy, sz);
            proj.bindDomain(d.domainId);
            proj.setDeltaMovement(0.0D, -0.95D, 0.0D);
            d.level.addFreshEntity(proj);
            d.projectileIds.add(proj.getUUID());
        }

        // 一次性生成 6 个冲锋 MJ 分身
        for (int i = 0; i < BanquetRules.FINISHER_CLONE_COUNT; i++) {
            double angle = (Math.PI * 2.0D / BanquetRules.FINISHER_CLONE_COUNT) * i;
            double sx = d.center.x + Math.cos(angle) * 6.0D;
            double sz = d.center.z + Math.sin(angle) * 6.0D;
            MjCloneEntity clone = new MjCloneEntity(Banquet67Mod.MJ_CLONE.get(), d.level);
            clone.bindDomain(d.domainId, BanquetRules.FINISHER_DURATION_TICKS);
            clone.setPos(sx, d.center.y, sz);
            d.level.addFreshEntity(clone);
            d.cloneIds.add(clone.getUUID());
        }
    }

    /** 阶段 4：领域溃散与全量清理（所有终止条件唯一出口） */
    private static void collapseDomain(DomainInstance d, @Nullable String reasonMsg, boolean playBreakFx) {
        if (ACTIVE.remove(d.domainId) == null) return;

        discardEntity(d.level, d.coreId);
        discardEntity(d.level, d.mjMasterId);
        discardEntity(d.level, d.clownMasterId);
        discardEntity(d.level, d.spawnedShellId);
        for (UUID id : d.cloneIds) discardEntity(d.level, id);
        for (UUID id : d.projectileIds) discardEntity(d.level, id);
        d.cloneIds.clear();
        d.projectileIds.clear();

        if (playBreakFx) {
            d.level.playSound(null, d.center.x, d.center.y, d.center.z,
                    Banquet67Mod.SOUND_DOMAIN_BREAK.get(), SoundSource.HOSTILE, 1.5F, 0.9F);
            cue(d, DomainCuePacket.KIND_BREAK);
        }

        MinecraftServer server = d.level.getServer();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (d.viewers.contains(sp.getUUID())) send(sp, DomainSyncPacket.remove(d.domainId));
            removeExpiredItems(sp);
        }
        Set<UUID> notifyTargets = new HashSet<>(d.affectedPlayers);
        notifyTargets.addAll(d.casters);
        for (UUID pid : notifyTargets) {
            ServerPlayer sp = server.getPlayerList().getPlayer(pid);
            if (sp == null) continue;
            if (reasonMsg != null && !reasonMsg.isEmpty()) {
                sp.sendSystemMessage(Component.literal(reasonMsg));
            }
            sp.sendSystemMessage(Component.literal("§d【领域消散，宴席结束。】"));
        }

        d.insidePlayers.clear();
        d.finishedPlayers.clear();
        d.tormentPlayers.clear();
        d.tormentChatSent.clear();
        d.lastInside.clear();
        d.hintCooldowns.clear();
    }

    // ==================== 交互事件监听 ====================

    /** 食用巧克力红肠拌面：在领域内食用触发 banquet_finished 与 ban 攻击双本体。 */
    @SubscribeEvent
    public static void onItemFinish(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!event.getItem().is(Banquet67Mod.CHOCOLATE_SAUSAGE_NOODLES.get())) return;

        UUID source = itemDomain(event.getItem());
        boolean appliedAny = false;
        for (DomainInstance d : ACTIVE.values()) {
            if (!BanquetRules.matches(d.domainId, source) || d.phase == Phase.FINISHER || sp.level() != d.level) continue;
            if (!BanquetRules.isInsideDomain(d.center.x, d.center.y, d.center.z, d.radius, sp.getX(), sp.getY(), sp.getZ())) continue;
            if (!AllyCheck.isValidDomainTarget(d.level.getServer(), d.casters, sp)) continue;

            UUID pid = sp.getUUID();
            d.finishedPlayers.add(pid);
            d.tormentPlayers.remove(pid);
            d.lastInside.remove(pid);
            sendSnapshot(d, sp);
            StageAudio.play(d.level,sp.position(),"accept",.8F,1F);
            appliedAny = true;
        }

        if (appliedAny) {
            // 领域内额外恢复饱食度，解除饥饿危机
            sp.getFoodData().eat(6, 0.6F);
            sp.sendSystemMessage(Component.literal(
                    "§a【提示】你吃完了拌面，宴席接纳了你！拉扯效果解除，你可以离开领域（且终结技减伤 70%）。"));
        }
    }

    /** 伤害拦截：吃完拌面禁攻双 BOSS 本体 + 宴席核心受击提示与友伤保护。 */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        Entity attacker = event.getSource().getEntity();

        // 1. 吃完拌面的玩家在领域期间无法攻击 MJ 本体与 67 小丑本体
        if (attacker instanceof ServerPlayer sp && (victim instanceof MjMasterEntity || victim instanceof Clown67MasterEntity)) {
            UUID did = victim instanceof MjMasterEntity mj ? mj.getDomainId() : ((Clown67MasterEntity) victim).getDomainId();
            if (did != null) {
                DomainInstance d = ACTIVE.get(did);
                if (d != null && BanquetRules.restrictMaster(d.level.getGameTime() - d.startTick,
                        d.finishedPlayers.contains(sp.getUUID()))) {
                    event.setCanceled(true);
                    sendThrottledActionBar(did, sp, "no_attack_master",
                            "§e【宴席规则】你已接纳拌面，审判开始前无法攻击双主本体！", 30);
                    return;
                }
            }
        }

        // 2. 宴席核心受击判定
        if (victim instanceof BanquetCoreEntity core) {
            UUID did = core.getDomainId();
            if (did == null) return;
            DomainInstance d = ACTIVE.get(did);
            if (d == null) return;

            if (attacker instanceof LivingEntity livingAttacker
                    && AllyCheck.isFriendlyToAny(d.level.getServer(), d.casters, livingAttacker)) {
                event.setCanceled(true);
                return;
            }
            if (attacker instanceof ServerPlayer sp) {
                float after = Math.max(0.0F, core.getHealth() - event.getAmount());
                sendThrottledActionBar(did, sp, "hit_core",
                        "§d【提示】你正在攻击宴席的规则核心！（剩余血量：" + (int) Math.ceil(after) + " / 80）", 15);
            }
        }
    }

    // ==================== 辅助工具 ====================

    public static ItemStack testItem(ServerPlayer player, net.minecraft.world.item.Item item, int count) {
        DomainInstance match = null;
        for (DomainInstance d : ACTIVE.values()) {
            if (player.level() != d.level || d.phase == Phase.FINISHER
                    || !isPositionInside(d.domainId, player.getX(), player.getY(), player.getZ())) continue;
            if (match != null) return new ItemStack(item, count);
            match = d;
        }
        return match == null ? new ItemStack(item, count) : bound(match, item).copyWithCount(count);
    }

    private static ItemStack bound(DomainInstance d, net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.getOrCreateTag().putUUID(ITEM_DOMAIN, d.domainId);
        return stack;
    }

    public static UUID itemDomain(ItemStack stack) {
        var tag = stack.getTag();
        return tag != null && tag.hasUUID(ITEM_DOMAIN) ? tag.getUUID(ITEM_DOMAIN) : null;
    }

    public static boolean expired(ItemStack stack) {
        UUID id = itemDomain(stack);
        return id != null && !isDomainActive(id);
    }

    public static void removeExpiredItems(ServerPlayer sp) {
        var inventory = sp.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if ((stack.is(Banquet67Mod.ARCTIC_SHELL.get()) || stack.is(Banquet67Mod.CHOCOLATE_SAUSAGE_NOODLES.get()))
                    && expired(stack)) inventory.removeItemNoUpdate(i);
        }
    }

    private static boolean nearby(DomainInstance d, ServerPlayer sp) {
        return sp.level() == d.level && sp.position().distanceToSqr(d.center)
                <= BanquetRules.VIEW_DISTANCE * BanquetRules.VIEW_DISTANCE;
    }

    private static void send(ServerPlayer sp, Object packet) {
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), packet);
    }

    @SubscribeEvent
    public static void onDropped(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof ItemEntity drop)
                || !drop.getItem().is(Banquet67Mod.ARCTIC_SHELL.get())) return;
        DomainInstance d = ACTIVE.get(itemDomain(drop.getItem()));
        if (d != null && d.level == event.getLevel()) {
            d.spawnedShellId = drop.getUUID();
            drop.setGlowingTag(true);
        }
    }

    private static void sync(DomainInstance d) {
        d.liveClones = 0;
        for (UUID id : d.cloneIds) {
            Entity clone = d.level.getEntity(id);
            if (clone != null && clone.isAlive()) d.liveClones++;
        }
        d.served = 0;
        for (UUID id : d.insidePlayers) if (d.finishedPlayers.contains(id)) d.served++;
        Entity drop = d.spawnedShellId == null ? null : d.level.getEntity(d.spawnedShellId);
        d.shellPosition = drop != null && drop.isAlive() ? drop.position() : null;
        for (ServerPlayer sp : d.level.getServer().getPlayerList().getPlayers()) sendSnapshot(d, sp);
    }

    private static void sendSnapshot(DomainInstance d, ServerPlayer sp) {
        UUID id = sp.getUUID();
        if (!nearby(d, sp)) {
            if (d.viewers.remove(id)) send(sp, DomainSyncPacket.remove(d.domainId));
            return;
        }
        d.viewers.add(id);
        boolean inside = d.insidePlayers.contains(id) && sp.isAlive()
                && isPositionInside(d.domainId, sp.getX(), sp.getY(), sp.getZ());
        PlayerStatePacket state = inside ? new PlayerStatePacket(true, d.tormentPlayers.contains(id),
                BanquetRules.computeEdgeProximity(horizontalDist(sp.position(), d.center), d.radius))
                : PlayerStatePacket.OUTSIDE;
        int role = d.casters.contains(id) ? 2 : inside ? 1 : 0;
        if (role == 0 && !sp.isSpectator() && !sp.isCreative() && d.casters.stream()
                .anyMatch(u -> AllyCheck.isFriendlyPlayer(d.level.getServer().getPlayerList().getPlayer(u), sp))) role = 3;
        int shell = !d.shellSpawned ? 0 : d.shellPosition != null ? 1 : 3;
        if (role == 1 && shell == 3) {
            var inv = sp.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack stack = inv.getItem(i);
                if (stack.is(Banquet67Mod.ARCTIC_SHELL.get()) && d.domainId.equals(itemDomain(stack))) {
                    shell = 2;
                    break;
                }
            }
        }
        ServiceStatus status = role == 0 ? ServiceStatus.EMPTY :
                new ServiceStatus(role, d.finishedPlayers.contains(id), role == 2 ? d.insidePlayers.size() : 0,
                        role == 2 ? d.served : 0, role == 2 ? d.liveClones : 0, d.casters.size(), shell,
                        shell == 1 ? (float)(d.shellPosition.x - sp.getX()) : 0,
                        shell == 1 ? (float)(d.shellPosition.z - sp.getZ()) : 0);
        send(sp, DomainSyncPacket.sync(d.domainId, d.center.x, d.center.y, d.center.z,
                (float) d.radius, (int) (d.level.getGameTime() - d.startTick), d.health, state, status));
    }

    private static void cue(DomainInstance d, byte kind) {
        for (ServerPlayer sp : d.level.players()) {
            if (!nearby(d, sp)) continue;
            send(sp, new DomainCuePacket(d.domainId, kind, d.center.x, d.center.y, d.center.z));
        }
    }

    private static AABB domainBox(DomainInstance d) {
        return new AABB(
                d.center.x - d.radius, d.center.y + BanquetRules.MIN_Y_OFFSET, d.center.z - d.radius,
                d.center.x + d.radius, d.center.y + BanquetRules.MAX_Y_OFFSET, d.center.z + d.radius);
    }

    private static double horizontalDist(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static void discardEntity(ServerLevel level, @Nullable UUID id) {
        if (id == null) return;
        Entity e = level.getEntity(id);
        if (e != null && !e.isRemoved()) e.discard();
    }

}
