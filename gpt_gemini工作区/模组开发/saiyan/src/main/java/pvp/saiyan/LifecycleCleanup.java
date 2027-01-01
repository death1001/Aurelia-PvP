package pvp.saiyan;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import pvp.saiyan.ability.SaiyanManager;

import java.lang.reflect.Method;

/**
 * 生命周期保守清理：死亡、切维度、登出、旁观切换、以及 pvpbattle 对局结束时彻底回退 NORMAL，
 * 清理飞行、属性修饰符、怒气并安全归还托管装备。
 */
@Mod.EventBusSubscriber(modid = SaiyanMod.MODID)
public final class LifecycleCleanup {
    private static boolean lastBattleRunning = false;
    private static Method isRunningMethod;
    private static boolean reflectResolved = false;

    private LifecycleCleanup() {}

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (e instanceof ServerPlayer sp) {
            // Return escrow before vanilla evaluates keepInventory and Curse of Vanishing.
            SaiyanManager.forceResetToNormal(sp, false);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SaiyanManager.forceResetToNormal(sp, false);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SaiyanManager.forceResetToNormal(sp, false);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SaiyanManager.onPlayerLogin(sp);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer target) {
            SaiyanManager.syncSnapshotTo(target, observer);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 20 != 0) return;

        boolean running = battleRunning(server);
        if (lastBattleRunning && !running) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                SaiyanManager.forceResetToNormal(sp, false);
            }
        }
        lastBattleRunning = running;
    }

    private static boolean battleRunning(MinecraftServer server) {
        if (!ModList.get().isLoaded("pvpbattle")) return false;
        try {
            if (!reflectResolved) {
                Class<?> cls = Class.forName("pvp.pvpbattle.BattleManager");
                isRunningMethod = cls.getMethod("isRunning");
                reflectResolved = true;
            }
            return isRunningMethod != null && (boolean) isRunningMethod.invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return false;
        }
    }
}
