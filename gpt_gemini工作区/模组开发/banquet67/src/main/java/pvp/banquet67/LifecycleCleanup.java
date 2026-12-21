package pvp.banquet67;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import pvp.banquet67.domain.DomainManager;

import java.lang.reflect.Method;

/**
 * Aurelia-PvP 生命周期清理与竞技反制钩子：
 *  - 任一联合施法者死亡 / 掉线 / 切维度 → 领域立刻溃散（反制机制）
 *  - 目标玩家死亡 / 掉线 / 切维度 → 清除身上领域标记
 *  - 中心区块卸载 → 强制溃散并清理实体
 *  - pvpbattle 对局从进行中切换为结束 → 全量清场
 *  - 服务器停止 → 清理静态缓存
 */
@Mod.EventBusSubscriber(modid = Banquet67Mod.MODID)
public final class LifecycleCleanup {
    private static boolean lastBattleRunning = false;
    private static Method isRunningMethod;
    private static boolean reflectResolved = false;

    private LifecycleCleanup() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) DomainManager.removeExpiredItems(sp);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide) return;
        if (e instanceof ServerPlayer sp) {
            DomainManager.clearPlayerFlags(sp, true);
            DomainManager.onCasterLost(sp.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            DomainManager.clearPlayerFlags(sp, false);
            DomainManager.onCasterLost(sp.getUUID());
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            DomainManager.clearPlayerFlags(sp, false);
            DomainManager.onCasterLost(sp.getUUID());
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            DomainManager.onChunkUnload(serverLevel, event.getChunk().getPos());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        DomainManager.clearAll(null);
        lastBattleRunning = false;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        boolean running = battleRunning();
        if (lastBattleRunning && !running) {
            DomainManager.clearAll("§d【领域】对局结束，宴席自动散场。");
        }
        lastBattleRunning = running;
    }

    private static boolean battleRunning() {
        if (!ModList.get().isLoaded("pvpbattle")) return false;
        try {
            if (!reflectResolved) {
                Class<?> cls = Class.forName("pvp.pvpbattle.BattleManager");
                isRunningMethod = cls.getMethod("isRunning");
                reflectResolved = true;
            }
            if (isRunningMethod != null) {
                return Boolean.TRUE.equals(isRunningMethod.invoke(null));
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            reflectResolved = true;
            isRunningMethod = null;
        }
        return false;
    }
}
